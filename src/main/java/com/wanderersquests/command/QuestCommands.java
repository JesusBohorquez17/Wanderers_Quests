package com.wanderersquests.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.GuildNpcEntity;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.entity.NpcArchetype;
import com.wanderersquests.network.ModNetworking;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.progression.AdventurerRank;
import com.wanderersquests.progression.PlayerQuestData;
import com.wanderersquests.progression.QuestAttachments;
import com.wanderersquests.progression.QuestService;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestManager;
import com.wanderersquests.quest.QuestObjective;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
//? if >=1.21.2 {
/*import net.minecraft.world.entity.EntitySpawnReason;*/
//?}
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class QuestCommands {
	private static final Set<String> SPAWN_ARCHETYPES = Set.of(
			"explorer",
			"hunter",
			"cartographer",
			"merchant"
	);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_ALL_QUESTS = (context, builder) ->
			SharedSuggestionProvider.suggestResource(QuestManager.getInstance().getQuestsMap().keySet(), builder);

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_ACTIVE_OR_ALL_QUESTS = (context, builder) -> {
		try {
			ServerPlayer target = EntityArgument.getPlayer(context, "player");
			PlayerQuestData data = QuestAttachments.get(target);
			if (!data.getActiveQuests().isEmpty()) {
				return SharedSuggestionProvider.suggestResource(
						data.getActiveQuests().stream().map(ActiveQuest::getQuestId),
						builder
				);
			}
		} catch (CommandSyntaxException ignored) {
		}
		return SharedSuggestionProvider.suggestResource(QuestManager.getInstance().getQuestsMap().keySet(), builder);
	};

	private static final SuggestionProvider<CommandSourceStack> SUGGEST_ARCHETYPES = (context, builder) ->
			SharedSuggestionProvider.suggest(SPAWN_ARCHETYPES, builder);

	private QuestCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
	}

	private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("quests")
				.then(Commands.literal("status")
						.executes(ctx -> executeStatus(ctx.getSource(), ctx.getSource().getPlayerOrException()))
						.then(Commands.argument("player", EntityArgument.player())
								.requires(source -> source.hasPermission(2))
								.executes(ctx -> executeStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
						)
				)
				.then(Commands.literal("reload")
						.requires(source -> source.hasPermission(2))
						.executes(ctx -> executeReload(ctx.getSource()))
				)
				.then(Commands.literal("rank")
						.requires(source -> source.hasPermission(2))
						.then(Commands.literal("set")
								.then(Commands.argument("player", EntityArgument.player())
										.then(Commands.argument("rank", IntegerArgumentType.integer(1, 5))
												.executes(ctx -> executeRankSet(
														ctx.getSource(),
														EntityArgument.getPlayer(ctx, "player"),
														IntegerArgumentType.getInteger(ctx, "rank")
												))
										)
								)
						)
				)
				.then(Commands.literal("reputation")
						.requires(source -> source.hasPermission(2))
						.then(Commands.literal("add")
								.then(Commands.argument("player", EntityArgument.player())
										.then(Commands.argument("amount", IntegerArgumentType.integer())
												.executes(ctx -> executeReputationAdd(
														ctx.getSource(),
														EntityArgument.getPlayer(ctx, "player"),
														IntegerArgumentType.getInteger(ctx, "amount")
												))
										)
								)
						)
				)
				.then(Commands.literal("give")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("quest_id", ResourceLocationArgument.id())
										.suggests(SUGGEST_ALL_QUESTS)
										.executes(ctx -> executeGive(
												ctx.getSource(),
												EntityArgument.getPlayer(ctx, "player"),
												ResourceLocationArgument.getId(ctx, "quest_id")
										))
								)
						)
				)
				.then(Commands.literal("complete")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("quest_id", ResourceLocationArgument.id())
										.suggests(SUGGEST_ACTIVE_OR_ALL_QUESTS)
										.executes(ctx -> executeComplete(
												ctx.getSource(),
												EntityArgument.getPlayer(ctx, "player"),
												ResourceLocationArgument.getId(ctx, "quest_id")
										))
								)
						)
				)
				.then(Commands.literal("reset")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(ctx -> executeReset(
										ctx.getSource(),
										EntityArgument.getPlayer(ctx, "player")
								))
						)
				)
				.then(Commands.literal("spawn")
						.requires(source -> source.hasPermission(2))
						.then(Commands.argument("archetype", StringArgumentType.word())
								.suggests(SUGGEST_ARCHETYPES)
								.executes(ctx -> executeSpawn(
										ctx.getSource(),
										StringArgumentType.getString(ctx, "archetype")
								))
						)
				)
		);
	}

	private static int executeStatus(CommandSourceStack source, ServerPlayer target) {
		QuestService.refreshAllCollectObjectives(target);
		PlayerQuestData data = QuestAttachments.get(target);
		AdventurerRank rank = data.getAdventurerRank();

		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.status.header", target.getDisplayName())
				.withStyle(ChatFormatting.GOLD), false);

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.status.rank",
				rank.getLevel(),
				rank.getDisplayName().withStyle(ChatFormatting.YELLOW)
		).withStyle(ChatFormatting.WHITE), false);

		Optional<AdventurerRank> nextRank = rank.getNextRank();
		if (nextRank.isPresent()) {
			AdventurerRank next = nextRank.get();
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.status.reputation_progress",
					data.getReputation(),
					next.getMinReputation(),
					next.getDisplayName()
			).withStyle(ChatFormatting.AQUA), false);
		} else {
			source.sendSuccess(() -> Component.translatable(
					"command.wanderers_quests.status.reputation_max",
					data.getReputation()
			).withStyle(ChatFormatting.GOLD), false);
		}

		List<ActiveQuest> activeQuests = data.getActiveQuests();
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.status.active_header",
				activeQuests.size(),
				rank.getMaxActiveQuests()
		).withStyle(ChatFormatting.WHITE), false);

		if (activeQuests.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("command.wanderers_quests.status.active_none")
					.withStyle(ChatFormatting.GRAY), false);
		} else {
			for (ActiveQuest active : activeQuests) {
				Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(active.getQuestId());
				Component title = optionalDef
						.<Component>map(QuestDefinition::getColoredTitle)
						.orElseGet(() -> Component.literal(active.getQuestId().toString()));
				Component rarity = optionalDef
						.<Component>map(def -> def.rarity().getDisplayName())
						.orElseGet(() -> Component.literal("?"));
				String progressSummary = formatObjectiveProgress(active, optionalDef);
				Component badge = active.isReadyToTurnIn()
						? Component.translatable("command.wanderers_quests.status.ready_badge").withStyle(ChatFormatting.GREEN)
						: Component.translatable("command.wanderers_quests.status.in_progress_badge").withStyle(ChatFormatting.YELLOW);

				source.sendSuccess(() -> Component.translatable(
						"command.wanderers_quests.status.active_entry",
						title,
						rarity,
						progressSummary,
						badge
				), false);
			}
		}

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.status.completed_total",
				data.getTotalCompletedQuests()
		).withStyle(ChatFormatting.GRAY), false);

		return 1;
	}

	private static String formatObjectiveProgress(ActiveQuest active, Optional<QuestDefinition> optionalDef) {
		if (optionalDef.isEmpty()) {
			return active.getObjectiveProgressAsList().stream()
					.map(String::valueOf)
					.collect(Collectors.joining(", "));
		}
		List<QuestObjective> objectives = optionalDef.get().objectives();
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < objectives.size(); i++) {
			if (i > 0) {
				sb.append(", ");
			}
			sb.append(active.getProgress(i)).append('/').append(objectives.get(i).count());
		}
		return sb.toString();
	}

	private static int executeReload(CommandSourceStack source) {
		ModConfig.load();
		int loadedCount = QuestManager.getInstance().reload(source.getServer().getResourceManager());
		ModNetworking.syncAllPlayers(source.getServer());
		source.sendSuccess(() -> Component.translatable("command.wanderers_quests.reload.success", loadedCount)
				.withStyle(ChatFormatting.GREEN), true);
		return loadedCount;
	}

	private static int executeRankSet(CommandSourceStack source, ServerPlayer target, int rankLevel) {
		AdventurerRank rank = QuestService.setPlayerRank(target, rankLevel);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.rank.set",
				target.getDisplayName(),
				rank.getLevel(),
				rank.getDisplayName(),
				rank.getMinReputation()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeReputationAdd(CommandSourceStack source, ServerPlayer target, int amount) {
		PlayerQuestData updated = QuestService.addPlayerReputation(target, amount);
		String signedAmount = amount >= 0 ? "+" + amount : String.valueOf(amount);
		AdventurerRank currentRank = updated.getAdventurerRank();

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.reputation.add",
				target.getDisplayName(),
				signedAmount,
				updated.getReputation(),
				currentRank.getLevel(),
				currentRank.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeGive(CommandSourceStack source, ServerPlayer target, ResourceLocation questId) {
		QuestService.ActionResult result = QuestService.forceGiveQuest(target, questId);
		if (!result.success()) {
			source.sendFailure(result.message());
			return 0;
		}

		if (source.getEntity() != target) {
			target.sendSystemMessage(result.message());
		}

		Component title = QuestManager.getInstance().getQuest(questId)
				.<Component>map(QuestDefinition::getColoredTitle)
				.orElseGet(() -> Component.literal(questId.toString()));

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.give.success",
				title,
				target.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeComplete(CommandSourceStack source, ServerPlayer target, ResourceLocation questId) {
		QuestService.ActionResult result = QuestService.completeQuestCommand(target, questId);
		if (!result.success()) {
			source.sendFailure(result.message());
			return 0;
		}

		Component title = QuestManager.getInstance().getQuest(questId)
				.<Component>map(QuestDefinition::getColoredTitle)
				.orElseGet(() -> Component.literal(questId.toString()));

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.complete.success",
				title,
				target.getDisplayName()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int executeReset(CommandSourceStack source, ServerPlayer target) {
		QuestService.resetPlayer(target);
		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.reset.success",
				target.getDisplayName()
		).withStyle(ChatFormatting.YELLOW), true);
		return 1;
	}

	private static int executeSpawn(CommandSourceStack source, String rawArchetype) {
		Optional<NpcArchetype> optionalArchetype = NpcArchetype.fromId(rawArchetype);
		if (optionalArchetype.isEmpty()) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn.invalid_archetype", rawArchetype));
			return 0;
		}

		NpcArchetype archetype = optionalArchetype.get();
		ServerLevel level = source.getLevel();
		Vec3 pos = source.getPosition();
		float yaw = source.getRotation().y;

		//? if >=1.21.2 {
		/*GuildNpcEntity npc = ModEntities.GUILD_NPC.create(level, EntitySpawnReason.COMMAND);*/
		//?} else {
		GuildNpcEntity npc = ModEntities.GUILD_NPC.create(level);
		//?}
		if (npc == null) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn.failed"));
			return 0;
		}

		//? if >=1.21.5 {
		/*npc.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);*/
		//?} else {
		npc.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
		//?}
		npc.setYHeadRot(yaw);
		npc.setYBodyRot(yaw);
		npc.setArchetype(archetype);
		npc.setHomePos(BlockPos.containing(pos));
		npc.setPersistenceRequired();

		if (!level.addFreshEntity(npc)) {
			source.sendFailure(Component.translatable("command.wanderers_quests.spawn.failed"));
			return 0;
		}

		level.sendParticles(
				ParticleTypes.HAPPY_VILLAGER,
				pos.x,
				pos.y + 1.0D,
				pos.z,
				15,
				0.35D,
				0.6D,
				0.35D,
				0.05D
		);
		level.playSound(
				null,
				pos.x,
				pos.y,
				pos.z,
				SoundEvents.VILLAGER_CELEBRATE,
				SoundSource.NEUTRAL,
				0.8F,
				1.05F
		);

		source.sendSuccess(() -> Component.translatable(
				"command.wanderers_quests.spawn.success",
				npc.getDisplayName(),
				archetype.getId()
		).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}
}
