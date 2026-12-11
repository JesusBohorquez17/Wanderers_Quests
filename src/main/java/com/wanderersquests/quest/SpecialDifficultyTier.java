package com.wanderersquests.quest;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;

import java.util.Optional;

public enum SpecialDifficultyTier {
	TIER_I(1, "tier_1", 1200, 2000, 200, 260, 3, ChatFormatting.GOLD),
	TIER_II(2, "tier_2", 2001, 3200, 261, 350, 4, ChatFormatting.RED),
	TIER_III(3, "tier_3", 3201, 4500, 351, 450, 5, ChatFormatting.DARK_RED);

	private final int level;
	private final String id;
	private final int minXp;
	private final int maxXp;
	private final int minReputation;
	private final int maxReputation;
	private final int suggestedRank;
	private final ChatFormatting chatColor;

	SpecialDifficultyTier(
			int level,
			String id,
			int minXp,
			int maxXp,
			int minReputation,
			int maxReputation,
			int suggestedRank,
			ChatFormatting chatColor
	) {
		this.level = level;
		this.id = id;
		this.minXp = minXp;
		this.maxXp = maxXp;
		this.minReputation = minReputation;
		this.maxReputation = maxReputation;
		this.suggestedRank = suggestedRank;
		this.chatColor = chatColor;
	}

	public int getLevel() {
		return level;
	}

	public String getId() {
		return id;
	}

	public int getMinXp() {
		return minXp;
	}

	public int getMaxXp() {
		return maxXp;
	}

	public int getMinReputation() {
		return minReputation;
	}

	public int getMaxReputation() {
		return maxReputation;
	}

	public int getSuggestedRank() {
		return suggestedRank;
	}

	public ChatFormatting getChatColor() {
		return chatColor;
	}

	public int rollXp(RandomSource random) {
		return minXp + random.nextInt(maxXp - minXp + 1);
	}

	public int rollReputation(RandomSource random) {
		return minReputation + random.nextInt(maxReputation - minReputation + 1);
	}

	public String getTranslationKey() {
		return "special_tier.wanderers_quests." + id;
	}

	public MutableComponent getDisplayName() {
		return Component.translatable(getTranslationKey()).withStyle(chatColor);
	}

	public static Optional<SpecialDifficultyTier> fromLevel(int level) {
		for (SpecialDifficultyTier tier : values()) {
			if (tier.level == level) {
				return Optional.of(tier);
			}
		}
		return Optional.empty();
	}
}
