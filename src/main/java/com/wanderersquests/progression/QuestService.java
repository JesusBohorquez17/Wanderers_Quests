package com.wanderersquests.progression;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.compat.DynamicSpecialQuestGenerator;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.GuildNpcEntity;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.entity.NpcArchetype;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestManager;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.QuestReward;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class QuestService {
	private static final Map<UUID, Map<UUID, CachedOfferBoard>> OFFER_BOARD_CACHE = new ConcurrentHashMap<>();
	private static int boardRefreshNonce = 0;

	private static Consumer<ServerPlayer> syncCallback = player -> {
	};

	private static final class CachedOfferBoard {
		private final long rotationWindow;
		private final String npcArchetype;
		private final List<ResourceLocation> offers;

		private CachedOfferBoard(long rotationWindow, String npcArchetype, List<ResourceLocation> offers) {
			this.rotationWindow = rotationWindow;
			this.npcArchetype = npcArchetype == null ? "explorer" : npcArchetype;
			this.offers = new ArrayList<>(offers);
		}
	}

	public static void clearOfferBoardCache() {
		OFFER_BOARD_CACHE.clear();
	}

	public static void forceRefreshAllBoards() {
		OFFER_BOARD_CACHE.clear();
		boardRefreshNonce++;
	}

	private QuestService() {
	}

	public record ActionResult(boolean success, Component message) {
	}

	public static void setSyncCallback(Consumer<ServerPlayer> callback) {
		syncCallback = Objects.requireNonNull(callback, "syncCallback");
	}

	public static void notifyDataChanged(ServerPlayer player) {
		syncCallback.accept(player);
	}

	public static ActionResult acceptQuest(ServerPlayer player, ResourceLocation questId) {
		return acceptQuestInternal(player, questId, false);
	}

	public static ActionResult forceGiveQuest(ServerPlayer player, ResourceLocation questId) {
		return acceptQuestInternal(player, questId, true);
	}

	private static ActionResult acceptQuestInternal(ServerPlayer player, ResourceLocation questId, boolean bypassChecks) {
		Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(questId);
		if (optionalDef.isEmpty()) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_found", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		QuestDefinition def = optionalDef.get();
		PlayerQuestData data = QuestAttachments.get(player).copy();
		long gameTime = player.serverLevel().getGameTime();
		data.purgeExpiredCooldowns(gameTime);

		if (data.hasActiveQuest(questId)) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.already_active", def.getColoredTitle())
					.withStyle(ChatFormatting.RED));
		}

		if (!bypassChecks) {
			if (data.getRank() < def.minRank()) {
				AdventurerRank requiredRank = AdventurerRank.fromLevel(def.minRank());
				return new ActionResult(false, Component.translatable(
						"quest.wanderers_quests.error.rank_too_low",
						requiredRank.getLevel(),
						requiredRank.getDisplayName(),
						def.getColoredTitle()
				).withStyle(ChatFormatting.RED));
			}

			int maxActive = data.getAdventurerRank().getMaxActiveQuests();
			if (data.getActiveQuests().size() >= maxActive) {
				return new ActionResult(false, Component.translatable(
						"quest.wanderers_quests.error.max_active_reached",
						maxActive
				).withStyle(ChatFormatting.RED));
			}

			if (data.isOnCooldown(questId, gameTime)) {
				long remainingSeconds = Math.max(1L, (data.getRemainingCooldownTicks(questId, gameTime) + 19L) / 20L);
				return new ActionResult(false, Component.translatable(
						"quest.wanderers_quests.error.on_cooldown",
						remainingSeconds,
						def.getColoredTitle()
				).withStyle(ChatFormatting.RED));
			}
		}

		ActiveQuest activeQuest = new ActiveQuest(
				questId,
				new int[def.objectives().size()],
				gameTime,
				false
		);
		refreshCollectObjectivesForQuest(player, activeQuest, def);
		boolean becameReady = activeQuest.recalculateReady(def);

		data.getActiveQuests().add(activeQuest);
		if (data.getPinnedQuestId().isEmpty()) {
			data.setPinnedQuestId(Optional.of(questId));
		}

		QuestAttachments.save(player, data);
		notifyDataChanged(player);

		Component acceptedMsg = Component.translatable(
				"quest.wanderers_quests.notify.accepted",
				def.getColoredTitle(),
				def.rarity().getDisplayName()
		).withStyle(ChatFormatting.GREEN);

		if (becameReady) {
			notifyReadyToTurnIn(player, def);
		}

		return new ActionResult(true, acceptedMsg);
	}

	public static ActionResult turnInQuest(ServerPlayer player, ResourceLocation questId) {
		return turnInQuest(player, questId, null, null);
	}

	public static ActionResult turnInQuest(
			ServerPlayer player,
			ResourceLocation questId,
			@Nullable UUID npcUuid,
			@Nullable String npcArchetype
	) {
		Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(questId);
		if (optionalDef.isEmpty()) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_found", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		QuestDefinition def = optionalDef.get();
		if (def.isSpecial()) {
			boolean validChief = npcUuid != null
					&& NpcArchetype.fromId(npcArchetype).map(NpcArchetype::isVillageChief).orElse(false)
					&& DynamicSpecialQuestGenerator.isSpecialQuestOwnedByNpc(questId, npcUuid);
			if (!validChief) {
				return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.special_wrong_chief")
						.withStyle(ChatFormatting.RED));
			}
		}

		PlayerQuestData data = QuestAttachments.get(player).copy();
		Optional<ActiveQuest> optionalActive = data.getActiveQuest(questId);
		if (optionalActive.isEmpty()) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_active", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		ActiveQuest active = optionalActive.get();
		refreshCollectObjectivesForQuest(player, active, def);
		if (!active.recalculateReady(def)) {
			QuestAttachments.save(player, data);
			notifyDataChanged(player);
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_ready", def.getColoredTitle())
					.withStyle(ChatFormatting.RED));
		}

		// Verify and consume required COLLECT_ITEM items atomically
		for (QuestObjective objective : def.objectives()) {
			if (objective.type() == ObjectiveType.COLLECT_ITEM) {
				if (countMatchingInventoryItems(player.getInventory(), objective) < objective.count()) {
					refreshCollectObjectivesForQuest(player, active, def);
					active.recalculateReady(def);
					QuestAttachments.save(player, data);
					notifyDataChanged(player);
					return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.missing_items", def.getColoredTitle())
							.withStyle(ChatFormatting.RED));
				}
			}
		}

		for (QuestObjective objective : def.objectives()) {
			if (objective.type() == ObjectiveType.COLLECT_ITEM) {
				consumeMatchingInventoryItems(player, objective, objective.count());
			}
		}

		ActionResult result = finalizeCompletionAndGrantRewards(player, data, def, npcUuid);
		if (result.success() && !def.isSpecial()) {
			replaceCompletedOfferAcrossAllPlayerBoards(player, questId);
		}
		return result;
	}

	public static ActionResult completeQuestCommand(ServerPlayer player, ResourceLocation questId) {
		Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(questId);
		if (optionalDef.isEmpty()) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_found", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		QuestDefinition def = optionalDef.get();
		PlayerQuestData data = QuestAttachments.get(player).copy();
		Optional<ActiveQuest> optionalActive = data.getActiveQuest(questId);
		if (optionalActive.isEmpty()) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_active", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		ActiveQuest active = optionalActive.get();
		for (int i = 0; i < def.objectives().size(); i++) {
			active.setProgress(i, def.objectives().get(i).count());
		}
		active.setReadyToTurnIn(true);

		return finalizeCompletionAndGrantRewards(player, data, def, null);
	}

	private static ActionResult finalizeCompletionAndGrantRewards(
			ServerPlayer player,
			PlayerQuestData data,
			QuestDefinition def,
			@Nullable UUID turnInNpcUuid
	) {
		data.removeActiveQuest(def.id());
		data.incrementCompletedCount(def.id());

		ModConfig config = ModConfig.get();
		if (def.isSpecial()) {
			if (turnInNpcUuid != null) {
				data.markChiefContractCompleted(turnInNpcUuid, def.id());
			}
		} else {
			long gameTime = player.serverLevel().getGameTime();
			long completionCooldownTicks = config.completionCooldownTicks > 0
					? config.completionCooldownTicks
					: Math.max(24000L, config.questRotationTicks);
			data.getCooldowns().put(def.id(), gameTime + completionCooldownTicks);
			data.incrementOfferRotationNonce();
		}

		int finalXp = Math.max(0, (int) Math.round(def.rewards().xp() * config.rewardXpMultiplier));
		int finalRep = Math.max(0, (int) Math.round(def.rewards().reputation() * config.reputationMultiplier));

		if (finalXp > 0) {
			player.giveExperiencePoints(finalXp);
		}

		List<ItemStack> allRewardStacks = new ArrayList<>();
		for (ItemStack customStack : def.rewards().customStacks()) {
			if (customStack != null && !customStack.isEmpty()) {
				allRewardStacks.add(customStack.copy());
			}
		}
		for (QuestReward.RewardItem rewardItem : def.rewards().items()) {
			for (ItemStack stack : rewardItem.createItemStacks()) {
				if (stack != null && !stack.isEmpty()) {
					allRewardStacks.add(stack.copy());
				}
			}
		}
		if (def.rewards().lootTable().isPresent()) {
			allRewardStacks.addAll(collectLootTableRewards(player, def.rewards().lootTable().get()));
		}

		WanderersQuestsMod.LOGGER.debug(
				"[RewardDebug] turnIn questId={} | totalStacks={} (customStacks={}, staticItemEntries={})",
				def.id(),
				allRewardStacks.size(),
				def.rewards().customStacks().size(),
				def.rewards().items().size()
		);

		int droppedToFeet = 0;
		for (ItemStack rewardStack : allRewardStacks) {
			droppedToFeet += giveOrDropReward(player, rewardStack, def.id());
		}

		player.getInventory().setChanged();
		player.inventoryMenu.broadcastChanges();

		boolean rankedUp = data.addReputation(finalRep);
		QuestAttachments.save(player, data);
		notifyDataChanged(player);

		Component completedMsg = Component.translatable(
				"quest.wanderers_quests.notify.completed",
				def.getColoredTitle(),
				finalXp,
				finalRep
		).withStyle(ChatFormatting.GOLD);
		player.sendSystemMessage(completedMsg);

		if (droppedToFeet > 0) {
			player.sendSystemMessage(Component.translatable(
					"quest.wanderers_quests.notify.inventory_full_dropped",
					droppedToFeet
			).withStyle(ChatFormatting.YELLOW));
		}

		player.serverLevel().playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.PLAYER_LEVELUP,
				SoundSource.PLAYERS,
				0.7F,
				1.2F
		);

		if (rankedUp) {
			notifyRankUp(player, data.getAdventurerRank());
		}

		return new ActionResult(true, completedMsg);
	}

	public static ActionResult abandonQuest(ServerPlayer player, ResourceLocation questId) {
		PlayerQuestData data = QuestAttachments.get(player).copy();
		if (!data.removeActiveQuest(questId)) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_active", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		int cooldownTicks = ModConfig.get().abandonCooldownTicks;
		if (cooldownTicks > 0) {
			long expireTime = player.serverLevel().getGameTime() + cooldownTicks;
			data.getCooldowns().put(questId, expireTime);
		}

		QuestAttachments.save(player, data);
		notifyDataChanged(player);

		Component title = QuestManager.getInstance().getQuest(questId)
				.<Component>map(QuestDefinition::getColoredTitle)
				.orElseGet(() -> Component.literal(questId.toString()));

		return new ActionResult(true, Component.translatable("quest.wanderers_quests.notify.abandoned", title)
				.withStyle(ChatFormatting.YELLOW));
	}

	public static ActionResult toggleOrPinQuest(ServerPlayer player, ResourceLocation questId) {
		PlayerQuestData data = QuestAttachments.get(player).copy();
		if (!data.hasActiveQuest(questId)) {
			return new ActionResult(false, Component.translatable("quest.wanderers_quests.error.not_active", questId.toString())
					.withStyle(ChatFormatting.RED));
		}

		Component msg;
		if (data.getPinnedQuestId().isPresent() && data.getPinnedQuestId().get().equals(questId)) {
			data.setPinnedQuestId(Optional.empty());
			msg = Component.translatable("quest.wanderers_quests.notify.unpinned").withStyle(ChatFormatting.GRAY);
		} else {
			data.setPinnedQuestId(Optional.of(questId));
			Component title = QuestManager.getInstance().getQuest(questId)
					.<Component>map(QuestDefinition::getColoredTitle)
					.orElseGet(() -> Component.literal(questId.toString()));
			msg = Component.translatable("quest.wanderers_quests.notify.pinned", title).withStyle(ChatFormatting.AQUA);
		}

		QuestAttachments.save(player, data);
		notifyDataChanged(player);
		return new ActionResult(true, msg);
	}

	public static AdventurerRank setPlayerRank(ServerPlayer player, int rankLevel) {
		AdventurerRank targetRank = AdventurerRank.fromLevel(rankLevel);
		PlayerQuestData data = QuestAttachments.get(player).copy();
		int oldLevel = data.getRank();
		data.setReputation(targetRank.getMinReputation());
		QuestAttachments.save(player, data);
		notifyDataChanged(player);
		if (targetRank.getLevel() > oldLevel) {
			notifyRankUp(player, targetRank);
		}
		return targetRank;
	}

	public static PlayerQuestData addPlayerReputation(ServerPlayer player, int amount) {
		PlayerQuestData data = QuestAttachments.get(player).copy();
		boolean rankedUp = data.addReputation(amount);
		QuestAttachments.save(player, data);
		notifyDataChanged(player);
		if (rankedUp) {
			notifyRankUp(player, data.getAdventurerRank());
		}
		return data;
	}

	public static void resetPlayer(ServerPlayer player) {
		PlayerQuestData data = QuestAttachments.get(player).copy();
		data.reset();
		OFFER_BOARD_CACHE.remove(player.getUUID());
		QuestAttachments.save(player, data);
		notifyDataChanged(player);
	}

	public static int purgeOrphanQuests(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		PlayerQuestData data = QuestAttachments.get(player).copy();
		int purged = data.purgeOrphanQuests(QuestManager.getInstance().getQuestsMap().keySet());
		if (purged > 0) {
			QuestAttachments.save(player, data);
			WanderersQuestsMod.LOGGER.info(
					"Purged {} orphaned quest entry(ies) from player '{}' after catalog update.",
					purged,
					player.getGameProfile().getName()
			);
			notifyDataChanged(player);
		}
		return purged;
	}

	public static int purgeOrphanQuestsForAll(MinecraftServer server) {
		if (server == null) {
			return 0;
		}
		int total = 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			total += purgeOrphanQuests(player);
		}
		return total;
	}

	/**
	 * Ensures the deterministic 1–3 SPECIAL contract batch for a Village Chief NPC is synthesized
	 * using the server's LIVE RegistryAccess and registered in QuestManager memory.
	 */
	public static List<QuestDefinition> ensureVillageChiefBatchRegistered(RegistryAccess liveRegistryAccess, UUID chiefUuid) {
		if (chiefUuid == null || liveRegistryAccess == null) {
			return List.of();
		}
		ModConfig config = ModConfig.get();
		int batchSize = DynamicSpecialQuestGenerator.computeChiefBatchSize(chiefUuid, config);
		List<QuestDefinition> batch = DynamicSpecialQuestGenerator.generateBatchForNpc(
				chiefUuid,
				batchSize,
				liveRegistryAccess,
				config
		);
		if (!batch.isEmpty()) {
			QuestManager.getInstance().registerDynamicSpecialQuests(batch);
		}
		return batch;
	}

	/**
	 * Re-hydrates SPECIAL contract definitions for all currently loaded Village Chiefs using
	 * the running server's live RegistryAccess (invoked on JOIN and after reload).
	 */
	public static void rehydrateLoadedVillageChiefs(MinecraftServer server) {
		if (server == null) {
			return;
		}
		RegistryAccess liveAccess = server.registryAccess();
		for (ServerLevel level : server.getAllLevels()) {
			for (GuildNpcEntity npc : level.getEntities(ModEntities.GUILD_NPC, e -> e.getArchetype().isVillageChief())) {
				ensureVillageChiefBatchRegistered(liveAccess, npc.getUUID());
			}
		}
	}

	/**
	 * Returns the immutable, rotation-immune SPECIAL offers remaining for a specific Village Chief
	 * and player (excluding decrees already completed by that player for that Chief).
	 */
	public static List<ResourceLocation> getOrGenerateVillageChiefOffers(ServerPlayer player, UUID chiefUuid) {
		if (player == null || chiefUuid == null) {
			return List.of();
		}
		List<QuestDefinition> batch = ensureVillageChiefBatchRegistered(player.serverLevel().registryAccess(), chiefUuid);
		if (batch.isEmpty()) {
			return List.of();
		}
		PlayerQuestData data = QuestAttachments.get(player);
		List<ResourceLocation> remaining = new ArrayList<>(batch.size());
		for (QuestDefinition def : batch) {
			if (!data.hasCompletedChiefContract(chiefUuid, def.id())) {
				remaining.add(def.id());
			}
		}
		return List.copyOf(remaining);
	}

	public static List<ResourceLocation> generateOffers(ServerPlayer player, String npcArchetype, UUID npcUuid) {
		long gameTime = player.serverLevel().getGameTime();
		PlayerQuestData data = QuestAttachments.get(player);
		AdventurerRank playerRank = data.getAdventurerRank();
		int maxOffers = Math.max(1, playerRank.getMaxOfferedQuests());
		ModConfig config = ModConfig.get();
		long rotationWindow = computeRotationWindow(player.serverLevel(), config);
		int maxExternalSlots = computeMaxExternalSlots(maxOffers, config);

		if (npcUuid == null) {
			return generateFreshOfferList(player, data, playerRank, npcArchetype, null, rotationWindow, maxOffers, maxExternalSlots, gameTime, config);
		}

		Map<UUID, CachedOfferBoard> playerBoards = OFFER_BOARD_CACHE.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
		CachedOfferBoard cached = playerBoards.get(npcUuid);

		if (cached == null || cached.rotationWindow != rotationWindow) {
			List<ResourceLocation> fresh = generateFreshOfferList(
					player, data, playerRank, npcArchetype, npcUuid, rotationWindow, maxOffers, maxExternalSlots, gameTime, config
			);
			cached = new CachedOfferBoard(rotationWindow, npcArchetype, fresh);
			playerBoards.put(npcUuid, cached);
			return List.copyOf(cached.offers);
		}

		// 1. Auto-clean entries whose definition no longer exists (uninstalled mod) OR that are now on cooldown,
		// replacing ONLY that specific index while keeping all other daily offers intact.
		int replacementSalt = 0;
		for (int idx = 0; idx < cached.offers.size(); idx++) {
			ResourceLocation existingId = cached.offers.get(idx);
			boolean missingDefinition = QuestManager.getInstance().getQuest(existingId).isEmpty();
			boolean onCooldown = data.isOnCooldown(existingId, gameTime);
			if (missingDefinition || onCooldown) {
				Set<ResourceLocation> excluded = new HashSet<>(cached.offers);
				int currentExternalCount = countExternalOffersExcludingIndex(cached.offers, idx);
				Optional<ResourceLocation> replacement = pickSingleReplacementOffer(
						data,
						playerRank,
						npcArchetype,
						npcUuid,
						player.getUUID(),
						rotationWindow,
						data.getOfferRotationNonce(),
						idx + (++replacementSalt) * 31,
						excluded,
						currentExternalCount,
						maxExternalSlots,
						gameTime,
						config
				);
				if (replacement.isPresent()) {
					cached.offers.set(idx, replacement.get());
				} else {
					cached.offers.remove(idx);
					idx--;
				}
			}
		}

		// 2. If the player ranked up and unlocked additional offer slots, keep existing offers and append only missing slots
		if (cached.offers.size() < maxOffers) {
			Set<ResourceLocation> excluded = new HashSet<>(cached.offers);
			int currentExternalCount = countExternalOffersExcludingIndex(cached.offers, -1);
			int extraSlot = 0;
			while (cached.offers.size() < maxOffers) {
				Optional<ResourceLocation> added = pickSingleReplacementOffer(
						data,
						playerRank,
						npcArchetype,
						npcUuid,
						player.getUUID(),
						rotationWindow,
						0,
						1000 + cached.offers.size() + (++extraSlot) * 17,
						excluded,
						currentExternalCount,
						maxExternalSlots,
						gameTime,
						config
				);
				if (added.isEmpty()) {
					break;
				}
				ResourceLocation nextId = added.get();
				cached.offers.add(nextId);
				excluded.add(nextId);
				if (isExternalQuest(nextId)) {
					currentExternalCount++;
				}
			}
		}

		return List.copyOf(cached.offers);
	}

	private static void replaceCompletedOfferAcrossAllPlayerBoards(
			ServerPlayer player,
			ResourceLocation completedQuestId
	) {
		Map<UUID, CachedOfferBoard> playerBoards = OFFER_BOARD_CACHE.get(player.getUUID());
		if (playerBoards == null || playerBoards.isEmpty()) {
			return;
		}

		ModConfig config = ModConfig.get();
		long gameTime = player.serverLevel().getGameTime();
		long rotationWindow = computeRotationWindow(player.serverLevel(), config);

		PlayerQuestData updatedData = QuestAttachments.get(player);
		AdventurerRank playerRank = updatedData.getAdventurerRank();
		int maxOffers = Math.max(1, playerRank.getMaxOfferedQuests());
		int maxExternalSlots = computeMaxExternalSlots(maxOffers, config);

		for (Map.Entry<UUID, CachedOfferBoard> entry : playerBoards.entrySet()) {
			UUID boardNpcUuid = entry.getKey();
			CachedOfferBoard board = entry.getValue();
			if (board == null || board.rotationWindow != rotationWindow) {
				continue;
			}

			int idx = board.offers.indexOf(completedQuestId);
			if (idx < 0) {
				// Completed quest was not in this NPC's board for today -> leave offers untouched
				continue;
			}

			Set<ResourceLocation> excluded = new HashSet<>(board.offers);
			excluded.add(completedQuestId);
			int currentExternalCount = countExternalOffersExcludingIndex(board.offers, idx);

			Optional<ResourceLocation> replacement = pickSingleReplacementOffer(
					updatedData,
					playerRank,
					board.npcArchetype,
					boardNpcUuid,
					player.getUUID(),
					rotationWindow,
					updatedData.getOfferRotationNonce(),
					idx,
					excluded,
					currentExternalCount,
					maxExternalSlots,
					gameTime,
					config
			);

			if (replacement.isPresent()) {
				board.offers.set(idx, replacement.get());
			} else {
				board.offers.remove(idx);
			}
		}
	}

	private static List<ResourceLocation> generateFreshOfferList(
			ServerPlayer player,
			PlayerQuestData data,
			AdventurerRank playerRank,
			@Nullable String npcArchetype,
			@Nullable UUID npcUuid,
			long rotationWindow,
			int maxOffers,
			int maxExternalSlots,
			long gameTime,
			ModConfig config
	) {
		OfferPool basePool = new OfferPool();
		OfferPool dynamicPool = new OfferPool();
		populateOfferPools(data, npcArchetype, Set.of(), maxExternalSlots > 0, gameTime, basePool, dynamicPool);

		if (!basePool.hasAny() && !dynamicPool.hasAny()) {
			return List.of();
		}

		long seed = computeBaseOfferSeed(npcUuid, player.getUUID(), rotationWindow);
		RandomSource random = RandomSource.create(seed);

		List<ResourceLocation> selected = new ArrayList<>(maxOffers);
		Set<ResourceLocation> selectedSet = new HashSet<>(maxOffers * 2);
		int dynamicSelectedCount = 0;

		while (selected.size() < maxOffers) {
			boolean baseAvailable = basePool.hasAny();
			boolean dynamicAvailable = config.enableExternalModQuests
					&& dynamicSelectedCount < maxExternalSlots
					&& dynamicPool.hasAny();

			if (!baseAvailable && !dynamicAvailable) {
				break;
			}

			boolean useDynamic = (baseAvailable && dynamicAvailable)
					? random.nextBoolean()
					: dynamicAvailable;

			OfferPool chosenPool = useDynamic ? dynamicPool : basePool;
			QuestDefinition chosen = chosenPool.pollWeighted(playerRank, random);
			if (chosen == null) {
				break;
			}

			if (selectedSet.add(chosen.id())) {
				selected.add(chosen.id());
				if (useDynamic) {
					dynamicSelectedCount++;
				}
			}
		}

		return List.copyOf(selected);
	}

	private static Optional<ResourceLocation> pickSingleReplacementOffer(
			PlayerQuestData data,
			AdventurerRank playerRank,
			@Nullable String npcArchetype,
			UUID npcUuid,
			UUID playerUuid,
			long rotationWindow,
			int turnInNonce,
			int slotSalt,
			Set<ResourceLocation> excludedQuestIds,
			int currentExternalCount,
			int maxExternalSlots,
			long gameTime,
			ModConfig config
	) {
		boolean canPickDynamic = config.enableExternalModQuests && currentExternalCount < maxExternalSlots;
		OfferPool basePool = new OfferPool();
		OfferPool dynamicPool = new OfferPool();
		populateOfferPools(data, npcArchetype, excludedQuestIds, canPickDynamic, gameTime, basePool, dynamicPool);

		boolean baseAvailable = basePool.hasAny();
		boolean dynamicAvailable = canPickDynamic && dynamicPool.hasAny();
		if (!baseAvailable && !dynamicAvailable) {
			return Optional.empty();
		}

		long seed = computeReplacementSeed(npcUuid, playerUuid, rotationWindow, turnInNonce, slotSalt);
		RandomSource random = RandomSource.create(seed);

		boolean useDynamic = (baseAvailable && dynamicAvailable)
				? random.nextBoolean()
				: dynamicAvailable;

		OfferPool chosenPool = useDynamic ? dynamicPool : basePool;
		QuestDefinition chosen = chosenPool.pollWeighted(playerRank, random);
		return Optional.ofNullable(chosen).map(QuestDefinition::id);
	}

	private static void populateOfferPools(
			PlayerQuestData data,
			@Nullable String npcArchetype,
			Set<ResourceLocation> excludedQuestIds,
			boolean includeExternal,
			long gameTime,
			OfferPool basePool,
			OfferPool dynamicPool
	) {
		boolean strictSpecialization = ModConfig.get().strictNpcSpecialization;
		Optional<NpcArchetype> specialist = strictSpecialization ? NpcArchetype.fromId(npcArchetype) : Optional.empty();

		for (QuestDefinition def : QuestManager.getInstance().getAllQuests()) {
			// SPECIAL quests are strictly isolated from standard Guild specialists (hunter/explorer/gatherer)
			if (def.isSpecial()) {
				continue;
			}
			if (def.minRank() > data.getRank()) {
				continue;
			}
			if (excludedQuestIds.contains(def.id())) {
				continue;
			}
			if (data.hasActiveQuest(def.id())) {
				continue;
			}
			if (data.isOnCooldown(def.id(), gameTime)) {
				continue;
			}

			boolean external = def.isExternalCompat();
			if (external && !includeExternal) {
				continue;
			}

			OfferPool targetPool = external ? dynamicPool : basePool;
			if (strictSpecialization && specialist.isPresent()) {
				// Strict specialization: never backfill spare slots with quests from other disciplines
				if (specialist.get().matchesQuestStrictly(def)) {
					targetPool.addPrimary(def);
				}
				continue;
			}

			if (def.matchesNpcArchetype(npcArchetype)) {
				targetPool.addPrimary(def);
			} else if ("any".equals(def.archetype())) {
				targetPool.addAny(def);
			} else {
				targetPool.addOther(def);
			}
		}
	}

	private static int computeMaxExternalSlots(int maxOffers, ModConfig config) {
		if (!config.enableExternalModQuests) {
			return 0;
		}
		return Math.min(maxOffers, Math.max(0, (int) Math.floor(maxOffers * config.maxExternalOfferRatio)));
	}

	private static int countExternalOffersExcludingIndex(List<ResourceLocation> offers, int excludedIndex) {
		int count = 0;
		for (int i = 0; i < offers.size(); i++) {
			if (i == excludedIndex) {
				continue;
			}
			if (isExternalQuest(offers.get(i))) {
				count++;
			}
		}
		return count;
	}

	private static boolean isExternalQuest(ResourceLocation questId) {
		return QuestManager.getInstance().getQuest(questId)
				.map(QuestDefinition::isExternalCompat)
				.orElse(false);
	}

	private static final class OfferPool {
		private final TierBucket primary = new TierBucket();
		private final TierBucket any = new TierBucket();
		private final TierBucket other = new TierBucket();

		private void addPrimary(QuestDefinition def) {
			primary.add(def);
		}

		private void addAny(QuestDefinition def) {
			any.add(def);
		}

		private void addOther(QuestDefinition def) {
			other.add(def);
		}

		private boolean hasAny() {
			return !primary.isEmpty() || !any.isEmpty() || !other.isEmpty();
		}

		private QuestDefinition pollWeighted(AdventurerRank playerRank, RandomSource random) {
			if (!primary.isEmpty()) {
				return primary.pollWeighted(playerRank, random);
			}
			if (!any.isEmpty()) {
				return any.pollWeighted(playerRank, random);
			}
			if (!other.isEmpty()) {
				return other.pollWeighted(playerRank, random);
			}
			return null;
		}
	}

	private static final class TierBucket {
		private final List<QuestDefinition> remaining = new ArrayList<>();
		private final Map<QuestRarity, List<QuestDefinition>> byRarity = new EnumMap<>(QuestRarity.class);

		private void add(QuestDefinition def) {
			remaining.add(def);
			byRarity.computeIfAbsent(def.rarity(), r -> new ArrayList<>()).add(def);
		}

		private boolean isEmpty() {
			return remaining.isEmpty();
		}

		private QuestDefinition pollWeighted(AdventurerRank playerRank, RandomSource random) {
			if (remaining.isEmpty()) {
				return null;
			}
			QuestRarity rolledRarity = playerRank.rollRarity(random);
			List<QuestDefinition> pool = byRarity.get(rolledRarity);

			QuestDefinition chosen;
			if (pool != null && !pool.isEmpty()) {
				chosen = pool.remove(random.nextInt(pool.size()));
				remaining.remove(chosen);
			} else {
				chosen = remaining.remove(random.nextInt(remaining.size()));
				List<QuestDefinition> chosenBucket = byRarity.get(chosen.rarity());
				if (chosenBucket != null) {
					chosenBucket.remove(chosen);
				}
			}
			return chosen;
		}
	}

	private static long computeRotationWindow(ServerLevel level, ModConfig config) {
		long interval = Math.max(1L, config.questRotationTicks);
		return Math.floorDiv(level.getDayTime(), interval);
	}

	private static long computeBaseOfferSeed(@Nullable UUID npcUuid, @Nullable UUID playerUuid, long rotationWindow) {
		long seed = rotationWindow * 0x9E3779B97F4A7C15L;
		seed ^= (long) boardRefreshNonce * 0x9E3779B97F4A7C15L;
		if (npcUuid != null) {
			seed ^= npcUuid.getMostSignificantBits() * 31L + npcUuid.getLeastSignificantBits();
		}
		if (playerUuid != null) {
			seed ^= Long.rotateLeft(playerUuid.getMostSignificantBits(), 17) ^ playerUuid.getLeastSignificantBits();
		}
		return seed;
	}

	private static long computeReplacementSeed(
			@Nullable UUID npcUuid,
			@Nullable UUID playerUuid,
			long rotationWindow,
			int turnInNonce,
			int slotSalt
	) {
		long seed = computeBaseOfferSeed(npcUuid, playerUuid, rotationWindow);
		seed ^= (long) turnInNonce * 0xBF58476D1CE4E5B9L;
		seed ^= (long) slotSalt * 0x94D049BB133111EBL;
		return seed;
	}

	public static boolean refreshAllCollectObjectives(ServerPlayer player) {
		PlayerQuestData data = QuestAttachments.get(player).copy();
		boolean changed = false;

		for (ActiveQuest active : data.getActiveQuests()) {
			Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(active.getQuestId());
			if (optionalDef.isEmpty()) {
				continue;
			}
			QuestDefinition def = optionalDef.get();
			boolean wasReady = active.isReadyToTurnIn();
			if (refreshCollectObjectivesForQuest(player, active, def)) {
				changed = true;
			}
			boolean isReady = active.recalculateReady(def);
			if (wasReady != isReady) {
				changed = true;
				if (isReady) {
					notifyReadyToTurnIn(player, def);
				}
			}
		}

		if (changed) {
			QuestAttachments.save(player, data);
			notifyDataChanged(player);
		}
		return changed;
	}

	public static boolean refreshCollectObjectivesForQuest(
			ServerPlayer player,
			ActiveQuest active,
			QuestDefinition def
	) {
		boolean changed = false;
		List<QuestObjective> objectives = def.objectives();
		active.ensureObjectiveSize(objectives.size());

		for (int i = 0; i < objectives.size(); i++) {
			QuestObjective objective = objectives.get(i);
			if (objective.type() == ObjectiveType.COLLECT_ITEM) {
				int available = Math.min(objective.count(), countMatchingInventoryItems(player.getInventory(), objective));
				if (active.getProgress(i) != available) {
					active.setProgress(i, available);
					changed = true;
				}
			}
		}
		return changed;
	}

	/**
	 * Main 36-slot storage (hotbar + backpack). Version-isolated: 1.21.5+ made the field private
	 * and moved offhand/armor into EntityEquipment.
	 */
	private static NonNullList<ItemStack> mainInventoryItems(Inventory inventory) {
		//? if >=1.21.5 {
		/*return inventory.getNonEquipmentItems();*/
		//?} else {
		return inventory.items;
		//?}
	}

	public static int countMatchingInventoryItems(Inventory inventory, QuestObjective objective) {
		int total = 0;
		for (ItemStack stack : mainInventoryItems(inventory)) {
			if (!stack.isEmpty() && matchesItemObjective(stack, objective)) {
				total += stack.getCount();
			}
		}
		ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
		if (!offhand.isEmpty() && matchesItemObjective(offhand, objective)) {
			total += offhand.getCount();
		}
		return total;
	}

	public static void consumeMatchingInventoryItems(ServerPlayer player, QuestObjective objective, int amount) {
		int remaining = amount;
		Inventory inventory = player.getInventory();
		remaining = consumeFromList(mainInventoryItems(inventory), objective, remaining);
		if (remaining > 0) {
			ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
			if (!offhand.isEmpty() && matchesItemObjective(offhand, objective)) {
				int toTake = Math.min(remaining, offhand.getCount());
				offhand.shrink(toTake);
				if (offhand.isEmpty()) {
					inventory.setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
				}
			}
		}
		inventory.setChanged();
		player.inventoryMenu.broadcastChanges();
	}

	private static int consumeFromList(NonNullList<ItemStack> stacks, QuestObjective objective, int remaining) {
		for (int i = 0; i < stacks.size() && remaining > 0; i++) {
			ItemStack stack = stacks.get(i);
			if (!stack.isEmpty() && matchesItemObjective(stack, objective)) {
				int toTake = Math.min(remaining, stack.getCount());
				stack.shrink(toTake);
				if (stack.isEmpty()) {
					stacks.set(i, ItemStack.EMPTY);
				}
				remaining -= toTake;
			}
		}
		return remaining;
	}

	public static boolean matchesItemObjective(ItemStack stack, QuestObjective objective) {
		if (objective.isTag()) {
			TagKey<Item> tagKey = TagKey.create(Registries.ITEM, objective.targetLocation());
			return stack.is(tagKey);
		}
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return itemId.equals(objective.targetLocation());
	}

	public static void notifyReadyToTurnIn(ServerPlayer player, QuestDefinition def) {
		Component msg = Component.translatable("quest.wanderers_quests.notify.ready_to_turn_in", def.getColoredTitle())
				.withStyle(ChatFormatting.GREEN);
		player.displayClientMessage(msg, true);
		player.sendSystemMessage(msg);
		player.serverLevel().playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.EXPERIENCE_ORB_PICKUP,
				SoundSource.PLAYERS,
				0.8F,
				1.15F
		);
	}

	public static void notifyRankUp(ServerPlayer player, AdventurerRank newRank) {
		Component rankUpMsg = Component.translatable(
				"quest.wanderers_quests.notify.rank_up",
				newRank.getLevel(),
				newRank.getDisplayName()
		).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		player.sendSystemMessage(rankUpMsg);

		ServerLevel level = player.serverLevel();
		level.playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
				SoundSource.PLAYERS,
				0.9F,
				1.0F
		);
		level.sendParticles(
				ParticleTypes.TOTEM_OF_UNDYING,
				player.getX(),
				player.getY() + 1.0,
				player.getZ(),
				30,
				0.5,
				0.8,
				0.5,
				0.15
		);
	}

	public static int giveOrDropReward(ServerPlayer player, ItemStack rawStack) {
		return giveOrDropReward(player, rawStack, null);
	}

	/**
	 * Unified, safe reward delivery for ALL quest item rewards (static, dynamic, SPECIAL Layer 1/2, and loot tables).
	 * Always operates on copies, splits any oversized stack into valid maxStackSize chunks, attempts inventory
	 * insertion without relying on Inventory#add's boolean return value, and spawns any remaining stack cleanly
	 * at player.getY() + 0.5 with near-zero velocity.
	 *
	 * @return number of item stacks that dropped on the ground at the player's feet.
	 */
	private static int giveOrDropReward(ServerPlayer player, ItemStack rawStack, @Nullable ResourceLocation questId) {
		if (player == null || rawStack == null || rawStack.isEmpty()) {
			return 0;
		}

		ItemStack workingCopy = rawStack.copy();
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(workingCopy.getItem());
		int maxStackSize = Math.max(1, workingCopy.getMaxStackSize());
		int remaining = workingCopy.getCount();
		int droppedStacks = 0;

		while (remaining > 0) {
			int chunkCount = Math.min(remaining, maxStackSize);
			ItemStack chunk = workingCopy.copy();
			chunk.setCount(chunkCount);
			remaining -= chunkCount;

			player.getInventory().add(chunk);
			int remainingAfterAdd = chunk.isEmpty() ? 0 : chunk.getCount();
			boolean spawned = false;

			if (!chunk.isEmpty()) {
				ServerLevel level = player.serverLevel();
				ItemEntity itemEntity = new ItemEntity(
						level,
						player.getX(),
						player.getY() + 0.5D,
						player.getZ(),
						chunk.copy()
				);
				itemEntity.setDeltaMovement(0.0D, 0.1D, 0.0D);
				itemEntity.setPickUpDelay(10);
				itemEntity.setThrower(player);
				itemEntity.setTarget(player.getUUID());
				spawned = level.addFreshEntity(itemEntity);
				if (spawned) {
					droppedStacks++;
				}
			}

			WanderersQuestsMod.LOGGER.debug(
					"[RewardDebug] questId={} | item={} | initialCount={} | remainingAfterAdd={} | addFreshEntity={}",
					questId,
					itemId,
					chunkCount,
					remainingAfterAdd,
					spawned
			);
		}

		return droppedStacks;
	}

	private static List<ItemStack> collectLootTableRewards(ServerPlayer player, ResourceLocation lootTableId) {
		ServerLevel level = player.serverLevel();
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, lootTableId);
		LootTable lootTable = player.server.reloadableRegistries().getLootTable(key);
		if (lootTable == LootTable.EMPTY) {
			return List.of();
		}

		LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.THIS_ENTITY, player)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withLuck(player.getLuck())
				.create(LootContextParamSets.GIFT);

		List<ItemStack> collected = new ArrayList<>();
		for (ItemStack stack : lootTable.getRandomItems(params)) {
			if (stack != null && !stack.isEmpty()) {
				collected.add(stack.copy());
			}
		}
		return collected;
	}
}
