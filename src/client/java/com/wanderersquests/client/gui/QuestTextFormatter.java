package com.wanderersquests.client.gui;

import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestObjective;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

public final class QuestTextFormatter {
	private QuestTextFormatter() {
	}

	public static MutableComponent formatObjectiveProgress(QuestObjective objective, int currentProgress) {
		Component targetName = resolveTargetDisplayName(objective);
		int clamped = Math.max(0, Math.min(objective.count(), currentProgress));
		String key = switch (objective.type()) {
			case KILL_ENTITY -> "gui.wanderers_quests.objective.progress.kill_entity";
			case KILL_BOSS -> "gui.wanderers_quests.objective.progress.kill_boss";
			case COLLECT_ITEM -> "gui.wanderers_quests.objective.progress.collect_item";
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

		ResourceLocation loc = objective.targetLocation();
		ObjectiveType type = objective.type();

		if (type == ObjectiveType.KILL_ENTITY || type == ObjectiveType.KILL_BOSS) {
			Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(loc);
			if (entityType.isPresent()) {
				return entityType.get().getDescription();
			}
		} else if (type == ObjectiveType.COLLECT_ITEM) {
			Optional<Item> item = BuiltInRegistries.ITEM.getOptional(loc);
			if (item.isPresent() && item.get() != Items.AIR) {
				return new ItemStack(item.get()).getHoverName();
			}
		} else if (type == ObjectiveType.VISIT_BIOME) {
			String customBiomeKey = "biome.wanderers_quests." + loc.getNamespace() + "." + loc.getPath();
			if (I18n.exists(customBiomeKey)) {
				return Component.translatable(customBiomeKey);
			}
			String biomeKey = "biome." + loc.getNamespace() + "." + loc.getPath();
			if (I18n.exists(biomeKey)) {
				return Component.translatable(biomeKey);
			}
		} else if (type == ObjectiveType.VISIT_STRUCTURE) {
			String customStructureKey = "structure.wanderers_quests." + loc.getNamespace() + "." + loc.getPath();
			if (I18n.exists(customStructureKey)) {
				return Component.translatable(customStructureKey);
			}
			String vanillaStructureKey = "structure." + loc.getNamespace() + "." + loc.getPath();
			if (I18n.exists(vanillaStructureKey)) {
				return Component.translatable(vanillaStructureKey);
			}
		}

		return Component.literal(humanizePath(loc.getPath()));
	}

	private static String humanizePath(String path) {
		String clean = path.replace('/', ' ').replace('_', ' ').trim();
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
