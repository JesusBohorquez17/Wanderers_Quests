package com.wanderersquests.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.NpcArchetype;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public record QuestDefinition(
		ResourceLocation id,
		QuestRarity rarity,
		int minRank,
		String archetype,
		String titleKey,
		String descriptionKey,
		List<QuestObjective> objectives,
		QuestReward rewards,
		Optional<String> sourceModId,
		Optional<String> dynamicTitleArg,
		int specialTier
) {
	public static final Set<String> VALID_ARCHETYPES = Set.of(
			"any",
			"explorer",
			"hunter",
			"gatherer",
			"cartographer",
			"merchant",
			"village_chief"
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
			QuestReward.CODEC.fieldOf("rewards").forGetter(QuestDefinition::rewards),
			Codec.STRING.optionalFieldOf("source_mod_id").forGetter(QuestDefinition::sourceModId),
			Codec.STRING.optionalFieldOf("dynamic_title_arg").forGetter(QuestDefinition::dynamicTitleArg),
			Codec.intRange(0, 3).optionalFieldOf("special_tier", 0).forGetter(QuestDefinition::specialTier)
	).apply(instance, QuestDefinition::new));

	public QuestDefinition(
			ResourceLocation id,
			QuestRarity rarity,
			int minRank,
			String archetype,
			String titleKey,
			String descriptionKey,
			List<QuestObjective> objectives,
			QuestReward rewards
	) {
		this(id, rarity, minRank, archetype, titleKey, descriptionKey, objectives, rewards, Optional.empty(), Optional.empty(), 0);
	}

	public QuestDefinition(
			ResourceLocation id,
			QuestRarity rarity,
			int minRank,
			String archetype,
			String titleKey,
			String descriptionKey,
			List<QuestObjective> objectives,
			QuestReward rewards,
			Optional<String> sourceModId,
			Optional<String> dynamicTitleArg
	) {
		this(id, rarity, minRank, archetype, titleKey, descriptionKey, objectives, rewards, sourceModId, dynamicTitleArg, 0);
	}

	public QuestDefinition {
		archetype = archetype == null ? "any" : archetype.trim().toLowerCase(Locale.ROOT);
		objectives = List.copyOf(objectives);
		sourceModId = normalizeOptional(sourceModId);
		dynamicTitleArg = normalizeOptional(dynamicTitleArg);
		specialTier = Math.max(0, Math.min(3, specialTier));
	}

	private static Optional<String> normalizeOptional(Optional<String> raw) {
		if (raw == null || raw.isEmpty()) {
			return Optional.empty();
		}
		String trimmed = raw.get().trim();
		return trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed);
	}

	public boolean isExternalCompat() {
		return sourceModId.isPresent();
	}

	public boolean isSpecial() {
		return rarity == QuestRarity.SPECIAL;
	}

	public Optional<SpecialDifficultyTier> getSpecialTierEnum() {
		return SpecialDifficultyTier.fromLevel(specialTier);
	}

	public MutableComponent getTitle() {
		return resolveDynamicArgComponent()
				.map(arg -> Component.translatable(titleKey, arg))
				.orElseGet(() -> Component.translatable(titleKey));
	}

	public MutableComponent getColoredTitle() {
		return getTitle()
				.withStyle(style -> style.withColor(TextColor.fromRgb(rarity.getColorHex())));
	}

	public MutableComponent getDescription() {
		return resolveDynamicArgComponent()
				.map(arg -> Component.translatable(descriptionKey, arg))
				.orElseGet(() -> Component.translatable(descriptionKey));
	}

	public Optional<Component> resolveDynamicArgComponent() {
		if (dynamicTitleArg.isEmpty()) {
			return Optional.empty();
		}
		String rawArg = dynamicTitleArg.get();
		ResourceLocation targetId = ResourceLocation.tryParse(rawArg);
		if (targetId == null || objectives.isEmpty()) {
			return Optional.of(Component.literal(humanizeIdentifier(rawArg)));
		}

		ObjectiveType primaryType = objectives.get(0).type();
		return switch (primaryType) {
			case KILL_ENTITY, KILL_BOSS -> {
				Optional<EntityType<?>> entityOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(targetId);
				yield Optional.of(entityOpt
						.map(EntityType::getDescription)
						.orElseGet(() -> Component.translatableWithFallback(
								"entity." + targetId.getNamespace() + "." + targetId.getPath().replace('/', '.'),
								humanizeIdentifier(targetId.getPath())
						)));
			}
			case VISIT_BIOME -> Optional.of(Component.translatableWithFallback(
					"biome." + targetId.getNamespace() + "." + targetId.getPath().replace('/', '.'),
					humanizeIdentifier(targetId.getPath())
			));
			case VISIT_STRUCTURE -> Optional.of(Component.translatableWithFallback(
					"structure." + targetId.getNamespace() + "." + targetId.getPath().replace('/', '.'),
					humanizeIdentifier(targetId.getPath())
			));
			case COLLECT_ITEM, CRAFT_ITEM -> Optional.of(BuiltInRegistries.ITEM.getOptional(targetId)
					.map(item -> item.getDefaultInstance().getHoverName())
					.orElseGet(() -> Component.literal(humanizeIdentifier(targetId.getPath()))));
		};
	}

	public static String humanizeIdentifier(String raw) {
		if (raw == null || raw.isBlank()) {
			return "";
		}
		String path = raw;
		int colon = path.indexOf(':');
		if (colon >= 0 && colon + 1 < path.length()) {
			path = path.substring(colon + 1);
		}
		int slash = path.lastIndexOf('/');
		if (slash >= 0 && slash + 1 < path.length()) {
			path = path.substring(slash + 1);
		}
		String[] tokens = path.replace('-', '_').split("_");
		StringBuilder sb = new StringBuilder();
		for (String token : tokens) {
			if (token.isEmpty()) {
				continue;
			}
			if (!sb.isEmpty()) {
				sb.append(' ');
			}
			sb.append(Character.toUpperCase(token.charAt(0)));
			if (token.length() > 1) {
				sb.append(token.substring(1).toLowerCase(Locale.ROOT));
			}
		}
		return sb.isEmpty() ? raw : sb.toString();
	}

	public boolean matchesNpcArchetype(String npcArchetype) {
		if (npcArchetype == null || npcArchetype.isBlank()) {
			return true;
		}
		String normalizedNpc = npcArchetype.trim().toLowerCase(Locale.ROOT);
		if ("any".equals(normalizedNpc)) {
			return true;
		}

		Optional<NpcArchetype> resolvedRole = NpcArchetype.fromId(normalizedNpc);
		if (ModConfig.get().strictNpcSpecialization && resolvedRole.isPresent()) {
			return resolvedRole.get().matchesQuestStrictly(this);
		}

		if (resolvedRole.isPresent()) {
			return resolvedRole.get().matchesQuestStrictly(this) || "any".equals(this.archetype);
		}
		return true;
	}
}
