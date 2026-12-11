package com.wanderersquests.client.gui;

import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.SpecialDifficultyTier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

public final class QuestTextFormatter {
	private QuestTextFormatter() {
	}

	public static MutableComponent formatQuestTitle(QuestDefinition def) {
		if (def.dynamicTitleArg().isEmpty()) {
			return def.getTitle();
		}
		Component arg = resolveDynamicTargetName(def);
		return Component.translatable(def.titleKey(), arg);
	}

	public static MutableComponent formatQuestColoredTitle(QuestDefinition def) {
		return formatQuestTitle(def)
				.withStyle(style -> style.withColor(TextColor.fromRgb(def.rarity().getColorHex())));
	}

	public static MutableComponent formatQuestDescription(QuestDefinition def) {
		if (def.dynamicTitleArg().isEmpty()) {
			return def.getDescription();
		}
		Component arg = resolveDynamicTargetName(def);
		return Component.translatable(def.descriptionKey(), arg);
	}

	public static Optional<MutableComponent> formatModSourceBadge(QuestDefinition def) {
		if (def.isSpecial()) {
			return Optional.of(formatSpecialBadge(def));
		}
		if (def.sourceModId().isEmpty()) {
			return Optional.empty();
		}
		String modId = def.sourceModId().get();
		String modDisplayName = resolveModDisplayName(modId);
		return Optional.of(Component.translatable("gui.wanderers_quests.mod_source_badge", modDisplayName)
				.withStyle(ChatFormatting.DARK_AQUA));
	}

	public static MutableComponent formatSpecialBadge(QuestDefinition def) {
		if (def.sourceModId().isPresent() && !"minecraft".equalsIgnoreCase(def.sourceModId().get())) {
			String modDisplayName = resolveModDisplayName(def.sourceModId().get());
			return Component.translatable("gui.wanderers_quests.special.badge_mod", modDisplayName)
					.withStyle(style -> style.withColor(TextColor.fromRgb(0xFF2E63)).withBold(true));
		}
		return Component.translatable("gui.wanderers_quests.special.badge")
				.withStyle(style -> style.withColor(TextColor.fromRgb(0xFF2E63)).withBold(true));
	}

	public static MutableComponent formatCardTitleWithRarityAndMod(QuestDefinition def) {
		if (def.isSpecial()) {
			MutableComponent base = formatSpecialBadge(def)
					.append(Component.literal(" "))
					.append(formatQuestColoredTitle(def));
			Optional<SpecialDifficultyTier> tierOpt = def.getSpecialTierEnum();
			if (tierOpt.isPresent()) {
				base.append(Component.literal(" • ")).append(tierOpt.get().getDisplayName());
			}
			return base;
		}
		MutableComponent base = Component.translatable(
				"gui.wanderers_quests.card.title_with_rarity",
				formatQuestColoredTitle(def),
				def.rarity().getDisplayName()
		);
		Optional<MutableComponent> badge = formatModSourceBadge(def);
		if (badge.isPresent()) {
			base.append(Component.literal(" ")).append(badge.get());
		}
		return base;
	}

	public static String resolveModDisplayName(String modId) {
		if (modId == null || modId.isBlank()) {
			return "";
		}
		try {
			return FabricLoader.getInstance()
					.getModContainer(modId)
					.map(container -> container.getMetadata().getName())
					.filter(name -> name != null && !name.isBlank())
					.orElseGet(() -> humanizePath(modId));
		} catch (RuntimeException ignored) {
			return humanizePath(modId);
		}
	}

	private static Component resolveDynamicTargetName(QuestDefinition def) {
		String raw = def.dynamicTitleArg().orElse("");
		ResourceLocation loc = ResourceLocation.tryParse(raw);
		if (loc == null || def.objectives().isEmpty()) {
			return Component.literal(humanizePath(raw));
		}
		ObjectiveType type = def.objectives().get(0).type();
		return resolveTargetByTypeAndId(type, loc);
	}

	public static MutableComponent formatObjectiveProgress(QuestObjective objective, int currentProgress) {
		Component targetName = resolveTargetDisplayName(objective);
		int clamped = Math.max(0, Math.min(objective.count(), currentProgress));
		String key = switch (objective.type()) {
			case KILL_ENTITY -> "gui.wanderers_quests.objective.progress.kill_entity";
			case KILL_BOSS -> "gui.wanderers_quests.objective.progress.kill_boss";
			case COLLECT_ITEM -> "gui.wanderers_quests.objective.progress.collect_item";
			case CRAFT_ITEM -> "gui.wanderers_quests.objective.progress.craft_item";
			case VISIT_BIOME -> "gui.wanderers_quests.objective.progress.visit_biome";
			case VISIT_STRUCTURE -> "gui.wanderers_quests.objective.progress.visit_structure";
		};
		return Component.translatable(key, targetName, clamped, objective.count());
	}

	public static MutableComponent formatObjectiveOffer(QuestObjective objective) {
		Component targetName = resolveTargetDisplayName(objective);
		return switch (objective.type()) {
			case KILL_ENTITY -> Component.translatable("gui.wanderers_quests.objective.offer.kill_entity", objective.count(), targetName);
			case KILL_BOSS -> Component.translatable("gui.wanderers_quests.objective.offer.kill_boss", objective.count(), targetName);
			case COLLECT_ITEM -> Component.translatable("gui.wanderers_quests.objective.offer.collect_item", objective.count(), targetName);
			case CRAFT_ITEM -> Component.translatable("gui.wanderers_quests.objective.offer.craft_item", objective.count(), targetName);
			case VISIT_BIOME -> Component.translatable("gui.wanderers_quests.objective.offer.visit_biome", targetName);
			case VISIT_STRUCTURE -> Component.translatable("gui.wanderers_quests.objective.offer.visit_structure", targetName);
		};
	}

	public static Component resolveTargetDisplayName(QuestObjective objective) {
		if (objective.isTag()) {
			String tagKey = "tag.wanderers_quests." + objective.targetLocation().getNamespace()
					+ "." + objective.targetLocation().getPath().replace('/', '.');
			if (I18n.exists(tagKey)) {
				return Component.translatable(tagKey);
			}
			return Component.literal(objective.target());
		}

		return resolveTargetByTypeAndId(objective.type(), objective.targetLocation());
	}

	private static Component resolveTargetByTypeAndId(ObjectiveType type, ResourceLocation loc) {
		String normalizedPath = loc.getPath().replace('/', '.');
		if (type == ObjectiveType.KILL_ENTITY || type == ObjectiveType.KILL_BOSS) {
			Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(loc);
			if (entityType.isPresent()) {
				return entityType.get().getDescription();
			}
		} else if (type == ObjectiveType.COLLECT_ITEM || type == ObjectiveType.CRAFT_ITEM) {
			Optional<Item> item = BuiltInRegistries.ITEM.getOptional(loc);
			if (item.isPresent() && item.get() != Items.AIR) {
				return new ItemStack(item.get()).getHoverName();
			}
		} else if (type == ObjectiveType.VISIT_BIOME) {
			String customBiomeKey = "biome.wanderers_quests." + loc.getNamespace() + "." + normalizedPath;
			if (I18n.exists(customBiomeKey)) {
				return Component.translatable(customBiomeKey);
			}
			String biomeKey = "biome." + loc.getNamespace() + "." + normalizedPath;
			if (I18n.exists(biomeKey)) {
				return Component.translatable(biomeKey);
			}
		} else if (type == ObjectiveType.VISIT_STRUCTURE) {
			String customStructureKey = "structure.wanderers_quests." + loc.getNamespace() + "." + normalizedPath;
			if (I18n.exists(customStructureKey)) {
				return Component.translatable(customStructureKey);
			}
			String vanillaStructureKey = "structure." + loc.getNamespace() + "." + normalizedPath;
			if (I18n.exists(vanillaStructureKey)) {
				return Component.translatable(vanillaStructureKey);
			}
		}

		return Component.literal(humanizePath(loc.getPath()));
	}

	private static String humanizePath(String path) {
		String clean = path.replace('/', ' ').replace('_', ' ').replace('-', ' ').trim();
		if (clean.isEmpty()) {
			return path;
		}
		StringBuilder sb = new StringBuilder(clean.length());
		boolean capitalizeNext = true;
		for (int i = 0; i < clean.length(); i++) {
			char c = clean.charAt(i);
			if (Character.isWhitespace(c)) {
				capitalizeNext = true;
				sb.append(c);
			} else if (capitalizeNext) {
				sb.append(Character.toUpperCase(c));
				capitalizeNext = false;
			} else {
				sb.append(c);
			}
		}
		return sb.toString();
	}
}
