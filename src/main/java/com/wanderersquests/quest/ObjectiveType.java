package com.wanderersquests.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;
import java.util.Optional;

public enum ObjectiveType {
	KILL_ENTITY,
	COLLECT_ITEM,
	CRAFT_ITEM,
	VISIT_BIOME,
	VISIT_STRUCTURE,
	KILL_BOSS;

	public static final Codec<ObjectiveType> CODEC = Codec.STRING.comapFlatMap(
			value -> fromString(value)
					.map(DataResult::success)
					.orElseGet(() -> DataResult.error(() -> "Unknown objective type: " + value)),
			ObjectiveType::name
	);

	public String getTranslationKey() {
		return "objective_type.wanderers_quests." + name().toLowerCase(Locale.ROOT);
	}

	public MutableComponent getDisplayName() {
		return Component.translatable(getTranslationKey());
	}

	public static Optional<ObjectiveType> fromString(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String normalized = raw.trim().toUpperCase(Locale.ROOT);
		for (ObjectiveType type : values()) {
			if (type.name().equals(normalized)) {
				return Optional.of(type);
			}
		}
		return Optional.empty();
	}
}
