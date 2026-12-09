package com.wanderersquests.progression;

import com.wanderersquests.quest.QuestRarity;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public enum AdventurerRank {
	NOVICE(1, "novice", 0, 3, 5, Map.of(
			QuestRarity.COMMON, 100
	)),
	BRONZE(2, "bronze", 100, 3, 6, Map.of(
			QuestRarity.COMMON, 60,
			QuestRarity.UNCOMMON, 40
	)),
	SILVER(3, "silver", 350, 4, 7, Map.of(
			QuestRarity.COMMON, 30,
			QuestRarity.UNCOMMON, 40,
			QuestRarity.RARE, 30
	)),
	GOLD(4, "gold", 900, 4, 7, Map.of(
			QuestRarity.COMMON, 10,
			QuestRarity.UNCOMMON, 25,
			QuestRarity.RARE, 35,
			QuestRarity.EPIC, 30
	)),
	MASTER(5, "master", 2000, 5, 8, Map.of(
			QuestRarity.UNCOMMON, 15,
			QuestRarity.RARE, 30,
			QuestRarity.EPIC, 35,
			QuestRarity.LEGENDARY, 20
	));

	private final int level;
	private final String id;
	private final int minReputation;
	private final int maxActiveQuests;
	private final int maxOfferedQuests;
	private final Map<QuestRarity, Integer> rarityWeights;
	private final int totalWeight;

	AdventurerRank(
			int level,
			String id,
			int minReputation,
			int maxActiveQuests,
			int maxOfferedQuests,
			Map<QuestRarity, Integer> weights
	) {
		this.level = level;
		this.id = id;
		this.minReputation = minReputation;
		this.maxActiveQuests = maxActiveQuests;
		this.maxOfferedQuests = maxOfferedQuests;
		EnumMap<QuestRarity, Integer> ordered = new EnumMap<>(QuestRarity.class);
		int sum = 0;
		for (QuestRarity rarity : QuestRarity.values()) {
			Integer weight = weights.get(rarity);
			if (weight != null && weight > 0) {
				ordered.put(rarity, weight);
				sum += weight;
			}
		}
		this.rarityWeights = Collections.unmodifiableMap(ordered);
		this.totalWeight = sum;
	}

	public int getLevel() {
		return level;
	}

	public String getId() {
		return id;
	}

	public int getMinReputation() {
		return minReputation;
	}

	public int getMaxActiveQuests() {
		return maxActiveQuests;
	}

	public int getMaxOfferedQuests() {
		return maxOfferedQuests;
	}

	public Map<QuestRarity, Integer> getRarityWeights() {
		return rarityWeights;
	}

	public String getTranslationKey() {
		return "rank.wanderers_quests." + id;
	}

	public MutableComponent getDisplayName() {
		return Component.translatable(getTranslationKey());
	}

	public Optional<AdventurerRank> getNextRank() {
		if (level >= MASTER.level) {
			return Optional.empty();
		}
		return Optional.of(fromLevel(level + 1));
	}

	public QuestRarity rollRarity(RandomSource random) {
		if (totalWeight <= 0) {
			return QuestRarity.COMMON;
		}
		int roll = random.nextInt(totalWeight);
		int cumulative = 0;
		for (Map.Entry<QuestRarity, Integer> entry : rarityWeights.entrySet()) {
			cumulative += entry.getValue();
			if (roll < cumulative) {
				return entry.getKey();
			}
		}
		return QuestRarity.COMMON;
	}

	public static AdventurerRank fromLevel(int level) {
		int clamped = Math.max(1, Math.min(MASTER.level, level));
		for (AdventurerRank rank : values()) {
			if (rank.level == clamped) {
				return rank;
			}
		}
		return NOVICE;
	}

	public static AdventurerRank fromReputation(int reputation) {
		AdventurerRank[] all = values();
		for (int i = all.length - 1; i >= 0; i--) {
			if (reputation >= all[i].minReputation) {
				return all[i];
			}
		}
		return NOVICE;
	}
}
