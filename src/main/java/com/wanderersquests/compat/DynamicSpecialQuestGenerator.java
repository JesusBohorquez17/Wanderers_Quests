package com.wanderersquests.compat;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.QuestReward;
import com.wanderersquests.quest.SpecialDifficultyTier;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.GameMasterBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
//? if <1.21.2 {
import net.minecraft.world.item.crafting.RecipeHolder;
//?}
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

public final class DynamicSpecialQuestGenerator {
	private static final List<String> TECHNICAL_ENTITY_TOKENS = List.of(
			"_part", "_hitbox", "_dummy", "_projectile", "_effect", "multipart", "segment"
	);
	private static final List<String> TECHNICAL_ITEM_TOKENS = List.of(
			"debug", "creative", "admin", "test", "dev", "placeholder", "icon", "dummy", "command_block", "barrier", "structure_block", "jigsaw", "light"
	);
	private static final Set<ResourceLocation> UNSPAWNABLE_VANILLA_ENTITIES = Set.of(
			ResourceLocation.withDefaultNamespace("giant"),
			ResourceLocation.withDefaultNamespace("illusioner"),
			ResourceLocation.withDefaultNamespace("zombie_horse")
	);

	private static final Set<ResourceLocation> VANILLA_ENDGAME_CRAFTABLES = Set.of(
			ResourceLocation.withDefaultNamespace("beacon"),
			ResourceLocation.withDefaultNamespace("mace"),
			ResourceLocation.withDefaultNamespace("netherite_block"),
			ResourceLocation.withDefaultNamespace("conduit"),
			ResourceLocation.withDefaultNamespace("end_crystal"),
			ResourceLocation.withDefaultNamespace("enchanting_table"),
			ResourceLocation.withDefaultNamespace("lodestone"),
			ResourceLocation.withDefaultNamespace("respawn_anchor"),
			ResourceLocation.withDefaultNamespace("shulker_box")
	);

	private static final ResourceLocation EMERALD = ResourceLocation.withDefaultNamespace("emerald");
	private static final ResourceLocation DIAMOND = ResourceLocation.withDefaultNamespace("diamond");
	private static final ResourceLocation NETHERITE_INGOT = ResourceLocation.withDefaultNamespace("netherite_ingot");
	private static final ResourceLocation EXPERIENCE_BOTTLE = ResourceLocation.withDefaultNamespace("experience_bottle");

	private static volatile SpecialCandidatePool cachedPool = SpecialCandidatePool.empty();
	private static volatile SpecialRewardItemProvider rewardItemProvider = DynamicSpecialQuestGenerator::defaultFallbackItems;

	private DynamicSpecialQuestGenerator() {
	}

	/**
	 * Extension point for Milestone 4 (DynamicRewardScanner / DynamicRewardRoller Layers 1 & 2).
	 */
	@FunctionalInterface
	public interface SpecialRewardItemProvider {
		List<QuestReward.RewardItem> rollItems(SpecialDifficultyTier tier, RandomSource random, ResourceLocation targetId);
	}

	public static void setRewardItemProvider(SpecialRewardItemProvider provider) {
		rewardItemProvider = Objects.requireNonNull(provider, "rewardItemProvider");
	}

	public record SpecialCandidate(
			ObjectiveType type,
			ResourceLocation targetId,
			boolean external,
			double difficultyMetric,
			boolean dimensionalOrEndgame
	) {
	}

	public record SpecialScanReport(
			int vanillaBosses,
			int externalBosses,
			int vanillaElites,
			int externalElites,
			int vanillaStructures,
			int externalStructures,
			int vanillaCrafts,
			int externalCrafts
	) {
		public int totalBosses() {
			return vanillaBosses + externalBosses;
		}

		public int totalElites() {
			return vanillaElites + externalElites;
		}

		public int totalStructures() {
			return vanillaStructures + externalStructures;
		}

		public int totalCrafts() {
			return vanillaCrafts + externalCrafts;
		}

		public int totalAll() {
			return totalBosses() + totalElites() + totalStructures() + totalCrafts();
		}
	}

	public record SpecialCandidatePool(
			List<SpecialCandidate> bosses,
			List<SpecialCandidate> elites,
			List<SpecialCandidate> structures,
			List<SpecialCandidate> crafts,
			SpecialScanReport report
	) {
		public static SpecialCandidatePool empty() {
			return new SpecialCandidatePool(
					List.of(),
					List.of(),
					List.of(),
					List.of(),
					new SpecialScanReport(0, 0, 0, 0, 0, 0, 0, 0)
			);
		}

		public boolean isEmpty() {
			return bosses.isEmpty() && elites.isEmpty() && structures.isEmpty() && crafts.isEmpty();
		}
	}

	public static SpecialCandidatePool getCachedPool() {
		return cachedPool;
	}

	public static SpecialScanReport getLastScanReport() {
		return cachedPool.report();
	}

	public static void clearCache() {
		cachedPool = SpecialCandidatePool.empty();
	}

	public static SpecialCandidatePool scanAndCachePool(MinecraftServer server, ModConfig config) {
		if (server == null || config == null) {
			cachedPool = SpecialCandidatePool.empty();
			return cachedPool;
		}

		Set<String> blacklistedMods = toLowerSet(config.compatBlacklistMods);
		blacklistedMods.add(WanderersQuestsMod.MOD_ID);
		Set<String> blacklistedEntities = toLowerSet(config.compatBlacklistEntities);
		Set<String> blacklistedStructures = toLowerSet(config.compatBlacklistStructures);

		List<SpecialCandidate> bosses = new ArrayList<>();
		List<SpecialCandidate> elites = new ArrayList<>();
		scanEntities(config, blacklistedMods, blacklistedEntities, bosses, elites);

		List<SpecialCandidate> structures = scanStructures(server.registryAccess(), config, blacklistedMods, blacklistedStructures);
		List<SpecialCandidate> crafts = scanExtremeCrafts(server, blacklistedMods);

		SpecialScanReport report = new SpecialScanReport(
				countVanilla(bosses), countExternal(bosses),
				countVanilla(elites), countExternal(elites),
				countVanilla(structures), countExternal(structures),
				countVanilla(crafts), countExternal(crafts)
		);

		cachedPool = new SpecialCandidatePool(
				List.copyOf(bosses),
				List.copyOf(elites),
				List.copyOf(structures),
				List.copyOf(crafts),
				report
		);

		WanderersQuestsMod.LOGGER.info(
				"Dynamic SPECIAL pool scanned: {} bosses ({}v/{}m), {} elites ({}v/{}m), {} structures ({}v/{}m), {} crafts ({}v/{}m).",
				report.totalBosses(), report.vanillaBosses(), report.externalBosses(),
				report.totalElites(), report.vanillaElites(), report.externalElites(),
				report.totalStructures(), report.vanillaStructures(), report.externalStructures(),
				report.totalCrafts(), report.vanillaCrafts(), report.externalCrafts()
		);
		return cachedPool;
	}

	/**
	 * Synthesizes a deterministic batch of SPECIAL contracts for a specific NPC UUID using
	 * Hash(npcUuid + slotIndex) and IDs wanderers_quests:special_dyn_<npcShortId>_<slot>.
	 * Ready for Milestone 3 (VillageChiefEntity) and used by /quests compat special preview.
	 */
	public static List<QuestDefinition> generateBatchForNpc(
			UUID npcUuid,
			int requestedCount,
			RegistryAccess liveRegistryAccess,
			ModConfig config
	) {
		SpecialCandidatePool pool = cachedPool;
		if (npcUuid == null || requestedCount <= 0 || pool.isEmpty()) {
			return List.of();
		}

		int minRank = config != null ? Math.max(1, Math.min(5, config.villageChiefMinRank)) : 1;
		String npcShortId = npcUuid.toString().replace("-", "").substring(0, 8).toLowerCase(Locale.ROOT);

		List<List<SpecialCandidate>> availableFamilies = new ArrayList<>(4);
		if (!pool.bosses().isEmpty()) {
			availableFamilies.add(pool.bosses());
		}
		if (!pool.elites().isEmpty()) {
			availableFamilies.add(pool.elites());
		}
		if (!pool.structures().isEmpty()) {
			availableFamilies.add(pool.structures());
		}
		if (!pool.crafts().isEmpty()) {
			availableFamilies.add(pool.crafts());
		}

		List<QuestDefinition> generated = new ArrayList<>(requestedCount);
		Set<String> usedTargetKeys = new HashSet<>();

		for (int slot = 0; slot < requestedCount; slot++) {
			long slotSeed = computeSpecialSlotSeed(npcUuid, slot);
			RandomSource random = RandomSource.create(slotSeed);

			// Prefer distinct families across slots when possible
			int familyOffset = Math.floorMod((int) (slotSeed >>> 16) + slot, availableFamilies.size());
			SpecialCandidate chosen = pickUniqueCandidate(availableFamilies, familyOffset, random, usedTargetKeys);
			if (chosen == null) {
				break;
			}
			usedTargetKeys.add(chosen.type().name() + "|" + chosen.targetId());

			QuestDefinition def = synthesizeContract(npcShortId, slot, chosen, minRank, random, liveRegistryAccess);
			generated.add(def);
		}

		return List.copyOf(generated);
	}

	private static SpecialCandidate pickUniqueCandidate(
			List<List<SpecialCandidate>> families,
			int startFamilyIndex,
			RandomSource random,
			Set<String> usedTargetKeys
	) {
		for (int f = 0; f < families.size(); f++) {
			List<SpecialCandidate> family = families.get((startFamilyIndex + f) % families.size());
			List<SpecialCandidate> unused = new ArrayList<>();
			for (SpecialCandidate c : family) {
				if (!usedTargetKeys.contains(c.type().name() + "|" + c.targetId())) {
					unused.add(c);
				}
			}
			if (!unused.isEmpty()) {
				return unused.get(random.nextInt(unused.size()));
			}
		}
		return null;
	}

	private static QuestDefinition synthesizeContract(
			String npcShortId,
			int slotIndex,
			SpecialCandidate candidate,
			int minRank,
			RandomSource random,
			RegistryAccess liveRegistryAccess
	) {
		ResourceLocation questId = WanderersQuestsMod.id("special_dyn_" + npcShortId + "_" + slotIndex);
		SpecialDifficultyTier tier = evaluateDifficultyTier(candidate, random);

		int requiredCount;
		String titleKey;
		String descKey;
		switch (candidate.type()) {
			case KILL_BOSS -> {
				if (candidate.difficultyMetric() > 300.0D || candidate.dimensionalOrEndgame()) {
					boolean isEnderDragon = candidate.targetId().equals(ResourceLocation.withDefaultNamespace("ender_dragon"));
					requiredCount = (!isEnderDragon && tier == SpecialDifficultyTier.TIER_III) ? 2 : 1;
				} else {
					requiredCount = (tier == SpecialDifficultyTier.TIER_I) ? 1 : (1 + random.nextInt(2));
				}
				titleKey = "quest.wanderers_quests.special.kill_boss.title";
				descKey = "quest.wanderers_quests.special.kill_boss.desc";
			}
			case KILL_ENTITY -> {
				double hp = Math.max(20.0D, candidate.difficultyMetric());
				int baseVolumetric = (int) Math.round(900.0D / hp);
				int tierBonus = (tier.getLevel() - 1) * 4;
				int variance = random.nextInt(5) - 2;
				requiredCount = Math.max(12, Math.min(40, baseVolumetric + tierBonus + variance));
				titleKey = "quest.wanderers_quests.special.kill_entity.title";
				descKey = "quest.wanderers_quests.special.kill_entity.desc";
			}
			case VISIT_STRUCTURE -> {
				requiredCount = 1;
				titleKey = "quest.wanderers_quests.special.visit_structure.title";
				descKey = "quest.wanderers_quests.special.visit_structure.desc";
			}
			case CRAFT_ITEM -> {
				requiredCount = (tier == SpecialDifficultyTier.TIER_III && random.nextBoolean()) ? 2 : 1;
				titleKey = "quest.wanderers_quests.special.craft_item.title";
				descKey = "quest.wanderers_quests.special.craft_item.desc";
			}
			default -> {
				requiredCount = 1;
				titleKey = "quest.wanderers_quests.special.craft_item.title";
				descKey = "quest.wanderers_quests.special.craft_item.desc";
			}
		}

		// Layer 3: Dynamic numerical XP & Reputation scaled strictly by Tier
		int xp = tier.rollXp(random);
		int reputation = tier.rollReputation(random);

		// Layers 1 & 2: God-Roll Weapons, Complete 4-Piece Enchanted Armor Sets & Generous Secondary Loot
		DynamicRewardRoller.RolledSpecialReward rolled = DynamicRewardRoller.rollSpecialReward(
				tier,
				candidate.type(),
				random,
				liveRegistryAccess,
				ModConfig.get()
		);

		QuestObjective objective = new QuestObjective(candidate.type(), candidate.targetId().toString(), requiredCount);
		QuestReward reward = new QuestReward(
				xp,
				reputation,
				List.of(),
				Optional.empty(),
				rolled.stacks(),
				rolled.fullArmorSet()
		);
		Optional<String> sourceMod = candidate.external()
				? Optional.of(candidate.targetId().getNamespace())
				: Optional.empty();

		return new QuestDefinition(
				questId,
				QuestRarity.SPECIAL,
				minRank,
				"village_chief",
				titleKey,
				descKey,
				List.of(objective),
				reward,
				sourceMod,
				Optional.of(candidate.targetId().toString()),
				tier.getLevel()
		);
	}

	private static SpecialDifficultyTier evaluateDifficultyTier(SpecialCandidate candidate, RandomSource random) {
		double score;
		switch (candidate.type()) {
			case KILL_BOSS -> {
				score = candidate.difficultyMetric() >= 350.0D || candidate.dimensionalOrEndgame()
						? 3.0D
						: (candidate.difficultyMetric() >= 250.0D ? 2.2D : 1.5D);
			}
			case KILL_ENTITY -> {
				score = candidate.difficultyMetric() >= 80.0D
						? 2.6D
						: (candidate.difficultyMetric() >= 55.0D ? 1.8D : 1.2D);
			}
			case VISIT_STRUCTURE -> {
				score = candidate.dimensionalOrEndgame() || candidate.difficultyMetric() >= 56.0D
						? 2.8D
						: (candidate.difficultyMetric() >= 42.0D ? 2.0D : 1.3D);
			}
			case CRAFT_ITEM -> {
				score = candidate.difficultyMetric() >= 3.0D
						? 2.8D
						: (candidate.difficultyMetric() >= 2.0D ? 1.9D : 1.3D);
			}
			default -> score = 1.5D;
		}

		// Small deterministic dispersion so consecutive previews showcase Tier I–III variability
		double jitter = (random.nextDouble() - 0.5D) * 0.7D;
		double finalScore = score + jitter;
		if (finalScore >= 2.45D) {
			return SpecialDifficultyTier.TIER_III;
		}
		if (finalScore >= 1.65D) {
			return SpecialDifficultyTier.TIER_II;
		}
		return SpecialDifficultyTier.TIER_I;
	}

	@SuppressWarnings("unchecked")
	private static void scanEntities(
			ModConfig config,
			Set<String> blacklistedMods,
			Set<String> blacklistedEntities,
			List<SpecialCandidate> bosses,
			List<SpecialCandidate> elites
	) {
		List<ResourceLocation> ids = new ArrayList<>(BuiltInRegistries.ENTITY_TYPE.keySet());
		ids.sort(Comparator.comparing(ResourceLocation::toString));

		for (ResourceLocation entityId : ids) {
			if (UNSPAWNABLE_VANILLA_ENTITIES.contains(entityId)) {
				continue;
			}
			String namespace = entityId.getNamespace().toLowerCase(Locale.ROOT);
			if (blacklistedMods.contains(namespace)) {
				continue;
			}
			if (blacklistedEntities.contains(entityId.toString().toLowerCase(Locale.ROOT))) {
				continue;
			}

			Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
			if (opt.isEmpty()) {
				continue;
			}
			EntityType<?> entityType = opt.get();
			if (!DefaultAttributes.hasSupplier(entityType)) {
				continue;
			}
			if (CompatTags.isBlacklistedEntity(entityType)) {
				continue;
			}

			boolean explicitlyBoss = entityType.is(CompatTags.COMPAT_BOSSES);
			boolean taggedBoss = CompatTags.isBossEntity(entityType);
			if (!explicitlyBoss && containsAnyToken(entityId.getPath(), TECHNICAL_ENTITY_TOKENS)) {
				continue;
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
				continue;
			}

			boolean external = !"minecraft".equals(namespace);
			boolean isBoss = taggedBoss || maxHealth >= config.specialBossMinHealth;
			if (isBoss) {
				boolean dimensional = entityId.equals(ResourceLocation.withDefaultNamespace("ender_dragon"))
						|| entityId.equals(ResourceLocation.withDefaultNamespace("warden"))
						|| maxHealth >= 300.0D;
				bosses.add(new SpecialCandidate(ObjectiveType.KILL_BOSS, entityId, external, maxHealth, dimensional));
			} else if (entityType.getCategory() == MobCategory.MONSTER
					&& entityType.canSummon()
					&& (maxHealth >= config.specialEliteMinHealth || attackDamage >= 9.0D)) {
				elites.add(new SpecialCandidate(ObjectiveType.KILL_ENTITY, entityId, external, maxHealth, false));
			}
		}
	}

	private static List<SpecialCandidate> scanStructures(
			RegistryAccess registryAccess,
			ModConfig config,
			Set<String> blacklistedMods,
			Set<String> blacklistedStructures
	) {
		Registry<Structure> structureRegistry = getRegistry(registryAccess, Registries.STRUCTURE);
		Registry<StructureSet> structureSetRegistry = getRegistry(registryAccess, Registries.STRUCTURE_SET);
		if (structureRegistry == null || structureSetRegistry == null) {
			return List.of();
		}

		Map<ResourceLocation, Integer> spacings = new HashMap<>();
		listRegistryElements(structureSetRegistry).forEach(setRef -> {
			StructureSet set = setRef.value();
			StructurePlacement placement = set.placement();
			int spacing = placement instanceof RandomSpreadStructurePlacement spread ? spread.spacing() : 40;
			for (StructureSet.StructureSelectionEntry entry : set.structures()) {
				entry.structure().unwrapKey().ifPresent(key -> spacings.merge(key.location(), spacing, Math::min));
			}
		});

		List<SpecialCandidate> results = new ArrayList<>();
		List<Holder.Reference<Structure>> holders = listRegistryElements(structureRegistry)
				.sorted(Comparator.comparing(ref -> ref.key().location().toString()))
				.toList();

		for (Holder.Reference<Structure> ref : holders) {
			ResourceLocation id = ref.key().location();
			String namespace = id.getNamespace().toLowerCase(Locale.ROOT);
			if (blacklistedMods.contains(namespace)) {
				continue;
			}
			if (blacklistedStructures.contains(id.toString().toLowerCase(Locale.ROOT))) {
				continue;
			}
			Integer spacing = spacings.get(id);
			if (spacing == null) {
				continue;
			}

			boolean hasOverworld = false;
			boolean hasNether = false;
			boolean hasEnd = false;
			int biomeCount = 0;
			for (Holder<Biome> biome : ref.value().biomes()) {
				biomeCount++;
				if (biome.is(CompatTags.IS_END_MINECRAFT) || biome.is(CompatTags.IS_END_C)) {
					hasEnd = true;
				} else if (biome.is(CompatTags.IS_NETHER_MINECRAFT) || biome.is(CompatTags.IS_NETHER_C)) {
					hasNether = true;
				} else if (biome.is(CompatTags.IS_OVERWORLD_MINECRAFT) || biome.is(CompatTags.IS_OVERWORLD_C)) {
					hasOverworld = true;
				}
			}
			boolean dimensional = hasEnd || (biomeCount > 0 && !hasOverworld && !hasNether);
			if (spacing < config.specialStructureMinSpacing && !dimensional) {
				continue;
			}

			results.add(new SpecialCandidate(
					ObjectiveType.VISIT_STRUCTURE,
					id,
					!"minecraft".equals(namespace),
					spacing,
					dimensional
			));
		}

		return results;
	}

	private static List<SpecialCandidate> scanExtremeCrafts(MinecraftServer server, Set<String> blacklistedMods) {
		Map<ResourceLocation, SpecialCandidate> found = new LinkedHashMap<>();

		//? if <1.21.2 {
		RegistryAccess access = server.registryAccess();
		for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
			ItemStack result;
			try {
				result = holder.value().getResultItem(access);
			} catch (RuntimeException ignored) {
				continue;
			}
			if (result == null || result.isEmpty()) {
				continue;
			}
			evaluateCraftItemCandidate(result.getItem(), result, blacklistedMods, found);
		}
		//?}

		// Safe multi-version fallback (1.21.4+ RecipeManager API removed getResultItem; also guarantees baseline endgame items)
		List<ResourceLocation> itemIds = new ArrayList<>(BuiltInRegistries.ITEM.keySet());
		itemIds.sort(Comparator.comparing(ResourceLocation::toString));
		for (ResourceLocation itemId : itemIds) {
			if (found.containsKey(itemId)) {
				continue;
			}
			Optional<Item> itemOpt = BuiltInRegistries.ITEM.getOptional(itemId);
			if (itemOpt.isEmpty() || itemOpt.get() == Items.AIR) {
				continue;
			}
			Item item = itemOpt.get();
			boolean vanillaCurated = VANILLA_ENDGAME_CRAFTABLES.contains(itemId);
			boolean externalMod = !"minecraft".equals(itemId.getNamespace().toLowerCase(Locale.ROOT));
			if (!vanillaCurated && !externalMod) {
				continue;
			}
			evaluateCraftItemCandidate(item, item.getDefaultInstance(), blacklistedMods, found);
		}

		List<SpecialCandidate> sorted = new ArrayList<>(found.values());
		sorted.sort(Comparator.comparing(c -> c.targetId().toString()));
		return sorted;
	}

	private static void evaluateCraftItemCandidate(
			Item item,
			ItemStack stack,
			Set<String> blacklistedMods,
			Map<ResourceLocation, SpecialCandidate> out
	) {
		if (item == Items.AIR || item instanceof SpawnEggItem || item instanceof GameMasterBlockItem) {
			return;
		}
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
		String namespace = itemId.getNamespace().toLowerCase(Locale.ROOT);
		if (blacklistedMods.contains(namespace)) {
			return;
		}
		if (containsAnyToken(itemId.getPath(), TECHNICAL_ITEM_TOKENS)) {
			return;
		}

		Rarity rarity = stack.getOrDefault(DataComponents.RARITY, Rarity.COMMON);
		boolean highRarity = rarity == Rarity.RARE || rarity == Rarity.EPIC;
		boolean curatedVanilla = VANILLA_ENDGAME_CRAFTABLES.contains(itemId);
		if (!highRarity && !curatedVanilla) {
			return;
		}

		double metric = rarity == Rarity.EPIC ? 3.0D : (rarity == Rarity.RARE ? 2.2D : 2.0D);
		if (itemId.equals(ResourceLocation.withDefaultNamespace("netherite_block"))
				|| itemId.equals(ResourceLocation.withDefaultNamespace("beacon"))
				|| itemId.equals(ResourceLocation.withDefaultNamespace("mace"))) {
			metric = 3.0D;
		}

		out.putIfAbsent(itemId, new SpecialCandidate(
				ObjectiveType.CRAFT_ITEM,
				itemId,
				!"minecraft".equals(namespace),
				metric,
				metric >= 3.0D
		));
	}

	/**
	 * Temporary placeholder item rewards until Milestone 4 plugs in DynamicRewardScanner + DynamicRewardRoller.
	 */
	private static List<QuestReward.RewardItem> defaultFallbackItems(
			SpecialDifficultyTier tier,
			RandomSource random,
			ResourceLocation targetId
	) {
		return switch (tier) {
			case TIER_I -> List.of(
					new QuestReward.RewardItem(EMERALD, 16 + random.nextInt(9), Optional.empty()),
					new QuestReward.RewardItem(DIAMOND, 4 + random.nextInt(4), Optional.empty())
			);
			case TIER_II -> List.of(
					new QuestReward.RewardItem(EMERALD, 24 + random.nextInt(13), Optional.empty()),
					new QuestReward.RewardItem(DIAMOND, 8 + random.nextInt(5), Optional.empty()),
					new QuestReward.RewardItem(EXPERIENCE_BOTTLE, 16, Optional.empty())
			);
			case TIER_III -> List.of(
					new QuestReward.RewardItem(EMERALD, 36 + random.nextInt(13), Optional.empty()),
					new QuestReward.RewardItem(NETHERITE_INGOT, 1 + random.nextInt(2), Optional.empty()),
					new QuestReward.RewardItem(EXPERIENCE_BOTTLE, 24, Optional.empty())
			);
		};
	}

	public static String npcShortId(UUID npcUuid) {
		if (npcUuid == null) {
			return "00000000";
		}
		return npcUuid.toString().replace("-", "").substring(0, 8).toLowerCase(Locale.ROOT);
	}

	public static boolean isSpecialQuestOwnedByNpc(ResourceLocation questId, UUID npcUuid) {
		if (questId == null || npcUuid == null) {
			return false;
		}
		String expectedPrefix = "special_dyn_" + npcShortId(npcUuid) + "_";
		return questId.getPath().startsWith(expectedPrefix);
	}

	public static int computeChiefBatchSize(UUID npcUuid, ModConfig config) {
		int min = config != null ? Math.max(1, config.villageChiefMinQuests) : 1;
		int max = config != null ? Math.max(min, config.villageChiefMaxQuests) : 3;
		if (max <= min || npcUuid == null) {
			return min;
		}
		long seed = computeSpecialSlotSeed(npcUuid, -1);
		RandomSource random = RandomSource.create(seed);
		return min + random.nextInt(max - min + 1);
	}

	public static long computeSpecialSlotSeed(UUID npcUuid, int slotIndex) {
		long seed = npcUuid.getMostSignificantBits() * 0x9E3779B97F4A7C15L;
		seed ^= Long.rotateLeft(npcUuid.getLeastSignificantBits(), 23);
		seed ^= (long) (slotIndex + 1) * 0xBF58476D1CE4E5B9L;
		return seed;
	}

	private static <T> Registry<T> getRegistry(RegistryAccess access, ResourceKey<Registry<T>> key) {
		//? if >=1.21.2 {
		/*return access.lookup(key).orElse(null);*/
		//?} else {
		return access.registry(key).orElse(null);
		//?}
	}

	private static <T> Stream<Holder.Reference<T>> listRegistryElements(Registry<T> registry) {
		//? if >=1.21.2 {
		/*return registry.listElements();*/
		//?} else {
		return registry.holders();
		//?}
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

	private static Set<String> toLowerSet(List<String> values) {
		Set<String> set = new HashSet<>();
		if (values != null) {
			for (String v : values) {
				if (v != null && !v.isBlank()) {
					set.add(v.trim().toLowerCase(Locale.ROOT));
				}
			}
		}
		return set;
	}

	private static int countVanilla(List<SpecialCandidate> list) {
		int c = 0;
		for (SpecialCandidate sc : list) {
			if (!sc.external()) {
				c++;
			}
		}
		return c;
	}

	private static int countExternal(List<SpecialCandidate> list) {
		int c = 0;
		for (SpecialCandidate sc : list) {
			if (sc.external()) {
				c++;
			}
		}
		return c;
	}
}
