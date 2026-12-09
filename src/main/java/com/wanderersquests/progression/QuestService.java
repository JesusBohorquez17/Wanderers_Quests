package com.wanderersquests.progression;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestManager;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.QuestReward;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class QuestService {
	private static Consumer<ServerPlayer> syncCallback = player -> {
	};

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

		return finalizeCompletionAndGrantRewards(player, data, def);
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

		return finalizeCompletionAndGrantRewards(player, data, def);
	}

	private static ActionResult finalizeCompletionAndGrantRewards(
			ServerPlayer player,
			PlayerQuestData data,
			QuestDefinition def
	) {
		data.removeActiveQuest(def.id());
		data.incrementCompletedCount(def.id());

		ModConfig config = ModConfig.get();
		int finalXp = Math.max(0, (int) Math.round(def.rewards().xp() * config.rewardXpMultiplier));
		int finalRep = Math.max(0, (int) Math.round(def.rewards().reputation() * config.reputationMultiplier));

		if (finalXp > 0) {
			player.giveExperiencePoints(finalXp);
		}

		for (QuestReward.RewardItem rewardItem : def.rewards().items()) {
			for (ItemStack stack : rewardItem.createItemStacks()) {
				giveOrDropItem(player, stack);
			}
		}

		def.rewards().lootTable().ifPresent(lootTableId -> grantLootTableReward(player, lootTableId));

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

	public static List<ResourceLocation> generateOffers(ServerPlayer player, String npcArchetype, UUID npcUuid) {
		long gameTime = player.serverLevel().getGameTime();
		PlayerQuestData data = QuestAttachments.get(player);
		AdventurerRank playerRank = data.getAdventurerRank();
		int maxOffers = Math.max(1, playerRank.getMaxOfferedQuests());
		ModConfig config = ModConfig.get();

		int maxExternalSlots = config.enableExternalModQuests
				? Math.min(maxOffers, Math.max(0, (int) Math.floor(maxOffers * config.maxExternalOfferRatio)))
				: 0;

		List<QuestDefinition> nativePrimary = new ArrayList<>();
		List<QuestDefinition> nativeAny = new ArrayList<>();
		List<QuestDefinition> nativeOther = new ArrayList<>();

		List<QuestDefinition> externalPrimary = new ArrayList<>();
		List<QuestDefinition> externalAny = new ArrayList<>();
		List<QuestDefinition> externalOther = new ArrayList<>();

		for (QuestDefinition def : QuestManager.getInstance().getAllQuests()) {
			if (def.minRank() > data.getRank()) {
				continue;
			}
			if (data.hasActiveQuest(def.id())) {
				continue;
			}
			if (data.isOnCooldown(def.id(), gameTime)) {
				continue;
			}

			boolean external = def.isExternalCompat();
			if (external && maxExternalSlots <= 0) {
				continue;
			}

			if (def.matchesNpcArchetype(npcArchetype)) {
				(external ? externalPrimary : nativePrimary).add(def);
			} else if ("any".equals(def.archetype())) {
				(external ? externalAny : nativeAny).add(def);
			} else {
				(external ? externalOther : nativeOther).add(def);
			}
		}

		boolean hasNative = !nativePrimary.isEmpty() || !nativeAny.isEmpty() || !nativeOther.isEmpty();
		boolean hasExternal = !externalPrimary.isEmpty() || !externalAny.isEmpty() || !externalOther.isEmpty();
		if (!hasNative && !hasExternal) {
			return List.of();
		}

		long rotationInterval = Math.max(1, config.questRotationTicks);
		long rotationWindow = gameTime / rotationInterval;
		long seed = computeOfferSeed(npcUuid, player.getUUID(), rotationWindow);
		RandomSource random = RandomSource.create(seed);

		List<ResourceLocation> selected = new ArrayList<>(maxOffers);

		// 1. Select up to maxExternalSlots from external dynamic quests (respecting maxExternalOfferRatio)
		if (maxExternalSlots > 0 && hasExternal) {
			pickWeightedFromTier(externalPrimary, playerRank, random, maxExternalSlots, selected);
			if (selected.size() < maxExternalSlots) {
				pickWeightedFromTier(externalAny, playerRank, random, maxExternalSlots, selected);
			}
			if (selected.size() < maxExternalSlots) {
				pickWeightedFromTier(externalOther, playerRank, random, maxExternalSlots, selected);
			}
		}

		// 2. Fill all remaining slots with native/curated quests
		if (selected.size() < maxOffers && hasNative) {
			pickWeightedFromTier(nativePrimary, playerRank, random, maxOffers, selected);
			if (selected.size() < maxOffers) {
				pickWeightedFromTier(nativeAny, playerRank, random, maxOffers, selected);
			}
			if (selected.size() < maxOffers) {
				pickWeightedFromTier(nativeOther, playerRank, random, maxOffers, selected);
			}
		}

		// 3. Interleave deterministically using the same daily/NPC seed for natural visual variety
		for (int i = selected.size() - 1; i > 0; i--) {
			int j = random.nextInt(i + 1);
			if (i != j) {
				ResourceLocation tmp = selected.get(i);
				selected.set(i, selected.get(j));
				selected.set(j, tmp);
			}
		}

		return List.copyOf(selected);
	}

	private static void pickWeightedFromTier(
			List<QuestDefinition> tierCandidates,
			AdventurerRank playerRank,
			RandomSource random,
			int maxOffers,
			List<ResourceLocation> selected
	) {
		if (tierCandidates.isEmpty() || selected.size() >= maxOffers) {
			return;
		}

		List<QuestDefinition> remaining = new ArrayList<>(tierCandidates);
		Map<QuestRarity, List<QuestDefinition>> byRarity = new EnumMap<>(QuestRarity.class);
		for (QuestDefinition def : remaining) {
			byRarity.computeIfAbsent(def.rarity(), r -> new ArrayList<>()).add(def);
		}

		while (selected.size() < maxOffers && !remaining.isEmpty()) {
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

			if (!selected.contains(chosen.id())) {
				selected.add(chosen.id());
			}
		}
	}

	private static long computeOfferSeed(UUID npcUuid, UUID playerUuid, long rotationWindow) {
		long seed = rotationWindow * 0x9E3779B97F4A7C15L;
		if (npcUuid != null) {
			seed ^= npcUuid.getMostSignificantBits() * 31L + npcUuid.getLeastSignificantBits();
		}
		if (playerUuid != null) {
			seed ^= Long.rotateLeft(playerUuid.getMostSignificantBits(), 17) ^ playerUuid.getLeastSignificantBits();
		}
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

	private static void giveOrDropItem(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false);
		}
	}

	private static void grantLootTableReward(ServerPlayer player, ResourceLocation lootTableId) {
		ServerLevel level = player.serverLevel();
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, lootTableId);
		LootTable lootTable = player.server.reloadableRegistries().getLootTable(key);
		if (lootTable == LootTable.EMPTY) {
			return;
		}

		LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.THIS_ENTITY, player)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withLuck(player.getLuck())
				.create(LootContextParamSets.GIFT);

		for (ItemStack stack : lootTable.getRandomItems(params)) {
			giveOrDropItem(player, stack.copy());
		}
	}
}
