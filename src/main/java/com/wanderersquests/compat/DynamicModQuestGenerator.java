package com.wanderersquests.compat;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

public final class DynamicModQuestGenerator {
	private static final Set<String> ALWAYS_EXCLUDED_NAMESPACES = Set.of(
			"minecraft",
			WanderersQuestsMod.MOD_ID
	);

	private DynamicModQuestGenerator() {
	}

	public record GenerationReport(
			boolean enabled,
			List<QuestDefinition> quests,
			int detectedModsCount,
			int mobCount,
			int bossCount,
			int biomeCount,
			int structureCount,
			Map<QuestRarity, Integer> countByRarity,
			boolean hitPerModLimit,
			boolean hitTotalLimit
	) {
		public static GenerationReport disabled() {
			return new GenerationReport(false, List.of(), 0, 0, 0, 0, 0, Collections.emptyMap(), false, false);
		}

		public static GenerationReport empty(boolean enabled) {
			return new GenerationReport(enabled, List.of(), 0, 0, 0, 0, 0, Collections.emptyMap(), false, false);
		}
	}

	public static GenerationReport generate(
			MinecraftServer server,
			Collection<QuestDefinition> staticQuests,
			ModConfig config
	) {
		if (server == null || config == null || !config.enableExternalModQuests) {
			return GenerationReport.disabled();
		}
		if (config.maxExternalQuestsPerMod <= 0 || config.maxTotalExternalQuests <= 0) {
			return GenerationReport.empty(true);
		}

		Set<String> blacklistedMods = new HashSet<>(ALWAYS_EXCLUDED_NAMESPACES);
		if (config.compatBlacklistMods != null) {
			for (String mod : config.compatBlacklistMods) {
				if (mod != null && !mod.isBlank()) {
					blacklistedMods.add(mod.trim().toLowerCase(Locale.ROOT));
				}
			}
		}

		Set<String> blacklistedEntities = toLowerSet(config.compatBlacklistEntities);
		Set<String> blacklistedBiomes = toLowerSet(config.compatBlacklistBiomes);
		Set<String> blacklistedStructures = toLowerSet(config.compatBlacklistStructures);

		Set<ResourceLocation> staticIds = new HashSet<>();
		Set<String> staticTargetKeys = new HashSet<>();
		if (staticQuests != null) {
			for (QuestDefinition def : staticQuests) {
				staticIds.add(def.id());
				for (QuestObjective obj : def.objectives()) {
					staticTargetKeys.add(targetKey(obj.type(), obj.target()));
				}
			}
		}

		RegistryAccess registryAccess = server.registryAccess();
		Registry<Biome> biomeRegistry = getRegistry(registryAccess, Registries.BIOME);
		Registry<Structure> structureRegistry = getRegistry(registryAccess, Registries.STRUCTURE);
		Registry<StructureSet> structureSetRegistry = getRegistry(registryAccess, Registries.STRUCTURE_SET);

		Map<String, List<QuestDefinition>> candidatesByMod = new TreeMap<>();

		// 1. Mobs & Bosses
		if (config.enableExternalMobQuests) {
			Set<EntityType<?>> naturallySpawned = config.requireNaturalSpawnOrEgg
					? collectNaturallySpawnedEntities(biomeRegistry)
					: Collections.emptySet();

			List<ResourceLocation> entityIds = new ArrayList<>(BuiltInRegistries.ENTITY_TYPE.keySet());
			entityIds.sort(Comparator.comparing(ResourceLocation::toString));

			for (ResourceLocation entityId : entityIds) {
				String namespace = entityId.getNamespace().toLowerCase(Locale.ROOT);
				if (blacklistedMods.contains(namespace)) {
					continue;
				}
				if (blacklistedEntities.contains(entityId.toString().toLowerCase(Locale.ROOT))) {
					continue;
				}

				Optional<EntityType<?>> entityOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
				if (entityOpt.isEmpty()) {
					continue;
				}

				ExternalQuestClassifier.classifyMob(entityId, entityOpt.get(), naturallySpawned, config)
						.ifPresent(def -> addIfNotOverridden(def, staticIds, staticTargetKeys, candidatesByMod));
			}
		}

		// 2. Biomes
		if (config.enableExternalBiomeQuests && biomeRegistry != null) {
			List<Holder.Reference<Biome>> biomeHolders = listRegistryElements(biomeRegistry)
					.sorted(Comparator.comparing(ref -> ref.key().location().toString()))
					.toList();

			for (Holder.Reference<Biome> biomeRef : biomeHolders) {
				ResourceLocation biomeId = biomeRef.key().location();
				String namespace = biomeId.getNamespace().toLowerCase(Locale.ROOT);
				if (blacklistedMods.contains(namespace)) {
					continue;
				}
				if (blacklistedBiomes.contains(biomeId.toString().toLowerCase(Locale.ROOT))) {
					continue;
				}

				ExternalQuestClassifier.classifyBiome(biomeId, biomeRef)
						.ifPresent(def -> addIfNotOverridden(def, staticIds, staticTargetKeys, candidatesByMod));
			}
		}

		// 3. Structures (strictly requiring presence in at least one active StructureSet)
		if (config.enableExternalStructureQuests && structureRegistry != null && structureSetRegistry != null) {
			Map<ResourceLocation, Integer> structureSpacing = collectActiveStructureSpacings(structureSetRegistry);
			List<Holder.Reference<Structure>> structureHolders = listRegistryElements(structureRegistry)
					.sorted(Comparator.comparing(ref -> ref.key().location().toString()))
					.toList();

			for (Holder.Reference<Structure> structureRef : structureHolders) {
				ResourceLocation structureId = structureRef.key().location();
				String namespace = structureId.getNamespace().toLowerCase(Locale.ROOT);
				if (blacklistedMods.contains(namespace)) {
					continue;
				}
				if (blacklistedStructures.contains(structureId.toString().toLowerCase(Locale.ROOT))) {
					continue;
				}
				Integer spacing = structureSpacing.get(structureId);
				if (spacing == null) {
					continue;
				}

				ExternalQuestClassifier.classifyStructure(structureId, structureRef, spacing)
						.ifPresent(def -> addIfNotOverridden(def, staticIds, staticTargetKeys, candidatesByMod));
			}
		}

		if (candidatesByMod.isEmpty()) {
			return GenerationReport.empty(true);
		}

		// 4. Enforce per-mod cap (prioritizing bosses and rarity variety)
		boolean hitPerModLimit = false;
		Map<String, Deque<QuestDefinition>> cappedByMod = new LinkedHashMap<>();
		for (Map.Entry<String, List<QuestDefinition>> entry : candidatesByMod.entrySet()) {
			List<QuestDefinition> prioritized = prioritizeModCandidates(entry.getValue());
			if (prioritized.size() > config.maxExternalQuestsPerMod) {
				hitPerModLimit = true;
				prioritized = prioritized.subList(0, config.maxExternalQuestsPerMod);
			}
			cappedByMod.put(entry.getKey(), new ArrayDeque<>(prioritized));
		}

		// 5. Enforce global cap fairly (round-robin across mods)
		boolean hitTotalLimit = false;
		List<QuestDefinition> finalQuests = new ArrayList<>();
		boolean progress = true;
		while (progress && finalQuests.size() < config.maxTotalExternalQuests) {
			progress = false;
			for (Deque<QuestDefinition> queue : cappedByMod.values()) {
				if (finalQuests.size() >= config.maxTotalExternalQuests) {
					break;
				}
				QuestDefinition next = queue.pollFirst();
				if (next != null) {
					finalQuests.add(next);
					progress = true;
				}
			}
		}

		for (Deque<QuestDefinition> remaining : cappedByMod.values()) {
			if (!remaining.isEmpty()) {
				hitTotalLimit = true;
				break;
			}
		}

		// 6. Compute report metrics
		Set<String> includedMods = new LinkedHashSet<>();
		int mobCount = 0;
		int bossCount = 0;
		int biomeCount = 0;
		int structureCount = 0;
		Map<QuestRarity, Integer> countByRarity = new EnumMap<>(QuestRarity.class);

		for (QuestDefinition def : finalQuests) {
			def.sourceModId().ifPresent(includedMods::add);
			countByRarity.merge(def.rarity(), 1, Integer::sum);
			if (!def.objectives().isEmpty()) {
				switch (def.objectives().get(0).type()) {
					case KILL_ENTITY -> mobCount++;
					case KILL_BOSS -> bossCount++;
					case VISIT_BIOME -> biomeCount++;
					case VISIT_STRUCTURE -> structureCount++;
					case COLLECT_ITEM, CRAFT_ITEM -> {
					}
				}
			}
		}

		return new GenerationReport(
				true,
				List.copyOf(finalQuests),
				includedMods.size(),
				mobCount,
				bossCount,
				biomeCount,
				structureCount,
				Collections.unmodifiableMap(countByRarity),
				hitPerModLimit,
				hitTotalLimit
		);
	}

	private static void addIfNotOverridden(
			QuestDefinition def,
			Set<ResourceLocation> staticIds,
			Set<String> staticTargetKeys,
			Map<String, List<QuestDefinition>> candidatesByMod
	) {
		if (staticIds.contains(def.id())) {
			return;
		}
		if (!def.objectives().isEmpty()) {
			QuestObjective primary = def.objectives().get(0);
			if (staticTargetKeys.contains(targetKey(primary.type(), primary.target()))) {
				return;
			}
		}
		String modId = def.sourceModId().orElse("unknown").toLowerCase(Locale.ROOT);
		candidatesByMod.computeIfAbsent(modId, k -> new ArrayList<>()).add(def);
	}

	/**
	 * Prioritizes bosses first, then interleaves across rarities so a single rarity tier
	 * cannot monopolize a mod's per-mod quota.
	 */
	private static List<QuestDefinition> prioritizeModCandidates(List<QuestDefinition> raw) {
		List<QuestDefinition> bosses = new ArrayList<>();
		Map<QuestRarity, Deque<QuestDefinition>> byRarity = new EnumMap<>(QuestRarity.class);
		for (QuestRarity rarity : QuestRarity.values()) {
			byRarity.put(rarity, new ArrayDeque<>());
		}

		List<QuestDefinition> sorted = new ArrayList<>(raw);
		sorted.sort(Comparator.comparing(def -> def.id().toString()));

		for (QuestDefinition def : sorted) {
			boolean isBoss = !def.objectives().isEmpty() && def.objectives().get(0).type() == ObjectiveType.KILL_BOSS;
			if (isBoss) {
				bosses.add(def);
			} else {
				byRarity.get(def.rarity()).addLast(def);
			}
		}

		List<QuestDefinition> ordered = new ArrayList<>(sorted.size());
		ordered.addAll(bosses);

		QuestRarity[] roundOrder = {
				QuestRarity.EPIC,
				QuestRarity.RARE,
				QuestRarity.UNCOMMON,
				QuestRarity.COMMON,
				QuestRarity.LEGENDARY
		};
		boolean added = true;
		while (added) {
			added = false;
			for (QuestRarity rarity : roundOrder) {
				QuestDefinition next = byRarity.get(rarity).pollFirst();
				if (next != null) {
					ordered.add(next);
					added = true;
				}
			}
		}
		return ordered;
	}

	private static Set<EntityType<?>> collectNaturallySpawnedEntities(Registry<Biome> biomeRegistry) {
		if (biomeRegistry == null) {
			return Collections.emptySet();
		}
		Set<EntityType<?>> spawned = new HashSet<>();
		listRegistryElements(biomeRegistry).forEach(biomeRef -> {
			MobSpawnSettings settings = biomeRef.value().getMobSettings();
			for (MobCategory category : MobCategory.values()) {
				//? if >=1.21.5 {
				/*for (var weighted : settings.getMobs(category).unwrap()) {
					spawned.add(weighted.value().type());
				}*/
				//?} else {
				for (MobSpawnSettings.SpawnerData data : settings.getMobs(category).unwrap()) {
					spawned.add(data.type);
				}
				//?}
			}
		});
		return spawned;
	}

	private static Map<ResourceLocation, Integer> collectActiveStructureSpacings(Registry<StructureSet> structureSetRegistry) {
		Map<ResourceLocation, Integer> spacings = new HashMap<>();
		listRegistryElements(structureSetRegistry).forEach(setRef -> {
			StructureSet set = setRef.value();
			StructurePlacement placement = set.placement();
			int spacing = placement instanceof RandomSpreadStructurePlacement spread ? spread.spacing() : 32;

			for (StructureSet.StructureSelectionEntry selection : set.structures()) {
				selection.structure().unwrapKey().ifPresent(key -> {
					ResourceLocation structureId = key.location();
					spacings.merge(structureId, spacing, Math::min);
				});
			}
		});
		return spacings;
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

	private static Set<String> toLowerSet(List<String> values) {
		if (values == null || values.isEmpty()) {
			return Collections.emptySet();
		}
		Set<String> set = new HashSet<>(values.size());
		for (String v : values) {
			if (v != null && !v.isBlank()) {
				set.add(v.trim().toLowerCase(Locale.ROOT));
			}
		}
		return set;
	}

	private static String targetKey(ObjectiveType type, String target) {
		return type.name() + "|" + (target == null ? "" : target.trim().toLowerCase(Locale.ROOT));
	}
}
