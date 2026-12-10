package com.wanderersquests.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class PlayerQuestData {
	public static final Codec<PlayerQuestData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("reputation", 0).forGetter(PlayerQuestData::getReputation),
			Codec.INT.optionalFieldOf("rank", 1).forGetter(PlayerQuestData::getRank),
			ActiveQuest.CODEC.listOf().optionalFieldOf("active_quests", List.of()).forGetter(PlayerQuestData::getActiveQuests),
			Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("completed_counts", Map.of()).forGetter(PlayerQuestData::getCompletedCounts),
			Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(PlayerQuestData::getCooldowns),
			ResourceLocation.CODEC.optionalFieldOf("pinned_quest_id").forGetter(PlayerQuestData::getPinnedQuestId),
			Codec.INT.optionalFieldOf("offer_rotation_nonce", 0).forGetter(PlayerQuestData::getOfferRotationNonce)
	).apply(instance, PlayerQuestData::new));

	private int reputation;
	private int rank;
	private final List<ActiveQuest> activeQuests;
	private final Map<ResourceLocation, Integer> completedCounts;
	private final Map<ResourceLocation, Long> cooldowns;
	private Optional<ResourceLocation> pinnedQuestId;
	private int offerRotationNonce;

	public PlayerQuestData() {
		this(0, 1, List.of(), Map.of(), Map.of(), Optional.empty(), 0);
	}

	public PlayerQuestData(
			int reputation,
			int rank,
			List<ActiveQuest> activeQuests,
			Map<ResourceLocation, Integer> completedCounts,
			Map<ResourceLocation, Long> cooldowns,
			Optional<ResourceLocation> pinnedQuestId
	) {
		this(reputation, rank, activeQuests, completedCounts, cooldowns, pinnedQuestId, 0);
	}

	public PlayerQuestData(
			int reputation,
			int rank,
			List<ActiveQuest> activeQuests,
			Map<ResourceLocation, Integer> completedCounts,
			Map<ResourceLocation, Long> cooldowns,
			Optional<ResourceLocation> pinnedQuestId,
			int offerRotationNonce
	) {
		this.reputation = Math.max(0, reputation);
		this.rank = AdventurerRank.fromReputation(this.reputation).getLevel();
		this.activeQuests = new ArrayList<>();
		if (activeQuests != null) {
			for (ActiveQuest quest : activeQuests) {
				this.activeQuests.add(quest.copy());
			}
		}
		this.completedCounts = completedCounts == null ? new LinkedHashMap<>() : new LinkedHashMap<>(completedCounts);
		this.cooldowns = cooldowns == null ? new LinkedHashMap<>() : new LinkedHashMap<>(cooldowns);
		this.pinnedQuestId = pinnedQuestId == null ? Optional.empty() : pinnedQuestId;
		this.offerRotationNonce = Math.max(0, offerRotationNonce);
	}

	public int getReputation() {
		return reputation;
	}

	public int getRank() {
		return rank;
	}

	public AdventurerRank getAdventurerRank() {
		return AdventurerRank.fromLevel(rank);
	}

	public void setReputation(int reputation) {
		this.reputation = Math.max(0, reputation);
		this.rank = AdventurerRank.fromReputation(this.reputation).getLevel();
	}

	public boolean addReputation(int delta) {
		int previousRank = this.rank;
		long updated = (long) this.reputation + delta;
		this.reputation = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, updated));
		this.rank = AdventurerRank.fromReputation(this.reputation).getLevel();
		return this.rank > previousRank;
	}

	public List<ActiveQuest> getActiveQuests() {
		return activeQuests;
	}

	public Optional<ActiveQuest> getActiveQuest(ResourceLocation questId) {
		for (ActiveQuest quest : activeQuests) {
			if (quest.getQuestId().equals(questId)) {
				return Optional.of(quest);
			}
		}
		return Optional.empty();
	}

	public boolean hasActiveQuest(ResourceLocation questId) {
		return getActiveQuest(questId).isPresent();
	}

	public boolean removeActiveQuest(ResourceLocation questId) {
		boolean removed = activeQuests.removeIf(q -> q.getQuestId().equals(questId));
		if (removed && pinnedQuestId.isPresent() && pinnedQuestId.get().equals(questId)) {
			pinnedQuestId = activeQuests.isEmpty()
					? Optional.empty()
					: Optional.of(activeQuests.get(0).getQuestId());
		}
		return removed;
	}

	public Map<ResourceLocation, Integer> getCompletedCounts() {
		return completedCounts;
	}

	public int getTotalCompletedQuests() {
		int sum = 0;
		for (int count : completedCounts.values()) {
			sum += Math.max(0, count);
		}
		return sum;
	}

	public void incrementCompletedCount(ResourceLocation questId) {
		completedCounts.merge(questId, 1, Integer::sum);
	}

	public Map<ResourceLocation, Long> getCooldowns() {
		return cooldowns;
	}

	public void purgeExpiredCooldowns(long currentGameTime) {
		cooldowns.entrySet().removeIf(entry -> entry.getValue() <= currentGameTime);
	}

	public boolean isOnCooldown(ResourceLocation questId, long currentGameTime) {
		Long expiry = cooldowns.get(questId);
		if (expiry == null) {
			return false;
		}
		if (expiry <= currentGameTime) {
			cooldowns.remove(questId);
			return false;
		}
		return true;
	}

	public long getRemainingCooldownTicks(ResourceLocation questId, long currentGameTime) {
		Long expiry = cooldowns.get(questId);
		if (expiry == null || expiry <= currentGameTime) {
			return 0L;
		}
		return expiry - currentGameTime;
	}

	public Optional<ResourceLocation> getPinnedQuestId() {
		return pinnedQuestId;
	}

	public void setPinnedQuestId(Optional<ResourceLocation> pinnedQuestId) {
		this.pinnedQuestId = pinnedQuestId == null ? Optional.empty() : pinnedQuestId;
	}

	public int getOfferRotationNonce() {
		return offerRotationNonce;
	}

	public void incrementOfferRotationNonce() {
		this.offerRotationNonce++;
	}

	/**
	 * Safely removes orphaned references to quests that no longer exist in the active catalog
	 * (for example, dynamic compat_* contracts belonging to an uninstalled external mod).
	 * Reputation and adventurer rank are never reduced.
	 */
	public int purgeOrphanQuests(Set<ResourceLocation> validQuestIds) {
		if (validQuestIds == null) {
			return 0;
		}
		int purged = 0;

		Iterator<ActiveQuest> activeIt = activeQuests.iterator();
		while (activeIt.hasNext()) {
			ActiveQuest active = activeIt.next();
			if (!validQuestIds.contains(active.getQuestId())) {
				activeIt.remove();
				purged++;
			}
		}

		Iterator<Map.Entry<ResourceLocation, Long>> cooldownIt = cooldowns.entrySet().iterator();
		while (cooldownIt.hasNext()) {
			if (!validQuestIds.contains(cooldownIt.next().getKey())) {
				cooldownIt.remove();
				purged++;
			}
		}

		Iterator<Map.Entry<ResourceLocation, Integer>> historyIt = completedCounts.entrySet().iterator();
		while (historyIt.hasNext()) {
			ResourceLocation id = historyIt.next().getKey();
			if (!validQuestIds.contains(id) && id.getPath().startsWith("compat_")) {
				historyIt.remove();
				purged++;
			}
		}

		if (pinnedQuestId.isPresent()) {
			ResourceLocation pinned = pinnedQuestId.get();
			if (!validQuestIds.contains(pinned) || !hasActiveQuest(pinned)) {
				pinnedQuestId = activeQuests.isEmpty()
						? Optional.empty()
						: Optional.of(activeQuests.get(0).getQuestId());
				purged++;
			}
		}

		return purged;
	}

	public void reset() {
		this.reputation = 0;
		this.rank = AdventurerRank.NOVICE.getLevel();
		this.activeQuests.clear();
		this.completedCounts.clear();
		this.cooldowns.clear();
		this.pinnedQuestId = Optional.empty();
		this.offerRotationNonce = 0;
	}

	public PlayerQuestData copy() {
		return new PlayerQuestData(
				reputation,
				rank,
				activeQuests,
				completedCounts,
				cooldowns,
				pinnedQuestId,
				offerRotationNonce
		);
	}
}
