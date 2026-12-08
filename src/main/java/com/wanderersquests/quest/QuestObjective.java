package com.wanderersquests.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

public record QuestObjective(ObjectiveType type, String target, int count) {
	private static final Codec<String> TARGET_CODEC = Codec.STRING.comapFlatMap(
			raw -> {
				if (raw == null || raw.isBlank()) {
					return DataResult.error(() -> "Objective target cannot be empty");
				}
				String trimmed = raw.trim();
				String rawLoc = trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
				if (ResourceLocation.tryParse(rawLoc) == null) {
					return DataResult.error(() -> "Invalid objective target ResourceLocation or #tag: " + raw);
				}
				return DataResult.success(trimmed);
			},
			s -> s
	);

	public static final Codec<QuestObjective> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ObjectiveType.CODEC.fieldOf("type").forGetter(QuestObjective::type),
			TARGET_CODEC.fieldOf("target").forGetter(QuestObjective::target),
			Codec.intRange(1, 1_000_000).fieldOf("count").forGetter(QuestObjective::count)
	).apply(instance, QuestObjective::new));

	public boolean isTag() {
		return target.startsWith("#");
	}

	public ResourceLocation targetLocation() {
		return ResourceLocation.parse(isTag() ? target.substring(1) : target);
	}
}
