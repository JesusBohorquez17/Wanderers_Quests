package com.wanderersquests.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public record QuestDefinition(
		ResourceLocation id,
		QuestRarity rarity,
		int minRank,
		String archetype,
		String titleKey,
		String descriptionKey,
		List<QuestObjective> objectives,
		QuestReward rewards
) {
	public static final Set<String> VALID_ARCHETYPES = Set.of(
			"any",
			"explorer",
			"hunter",
			"cartographer",
			"merchant"
	);

	private static final Codec<String> ARCHETYPE_CODEC = Codec.STRING.comapFlatMap(
			raw -> {
				if (raw == null || raw.isBlank()) {
					return DataResult.error(() -> "Quest archetype cannot be blank");
				}
				String normalized = raw.trim().toLowerCase(Locale.ROOT);
				if (!VALID_ARCHETYPES.contains(normalized)) {
					return DataResult.error(() -> "Invalid quest archetype '" + raw + "'. Expected one of: " + VALID_ARCHETYPES);
				}
				return DataResult.success(normalized);
			},
			s -> s
	);

	private static final Codec<List<QuestObjective>> OBJECTIVES_CODEC = QuestObjective.CODEC.listOf().comapFlatMap(
			list -> list.isEmpty()
					? DataResult.error(() -> "Quest definition must contain at least 1 objective")
					: DataResult.success(List.copyOf(list)),
			list -> list
	);

	public static final Codec<QuestDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("id").forGetter(QuestDefinition::id),
			QuestRarity.CODEC.fieldOf("rarity").forGetter(QuestDefinition::rarity),
			Codec.intRange(1, 5).fieldOf("min_rank").forGetter(QuestDefinition::minRank),
			ARCHETYPE_CODEC.optionalFieldOf("archetype", "any").forGetter(QuestDefinition::archetype),
			Codec.STRING.fieldOf("title_key").forGetter(QuestDefinition::titleKey),
			Codec.STRING.fieldOf("description_key").forGetter(QuestDefinition::descriptionKey),
			OBJECTIVES_CODEC.fieldOf("objectives").forGetter(QuestDefinition::objectives),
			QuestReward.CODEC.fieldOf("rewards").forGetter(QuestDefinition::rewards)
	).apply(instance, QuestDefinition::new));

	public QuestDefinition {
		archetype = archetype == null ? "any" : archetype.trim().toLowerCase(Locale.ROOT);
		objectives = List.copyOf(objectives);
	}

	public MutableComponent getTitle() {
		return Component.translatable(titleKey);
	}

	public MutableComponent getColoredTitle() {
		return Component.translatable(titleKey)
				.withStyle(style -> style.withColor(TextColor.fromRgb(rarity.getColorHex())));
	}

	public MutableComponent getDescription() {
		return Component.translatable(descriptionKey);
	}

	public boolean matchesNpcArchetype(String npcArchetype) {
		if (npcArchetype == null || npcArchetype.isBlank()) {
			return true;
		}
		String normalizedNpc = npcArchetype.trim().toLowerCase(Locale.ROOT);
		if ("any".equals(normalizedNpc) || "explorer".equals(normalizedNpc)) {
			return true;
		}
		if (normalizedNpc.equals(this.archetype)) {
			return true;
		}
		if (!"any".equals(this.archetype)) {
			return false;
		}
		return switch (normalizedNpc) {
			case "hunter" -> objectives.stream().anyMatch(obj ->
					obj.type() == ObjectiveType.KILL_ENTITY || obj.type() == ObjectiveType.KILL_BOSS);
			case "cartographer" -> objectives.stream().anyMatch(obj ->
					obj.type() == ObjectiveType.VISIT_BIOME || obj.type() == ObjectiveType.VISIT_STRUCTURE);
			case "merchant" -> objectives.stream().anyMatch(obj ->
					obj.type() == ObjectiveType.COLLECT_ITEM);
			default -> true;
		};
	}
}
