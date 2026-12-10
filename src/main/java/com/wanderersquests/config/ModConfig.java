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
	public boolean hudEnabled = true;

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
