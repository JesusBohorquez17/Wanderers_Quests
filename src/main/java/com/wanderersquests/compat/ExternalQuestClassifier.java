package com.wanderersquests.compat;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.QuestReward;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class ExternalQuestClassifier {
	private static final List<String> TECHNICAL_ENTITY_TOKENS = List.of(
			"_part",
			"_hitbox",
			"_dummy",
			"_projectile",
			"_effect",
			"multipart",
			"segment"
	);

	private static final List<String> TECHNICAL_BIOME_TOKENS = List.of(
			"void",
			"test",
			"debug",
			"placeholder",
			"empty"
	);

	private static final ResourceLocation EMERALD = ResourceLocation.withDefaultNamespace("emerald");
	private static final ResourceLocation ARROW = ResourceLocation.withDefaultNamespace("arrow");
	private static final ResourceLocation COOKED_BEEF = ResourceLocation.withDefaultNamespace("cooked_beef");
	private static final ResourceLocation IRON_INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");
	private static final ResourceLocation GOLDEN_CARROT = ResourceLocation.withDefaultNamespace("golden_carrot");
	private static final ResourceLocation GOLDEN_APPLE = ResourceLocation.withDefaultNamespace("golden_apple");
	private static final ResourceLocation EXPERIENCE_BOTTLE = ResourceLocation.withDefaultNamespace("experience_bottle");
	private static final ResourceLocation DIAMOND = ResourceLocation.withDefaultNamespace("diamond");
	private static final ResourceLocation NETHERITE_INGOT = ResourceLocation.withDefaultNamespace("netherite_ingot");
	private static final ResourceLocation ENCHANTED_GOLDEN_APPLE = ResourceLocation.withDefaultNamespace("enchanted_golden_apple");
	private static final ResourceLocation TORCH = ResourceLocation.withDefaultNamespace("torch");

	private ExternalQuestClassifier() {
	}

	@SuppressWarnings("unchecked")
	public static Optional<QuestDefinition> classifyMob(
			ResourceLocation entityId,
			EntityType<?> entityType,
			Set<EntityType<?>> naturallySpawnedEntities,
			ModConfig config
	) {
		if (!DefaultAttributes.hasSupplier(entityType)) {
			return Optional.empty();
		}

		boolean explicitlyCompatBoss = entityType.is(CompatTags.COMPAT_BOSSES);
		boolean taggedBoss = CompatTags.isBossEntity(entityType);

		if (entityType.getCategory() != MobCategory.MONSTER && !taggedBoss) {
			return Optional.empty();
		}

		if (CompatTags.isBlacklistedEntity(entityType)) {
			return Optional.empty();
		}

		if (!explicitlyCompatBoss && containsAnyToken(entityId.getPath(), TECHNICAL_ENTITY_TOKENS)) {
			return Optional.empty();
		}

		if (config.requireNaturalSpawnOrEgg && !taggedBoss) {
			if (!entityType.canSummon()) {
				return Optional.empty();
			}
			boolean hasSpawnEgg = SpawnEggItem.byId(entityType) != null;
			boolean hasNaturalSpawn = naturallySpawnedEntities.contains(entityType);
			if (!hasSpawnEgg && !hasNaturalSpawn) {
				return Optional.empty();
			}
		}

		double maxHealth = 20.0D;
		double attackDamage = 0.0D;
		try {
			AttributeSupplier supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) entityType);
			if (supplier != null) {
				if (supplier.hasAttribute(Attributes.MAX_HEALTH)) {
					maxHealth = supplier.getBaseValue(Attributes.MAX_HEALTH);
				}
				if (supplier.hasAttribute(Attributes.ATTACK_DAMAGE)) {
					attackDamage = supplier.getBaseValue(Attributes.ATTACK_DAMAGE);
				}
			}
		} catch (RuntimeException ignored) {
			return Optional.empty();
		}

		boolean isBoss = taggedBoss || maxHealth >= 200.0D;
		ResourceLocation questId = buildCompatId("mob", entityId);

		if (isBoss) {
			QuestObjective objective = new QuestObjective(ObjectiveType.KILL_BOSS, entityId.toString(), 1);
			QuestReward reward = new QuestReward(
					1200,
					400,
					List.of(
							rewardItem(EMERALD, 60),
							rewardItem(NETHERITE_INGOT, 1),
							rewardItem(ENCHANTED_GOLDEN_APPLE, 1)
					),
					Optional.empty()
			);
			return Optional.of(new QuestDefinition(
					questId,
					QuestRarity.LEGENDARY,
					5,
					"hunter",
					"quest.wanderers_quests.compat.boss.title",
					"quest.wanderers_quests.compat.boss.description",
					List.of(objective),
					reward,
					Optional.of(entityId.getNamespace()),
					Optional.of(entityId.toString())
			));
		}

		QuestRarity rarity;
		if (maxHealth <= 25.0D) {
			rarity = QuestRarity.COMMON;
		} else if (maxHealth <= 50.0D) {
			rarity = QuestRarity.UNCOMMON;
		} else if (maxHealth <= 100.0D) {
			rarity = QuestRarity.RARE;
		} else {
			rarity = QuestRarity.EPIC;
		}

		// High base attack damage promotes rarity by one tier (capped at EPIC; only tags or HP >= 200 reach LEGENDARY)
		if (attackDamage >= 12.0D && rarity != QuestRarity.EPIC) {
			rarity = promoteOneTierUpToEpic(rarity);
		}

		int count;
		QuestReward reward;
		switch (rarity) {
			case COMMON -> {
				count = deterministicRange(entityId, 8, 12, 0);
				int emeralds = deterministicRange(entityId, 2, 3, 17);
				reward = new QuestReward(50, 10, List.of(
						rewardItem(EMERALD, emeralds),
						rewardItem(ARROW, 6),
						rewardItem(COOKED_BEEF, 3)
				), Optional.empty());
			}
			case UNCOMMON -> {
				count = deterministicRange(entityId, 6, 10, 0);
				int emeralds = deterministicRange(entityId, 5, 6, 17);
				reward = new QuestReward(120, 25, List.of(
						rewardItem(EMERALD, emeralds),
						rewardItem(IRON_INGOT, 4),
						rewardItem(GOLDEN_CARROT, 4)
				), Optional.empty());
			}
			case RARE -> {
				count = deterministicRange(entityId, 4, 6, 0);
				int emeralds = deterministicRange(entityId, 11, 13, 17);
				reward = new QuestReward(250, 60, List.of(
						rewardItem(EMERALD, emeralds),
						rewardItem(GOLDEN_APPLE, 1),
						rewardItem(EXPERIENCE_BOTTLE, 4)
				), Optional.empty());
			}
			default -> {
				count = deterministicRange(entityId, 2, 3, 0);
				int emeralds = deterministicRange(entityId, 24, 28, 17);
				reward = new QuestReward(500, 150, List.of(
						rewardItem(EMERALD, emeralds),
						rewardItem(DIAMOND, 2),
						rewardItem(EXPERIENCE_BOTTLE, 8)
				), Optional.empty());
			}
		}

		QuestObjective objective = new QuestObjective(ObjectiveType.KILL_ENTITY, entityId.toString(), count);
		return Optional.of(new QuestDefinition(
				questId,
				rarity,
				rarity.getMinRank(),
				"hunter",
				"quest.wanderers_quests.compat.mob.title",
				"quest.wanderers_quests.compat.mob.description",
				List.of(objective),
				reward,
				Optional.of(entityId.getNamespace()),
				Optional.of(entityId.toString())
		));
	}

	public static Optional<QuestDefinition> classifyBiome(ResourceLocation biomeId, Holder<Biome> biomeHolder) {
		if (containsAnyToken(biomeId.getPath(), TECHNICAL_BIOME_TOKENS)) {
			return Optional.empty();
		}

		boolean isEnd = biomeHolder.is(CompatTags.IS_END_MINECRAFT) || biomeHolder.is(CompatTags.IS_END_C);
		boolean isNether = biomeHolder.is(CompatTags.IS_NETHER_MINECRAFT) || biomeHolder.is(CompatTags.IS_NETHER_C);
		boolean isOverworld = biomeHolder.is(CompatTags.IS_OVERWORLD_MINECRAFT) || biomeHolder.is(CompatTags.IS_OVERWORLD_C);
		boolean isSpecialOverworld = biomeHolder.is(CompatTags.IS_CAVE_C)
				|| biomeHolder.is(CompatTags.IS_MUSHROOM_C)
				|| biomeHolder.is(CompatTags.IS_MAGICAL_C)
				|| biomeHolder.is(CompatTags.IS_UNDERGROUND_C);

		QuestRarity rarity;
		QuestReward reward;
		if (isEnd || (!isOverworld && !isNether)) {
			rarity = QuestRarity.EPIC;
			reward = new QuestReward(500, 150, List.of(
					rewardItem(EMERALD, 24),
					rewardItem(DIAMOND, 2),
					rewardItem(GOLDEN_APPLE, 1)
			), Optional.empty());
		} else if (isNether || isSpecialOverworld) {
			rarity = QuestRarity.RARE;
			reward = new QuestReward(250, 60, List.of(
					rewardItem(EMERALD, 12),
					rewardItem(GOLDEN_APPLE, 1),
					rewardItem(EXPERIENCE_BOTTLE, 4)
			), Optional.empty());
		} else {
			rarity = QuestRarity.UNCOMMON;
			reward = new QuestReward(120, 25, List.of(
					rewardItem(EMERALD, 6),
					rewardItem(TORCH, 16),
					rewardItem(GOLDEN_CARROT, 4)
			), Optional.empty());
		}

		ResourceLocation questId = buildCompatId("biome", biomeId);
		QuestObjective objective = new QuestObjective(ObjectiveType.VISIT_BIOME, biomeId.toString(), 1);
		return Optional.of(new QuestDefinition(
				questId,
				rarity,
				rarity.getMinRank(),
				"cartographer",
				"quest.wanderers_quests.compat.biome.title",
				"quest.wanderers_quests.compat.biome.description",
				List.of(objective),
				reward,
				Optional.of(biomeId.getNamespace()),
				Optional.of(biomeId.toString())
		));
	}

	public static Optional<QuestDefinition> classifyStructure(
			ResourceLocation structureId,
			Holder<Structure> structureHolder,
			int spacing
	) {
		HolderSet<Biome> biomes = structureHolder.value().biomes();
		boolean hasOverworld = false;
		boolean hasNether = false;
		boolean hasEnd = false;
		int biomeCount = 0;

		for (Holder<Biome> biome : biomes) {
			biomeCount++;
			if (biome.is(CompatTags.IS_END_MINECRAFT) || biome.is(CompatTags.IS_END_C)) {
				hasEnd = true;
			} else if (biome.is(CompatTags.IS_NETHER_MINECRAFT) || biome.is(CompatTags.IS_NETHER_C)) {
				hasNether = true;
			} else if (biome.is(CompatTags.IS_OVERWORLD_MINECRAFT) || biome.is(CompatTags.IS_OVERWORLD_C)) {
				hasOverworld = true;
			}
		}

		boolean isExternalDimension = biomeCount > 0 && !hasOverworld && !hasNether && !hasEnd;
		QuestRarity rarity;
		QuestReward reward;

		if (hasEnd || isExternalDimension || spacing > 40) {
			rarity = QuestRarity.EPIC;
			reward = new QuestReward(500, 150, List.of(
					rewardItem(EMERALD, 26),
					rewardItem(DIAMOND, 2),
					rewardItem(EXPERIENCE_BOTTLE, 6)
			), Optional.empty());
		} else if (hasNether || spacing >= 25) {
			rarity = QuestRarity.RARE;
			reward = new QuestReward(250, 60, List.of(
					rewardItem(EMERALD, 14),
					rewardItem(GOLDEN_APPLE, 1),
					rewardItem(DIAMOND, 1)
			), Optional.empty());
		} else {
			rarity = QuestRarity.UNCOMMON;
			reward = new QuestReward(120, 25, List.of(
					rewardItem(EMERALD, 7),
					rewardItem(IRON_INGOT, 4)
			), Optional.empty());
		}

		ResourceLocation questId = buildCompatId("structure", structureId);
		QuestObjective objective = new QuestObjective(ObjectiveType.VISIT_STRUCTURE, structureId.toString(), 1);
		return Optional.of(new QuestDefinition(
				questId,
				rarity,
				rarity.getMinRank(),
				"cartographer",
				"quest.wanderers_quests.compat.structure.title",
				"quest.wanderers_quests.compat.structure.description",
				List.of(objective),
				reward,
				Optional.of(structureId.getNamespace()),
				Optional.of(structureId.toString())
		));
	}

	public static ResourceLocation buildCompatId(String category, ResourceLocation targetId) {
		String modPart = sanitizeSegment(targetId.getNamespace());
		String pathPart = sanitizeSegment(targetId.getPath());
		return WanderersQuestsMod.id("compat_" + category + "_" + modPart + "_" + pathPart);
	}

	private static String sanitizeSegment(String raw) {
		String lower = raw.toLowerCase(Locale.ROOT).replace('/', '_');
		StringBuilder sb = new StringBuilder(lower.length());
		for (int i = 0; i < lower.length(); i++) {
			char c = lower.charAt(i);
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.') {
				sb.append(c);
			} else {
				sb.append('_');
			}
		}
		return sb.toString();
	}

	private static boolean containsAnyToken(String path, List<String> tokens) {
		String lower = path.toLowerCase(Locale.ROOT);
		for (String token : tokens) {
			if (lower.contains(token)) {
				return true;
			}
		}
		return false;
	}

	private static QuestRarity promoteOneTierUpToEpic(QuestRarity rarity) {
		return switch (rarity) {
			case COMMON -> QuestRarity.UNCOMMON;
			case UNCOMMON -> QuestRarity.RARE;
			case RARE, EPIC -> QuestRarity.EPIC;
			case LEGENDARY -> QuestRarity.LEGENDARY;
		};
	}

	private static int deterministicRange(ResourceLocation id, int min, int max, int salt) {
		if (max <= min) {
			return min;
		}
		int hash = id.toString().hashCode() ^ (salt * 0x9E3779B9);
		return Math.floorMod(hash, max - min + 1) + min;
	}

	private static QuestReward.RewardItem rewardItem(ResourceLocation itemId, int count) {
		return new QuestReward.RewardItem(itemId, count, Optional.empty());
	}
}
