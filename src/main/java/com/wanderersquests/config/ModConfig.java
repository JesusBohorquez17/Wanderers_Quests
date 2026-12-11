package com.wanderersquests.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.wanderersquests.WanderersQuestsMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ModConfig {
	private static final Gson GSON = new GsonBuilder()
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	private static ModConfig instance;

	public boolean npcInvulnerable = true;
	public int questRotationTicks = 24000;
	public int completionCooldownTicks = 24000;
	public int abandonCooldownTicks = 6000;
	public double reputationMultiplier = 1.0;
	public double rewardXpMultiplier = 1.0;
	public int explorationCheckIntervalTicks = 40;
	public boolean allowTurnInAtAnyNpc = true;
	public boolean strictNpcSpecialization = true;
	public boolean hudEnabled = true;

	// Frontier Nomads appearance & climate adaptation (v1.4.0)
	public boolean enableBiomeAdaptation = true;
	public boolean enableNpcImposingScale = true;
	public boolean enableNpcCosmeticGear = false;
	public boolean enableNpc3dAccessories = true;
	public boolean enableNomadCabinStructures = true;
	public boolean enableVillageChiefHall = true;
	public double npcSpecialistScale = 1.06;
	public double npcImposingScale = 1.10;

	// Special dynamic quests & Village Chief thresholds (v1.3.0)
	public boolean enableVillageChief = true;
	public double villageChiefSpawnChance = 0.08;
	public int villageChiefMinQuests = 1;
	public int villageChiefMaxQuests = 3;
	public int villageChiefMinRank = 1;
	public boolean enableDynamicRareRewards = true;
	public double chiefModdedRewardChance = 0.75;
	public double chiefFullArmorSetChance = 0.30;
	public double maxRewardAttackDamage = 40.0;
	public List<String> chiefRewardBlacklist = new ArrayList<>();
	public List<String> chiefRewardWhitelist = new ArrayList<>();
	public double specialBossMinHealth = 200.0;
	public double specialEliteMinHealth = 45.0;
	public int specialStructureMinSpacing = 36;

	// Dynamic external mod compatibility (v1.2.0)
	public boolean enableExternalModQuests = true;
	public boolean enableExternalMobQuests = true;
	public boolean enableExternalBiomeQuests = true;
	public boolean enableExternalStructureQuests = true;
	public boolean requireNaturalSpawnOrEgg = true;
	public int maxExternalQuestsPerMod = 30;
	public int maxTotalExternalQuests = 300;
	public double maxExternalOfferRatio = 0.80;
	public List<String> compatBlacklistMods = new ArrayList<>();
	public List<String> compatBlacklistEntities = new ArrayList<>();
	public List<String> compatBlacklistBiomes = new ArrayList<>();
	public List<String> compatBlacklistStructures = new ArrayList<>();

	public static ModConfig get() {
		if (instance == null) {
			load();
		}
		return instance;
	}

	public static Path getConfigPath() {
		return FabricLoader.getInstance()
				.getConfigDir()
				.resolve(WanderersQuestsMod.MOD_ID + ".json");
	}

	public static ModConfig load() {
		Path path = getConfigPath();
		ModConfig loaded = null;

		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(reader, ModConfig.class);
			} catch (IOException | JsonParseException e) {
				WanderersQuestsMod.LOGGER.error("Failed to read config file at {}; falling back to defaults.", path, e);
			}
		}

		if (loaded == null) {
			loaded = new ModConfig();
		}

		loaded.validate();
		instance = loaded;
		save();
		return instance;
	}

	public static void save() {
		if (instance == null) {
			instance = new ModConfig();
		}

		Path path = getConfigPath();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException e) {
			WanderersQuestsMod.LOGGER.error("Failed to save config file at {}.", path, e);
		}
	}

	private void validate() {
		if (questRotationTicks < 1) {
			questRotationTicks = 24000;
		}
		if (completionCooldownTicks < 0) {
			completionCooldownTicks = 24000;
		}
		if (abandonCooldownTicks < 0) {
			abandonCooldownTicks = 0;
		}
		if (explorationCheckIntervalTicks < 1) {
			explorationCheckIntervalTicks = 40;
		}
		if (Double.isNaN(reputationMultiplier) || Double.isInfinite(reputationMultiplier) || reputationMultiplier < 0.0) {
			reputationMultiplier = 1.0;
		}
		if (Double.isNaN(rewardXpMultiplier) || Double.isInfinite(rewardXpMultiplier) || rewardXpMultiplier < 0.0) {
			rewardXpMultiplier = 1.0;
		}
		if (Double.isNaN(npcSpecialistScale) || Double.isInfinite(npcSpecialistScale)) {
			npcSpecialistScale = 1.06;
		} else if (npcSpecialistScale < 0.5) {
			npcSpecialistScale = 0.5;
		} else if (npcSpecialistScale > 2.0) {
			npcSpecialistScale = 2.0;
		}
		if (Double.isNaN(npcImposingScale) || Double.isInfinite(npcImposingScale)) {
			npcImposingScale = 1.10;
		} else if (npcImposingScale < 0.5) {
			npcImposingScale = 0.5;
		} else if (npcImposingScale > 2.0) {
			npcImposingScale = 2.0;
		}
		if (Double.isNaN(villageChiefSpawnChance) || Double.isInfinite(villageChiefSpawnChance)) {
			villageChiefSpawnChance = 0.08;
		} else if (villageChiefSpawnChance < 0.0) {
			villageChiefSpawnChance = 0.0;
		} else if (villageChiefSpawnChance > 1.0) {
			villageChiefSpawnChance = 1.0;
		}
		if (villageChiefMinQuests < 1) {
			villageChiefMinQuests = 1;
		} else if (villageChiefMinQuests > 5) {
			villageChiefMinQuests = 5;
		}
		if (villageChiefMaxQuests < villageChiefMinQuests) {
			villageChiefMaxQuests = villageChiefMinQuests;
		} else if (villageChiefMaxQuests > 5) {
			villageChiefMaxQuests = 5;
		}
		if (villageChiefMinRank < 1) {
			villageChiefMinRank = 1;
		} else if (villageChiefMinRank > 5) {
			villageChiefMinRank = 5;
		}
		if (Double.isNaN(chiefModdedRewardChance) || Double.isInfinite(chiefModdedRewardChance)) {
			chiefModdedRewardChance = 0.75;
		} else if (chiefModdedRewardChance < 0.0) {
			chiefModdedRewardChance = 0.0;
		} else if (chiefModdedRewardChance > 1.0) {
			chiefModdedRewardChance = 1.0;
		}
		if (Double.isNaN(chiefFullArmorSetChance) || Double.isInfinite(chiefFullArmorSetChance)) {
			chiefFullArmorSetChance = 0.30;
		} else if (chiefFullArmorSetChance < 0.0) {
			chiefFullArmorSetChance = 0.0;
		} else if (chiefFullArmorSetChance > 1.0) {
			chiefFullArmorSetChance = 1.0;
		}
		if (Double.isNaN(maxRewardAttackDamage) || Double.isInfinite(maxRewardAttackDamage) || maxRewardAttackDamage < 1.0) {
			maxRewardAttackDamage = 40.0;
		}
		chiefRewardBlacklist = sanitizeStringList(chiefRewardBlacklist);
		chiefRewardWhitelist = sanitizeStringList(chiefRewardWhitelist);
		if (Double.isNaN(specialBossMinHealth) || Double.isInfinite(specialBossMinHealth) || specialBossMinHealth < 20.0) {
			specialBossMinHealth = 200.0;
		}
		if (Double.isNaN(specialEliteMinHealth) || Double.isInfinite(specialEliteMinHealth) || specialEliteMinHealth < 10.0) {
			specialEliteMinHealth = 45.0;
		}
		if (specialStructureMinSpacing < 1) {
			specialStructureMinSpacing = 36;
		}
		if (maxExternalQuestsPerMod < 0) {
			maxExternalQuestsPerMod = 0;
		}
		if (maxTotalExternalQuests < 0) {
			maxTotalExternalQuests = 0;
		}
		if (Double.isNaN(maxExternalOfferRatio) || Double.isInfinite(maxExternalOfferRatio)) {
			maxExternalOfferRatio = 0.80;
		} else if (maxExternalOfferRatio < 0.0) {
			maxExternalOfferRatio = 0.0;
		} else if (maxExternalOfferRatio > 1.0) {
			maxExternalOfferRatio = 1.0;
		}
		compatBlacklistMods = sanitizeStringList(compatBlacklistMods);
		compatBlacklistEntities = sanitizeStringList(compatBlacklistEntities);
		compatBlacklistBiomes = sanitizeStringList(compatBlacklistBiomes);
		compatBlacklistStructures = sanitizeStringList(compatBlacklistStructures);
	}

	private static List<String> sanitizeStringList(List<String> raw) {
		if (raw == null || raw.isEmpty()) {
			return new ArrayList<>();
		}
		Set<String> cleaned = new LinkedHashSet<>();
		for (String entry : raw) {
			if (entry != null) {
				String normalized = entry.trim().toLowerCase(Locale.ROOT);
				if (!normalized.isEmpty()) {
					cleaned.add(normalized);
				}
			}
		}
		return new ArrayList<>(cleaned);
	}
}
