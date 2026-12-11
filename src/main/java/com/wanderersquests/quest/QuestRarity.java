package com.wanderersquests.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

import java.util.Locale;
import java.util.Optional;

public enum QuestRarity {
	COMMON("common", 0xB0B0B0, ChatFormatting.GRAY, 1, 10, 50),
	UNCOMMON("uncommon", 0x55FF55, ChatFormatting.GREEN, 2, 25, 120),
	RARE("rare", 0x5555FF, ChatFormatting.BLUE, 3, 60, 250),
	EPIC("epic", 0xAA00AA, ChatFormatting.DARK_PURPLE, 4, 150, 500),
	LEGENDARY("legendary", 0xFFAA00, ChatFormatting.GOLD, 5, 400, 1200),
	SPECIAL("special", 0xFF2E63, ChatFormatting.LIGHT_PURPLE, 1, 200, 1200);

	public static final Codec<QuestRarity> CODEC = Codec.STRING.comapFlatMap(
			value -> fromString(value)
					.map(DataResult::success)
					.orElseGet(() -> DataResult.error(() -> "Unknown quest rarity: " + value)),
			QuestRarity::name
	);

	private final String id;
	private final int colorHex;
	private final ChatFormatting chatFormatting;
	private final int minRank;
	private final int baseReputation;
	private final int baseXp;

	QuestRarity(String id, int colorHex, ChatFormatting chatFormatting, int minRank, int baseReputation, int baseXp) {
		this.id = id;
		this.colorHex = colorHex;
		this.chatFormatting = chatFormatting;
		this.minRank = minRank;
		this.baseReputation = baseReputation;
		this.baseXp = baseXp;
	}

	public String getId() {
		return id;
	}

	public int getColorHex() {
		return colorHex;
	}

	public ChatFormatting getChatFormatting() {
		return chatFormatting;
	}

	public int getMinRank() {
		return minRank;
	}

	public int getBaseReputation() {
		return baseReputation;
	}

	public int getBaseXp() {
		return baseXp;
	}

	public boolean isSpecial() {
		return this == SPECIAL;
	}

	public String getTranslationKey() {
		return "rarity.wanderers_quests." + id;
	}

	public MutableComponent getDisplayName() {
		return Component.translatable(getTranslationKey())
				.withStyle(style -> style.withColor(TextColor.fromRgb(colorHex)));
	}

	public static Optional<QuestRarity> fromString(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String normalized = raw.trim().toUpperCase(Locale.ROOT);
		for (QuestRarity rarity : values()) {
			if (rarity.name().equals(normalized) || rarity.id.equalsIgnoreCase(normalized)) {
				return Optional.of(rarity);
			}
		}
		return Optional.empty();
	}
}
