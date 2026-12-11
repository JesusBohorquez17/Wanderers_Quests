package com.wanderersquests.network;

import com.wanderersquests.compat.DynamicRewardScanner;
import com.wanderersquests.compat.DynamicSpecialQuestGenerator;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.NpcArchetype;
import com.wanderersquests.network.payload.OpenNpcScreenPayload;
import com.wanderersquests.network.payload.QuestActionPayload;
import com.wanderersquests.network.payload.SyncQuestDataPayload;
import com.wanderersquests.network.payload.SyncQuestDefinitionsPayload;
import com.wanderersquests.progression.QuestAttachments;
import com.wanderersquests.progression.QuestService;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ModNetworking {
	public static final double MAX_NPC_INTERACTION_DISTANCE_BLOCKS = 8.0D;
	private static final double MAX_NPC_INTERACTION_DISTANCE_SQR =
			MAX_NPC_INTERACTION_DISTANCE_BLOCKS * MAX_NPC_INTERACTION_DISTANCE_BLOCKS;

	private static Predicate<Entity> validGuildNpcPredicate = entity -> true;
	private static Function<Entity, String> npcArchetypeResolver = ModNetworking::defaultResolveNpcArchetype;

	private ModNetworking() {
	}

	public static void setValidGuildNpcPredicate(Predicate<Entity> predicate) {
		validGuildNpcPredicate = Objects.requireNonNull(predicate, "validGuildNpcPredicate");
	}

	public static void setNpcArchetypeResolver(Function<Entity, String> resolver) {
		npcArchetypeResolver = Objects.requireNonNull(resolver, "npcArchetypeResolver");
	}

	public static void register() {
		// Register S2C payloads
		PayloadTypeRegistry.playS2C().register(SyncQuestDataPayload.TYPE, SyncQuestDataPayload.STREAM_CODEC);
		PayloadTypeRegistry.playS2C().register(SyncQuestDefinitionsPayload.TYPE, SyncQuestDefinitionsPayload.STREAM_CODEC);
		PayloadTypeRegistry.playS2C().register(OpenNpcScreenPayload.TYPE, OpenNpcScreenPayload.STREAM_CODEC);

		// Register C2S payloads
		PayloadTypeRegistry.playC2S().register(QuestActionPayload.TYPE, QuestActionPayload.STREAM_CODEC);

		// Register C2S authoritative receiver
		ServerPlayNetworking.registerGlobalReceiver(QuestActionPayload.TYPE, ModNetworking::handleQuestAction);

		// Wire QuestService automatic S2C player data sync
		QuestService.setSyncCallback(ModNetworking::syncQuestData);

		// Clear all static dynamic caches when starting/stopping a world so no dynamic RegistryAccess leaks across sessions
		ServerLifecycleEvents.SERVER_STARTING.register(server -> clearAllDynamicServerCaches());

		// Generate dynamic external mod quests once registries & datapacks are consolidated
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			clearAllDynamicServerCaches();
			QuestManager.getInstance().regenerateExternalQuests(server);
		});

		// Clear in-memory caches on server shutdown
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearAllDynamicServerCaches());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAllDynamicServerCaches());

		// Re-hydrate active SPECIAL contracts with live RegistryAccess & sync definitions/player data on JOIN
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			QuestService.rehydrateLoadedVillageChiefs(server);
			QuestService.purgeOrphanQuests(player);
			syncQuestDefinitions(player);
			if (!QuestService.refreshAllCollectObjectives(player)) {
				syncQuestData(player);
			}
		});

		// Re-sync player quest data after death/respawn or dimension win return
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> syncQuestData(newPlayer));

		// Regenerate external quests, re-hydrate loaded chiefs, purge orphans & sync all connected players after vanilla /reload
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
			if (success) {
				QuestManager.getInstance().regenerateExternalQuests(server);
				QuestService.rehydrateLoadedVillageChiefs(server);
				QuestService.purgeOrphanQuestsForAll(server);
				syncAllPlayers(server);
			}
		});
	}

	private static void clearAllDynamicServerCaches() {
		QuestManager.getInstance().clearDynamicState();
		DynamicSpecialQuestGenerator.clearCache();
		DynamicRewardScanner.clearCache();
		QuestService.clearOfferBoardCache();
	}

	public static void syncQuestData(ServerPlayer player) {
		if (player == null || player.connection == null) {
			return;
		}
		if (ServerPlayNetworking.canSend(player, SyncQuestDataPayload.TYPE)) {
			ServerPlayNetworking.send(player, new SyncQuestDataPayload(QuestAttachments.get(player).copy()));
		}
	}

	public static void syncQuestDefinitions(ServerPlayer player) {
		if (player == null || player.connection == null) {
			return;
		}
		if (ServerPlayNetworking.canSend(player, SyncQuestDefinitionsPayload.TYPE)) {
			List<com.wanderersquests.quest.QuestDefinition> definitions =
					List.copyOf(QuestManager.getInstance().getAllQuests());
			ServerPlayNetworking.send(player, new SyncQuestDefinitionsPayload(definitions));
		}
	}

	public static void sendOpenNpcScreen(
			ServerPlayer player,
			int npcEntityId,
			UUID npcUuid,
			String archetype,
			Component npcName,
			List<ResourceLocation> offeredQuestIds
	) {
		if (player == null || player.connection == null) {
			return;
		}
		syncQuestDefinitions(player);
		syncQuestData(player);
		if (ServerPlayNetworking.canSend(player, OpenNpcScreenPayload.TYPE)) {
			ServerPlayNetworking.send(player, new OpenNpcScreenPayload(
					npcEntityId,
					npcUuid,
					archetype,
					npcName,
					offeredQuestIds
			));
		}
	}

	public static void syncAllPlayers(MinecraftServer server) {
		if (server == null) {
			return;
		}
		QuestService.clearOfferBoardCache();
		QuestService.rehydrateLoadedVillageChiefs(server);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			syncQuestDefinitions(player);
			if (!QuestService.refreshAllCollectObjectives(player)) {
				syncQuestData(player);
			}
		}
	}

	private static void handleQuestAction(QuestActionPayload payload, ServerPlayNetworking.Context context) {
		context.server().execute(() -> {
			ServerPlayer player = context.player();
			if (player == null || !player.isAlive()) {
				return;
			}

			QuestActionPayload.Action action = payload.action();
			ResourceLocation questId = payload.questId();
			int npcEntityId = payload.npcEntityId();

			boolean requiresNpc = action == QuestActionPayload.Action.ACCEPT
					|| action == QuestActionPayload.Action.TURN_IN;

			Entity validatedNpcEntity = null;
			String validatedNpcArchetype = null;

			if (requiresNpc || npcEntityId >= 0) {
				if (npcEntityId < 0) {
					player.sendSystemMessage(Component.translatable("quest.wanderers_quests.error.npc_invalid")
							.withStyle(ChatFormatting.RED));
					return;
				}

				Entity npcEntity = player.serverLevel().getEntity(npcEntityId);
				if (npcEntity == null || !npcEntity.isAlive() || !validGuildNpcPredicate.test(npcEntity)) {
					player.sendSystemMessage(Component.translatable("quest.wanderers_quests.error.npc_invalid")
							.withStyle(ChatFormatting.RED));
					return;
				}

				if (player.distanceToSqr(npcEntity) > MAX_NPC_INTERACTION_DISTANCE_SQR) {
					player.sendSystemMessage(Component.translatable("quest.wanderers_quests.error.npc_too_far")
							.withStyle(ChatFormatting.RED));
					return;
				}

				validatedNpcEntity = npcEntity;
				validatedNpcArchetype = npcArchetypeResolver.apply(npcEntity);
				boolean isVillageChief = NpcArchetype.fromId(validatedNpcArchetype)
						.map(NpcArchetype::isVillageChief)
						.orElse(false);

				// For ACCEPT, also verify the quest is currently among the NPC's valid offers for this player
				if (action == QuestActionPayload.Action.ACCEPT) {
					List<ResourceLocation> validOffers = isVillageChief
							? QuestService.getOrGenerateVillageChiefOffers(player, npcEntity.getUUID())
							: QuestService.generateOffers(player, validatedNpcArchetype, npcEntity.getUUID());
					if (!validOffers.contains(questId)) {
						player.sendSystemMessage(Component.translatable("quest.wanderers_quests.error.offer_unavailable")
								.withStyle(ChatFormatting.RED));
						return;
					}
				} else if (action == QuestActionPayload.Action.TURN_IN) {
					Optional<QuestDefinition> def = QuestManager.getInstance().getQuest(questId);
					if (def.isPresent() && def.get().isSpecial()) {
						// Exclusive per-entity turn-in rule: SPECIAL contracts can ONLY be turned in at their issuing Village Chief
						if (!isVillageChief || !DynamicSpecialQuestGenerator.isSpecialQuestOwnedByNpc(questId, npcEntity.getUUID())) {
							player.sendSystemMessage(Component.translatable("quest.wanderers_quests.error.special_wrong_chief")
									.withStyle(ChatFormatting.RED));
							return;
						}
					} else if (!ModConfig.get().allowTurnInAtAnyNpc && def.isPresent()
							&& !def.get().matchesNpcArchetype(validatedNpcArchetype)) {
						player.sendSystemMessage(Component.translatable("quest.wanderers_quests.error.wrong_npc_archetype")
								.withStyle(ChatFormatting.RED));
						return;
					}
				}
			}

			QuestService.ActionResult result = switch (action) {
				case ACCEPT -> QuestService.acceptQuest(player, questId);
				case TURN_IN -> QuestService.turnInQuest(
						player,
						questId,
						validatedNpcEntity != null ? validatedNpcEntity.getUUID() : null,
						validatedNpcArchetype
				);
				case ABANDON -> QuestService.abandonQuest(player, questId);
				case PIN -> QuestService.toggleOrPinQuest(player, questId);
			};

			if (!result.success()) {
				player.sendSystemMessage(result.message());
			} else if (action != QuestActionPayload.Action.TURN_IN) {
				// TURN_IN already dispatches its completion chat message inside QuestService
				player.sendSystemMessage(result.message());
			} else if (validatedNpcEntity != null && validatedNpcEntity.isAlive()) {
				// Immediately recalculate offers for this NPC and refresh the player's open NpcContractScreen
				boolean isChief = NpcArchetype.fromId(validatedNpcArchetype)
						.map(NpcArchetype::isVillageChief)
						.orElse(false);
				List<ResourceLocation> refreshedOffers = isChief
						? QuestService.getOrGenerateVillageChiefOffers(player, validatedNpcEntity.getUUID())
						: QuestService.generateOffers(
								player,
								validatedNpcArchetype,
								validatedNpcEntity.getUUID()
						);
				sendOpenNpcScreen(
						player,
						validatedNpcEntity.getId(),
						validatedNpcEntity.getUUID(),
						validatedNpcArchetype,
						validatedNpcEntity.getDisplayName(),
						refreshedOffers
				);
			}
		});
	}

	private static String defaultResolveNpcArchetype(Entity entity) {
		for (String tag : entity.getTags()) {
			if (tag.startsWith("wq_archetype:")) {
				return tag.substring("wq_archetype:".length());
			}
		}
		return "explorer";
	}
}
