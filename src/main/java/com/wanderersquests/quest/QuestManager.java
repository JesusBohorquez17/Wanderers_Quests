package com.wanderersquests.quest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.compat.DynamicModQuestGenerator;
import com.wanderersquests.config.ModConfig;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.Reader;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class QuestManager implements SimpleSynchronousResourceReloadListener {
	private static final QuestManager INSTANCE = new QuestManager();
	private static final ResourceLocation RELOAD_LISTENER_ID = WanderersQuestsMod.id("quests");
	private static final String QUESTS_DIRECTORY = "quests";

	private volatile Map<ResourceLocation, QuestDefinition> staticQuests = Collections.emptyMap();
	private volatile Map<ResourceLocation, QuestDefinition> quests = Collections.emptyMap();
	private volatile DynamicModQuestGenerator.GenerationReport lastCompatReport =
			DynamicModQuestGenerator.GenerationReport.empty(true);

	private QuestManager() {
	}

	public static QuestManager getInstance() {
		return INSTANCE;
	}

	public static void register() {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(INSTANCE);
	}

	@Override
	public ResourceLocation getFabricId() {
		return RELOAD_LISTENER_ID;
	}

	@Override
	public void onResourceManagerReload(ResourceManager resourceManager) {
		reload(resourceManager);
	}

	public int reload(ResourceManager resourceManager) {
		Map<ResourceLocation, QuestDefinition> loaded = new LinkedHashMap<>();
		Map<ResourceLocation, Resource> resources = resourceManager.listResources(
				QUESTS_DIRECTORY,
				location -> location.getPath().endsWith(".json")
		);

		for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
			ResourceLocation fileLocation = entry.getKey();
			Resource resource = entry.getValue();

			try (Reader reader = resource.openAsReader()) {
				JsonElement json = JsonParser.parseReader(reader);
				DataResult<QuestDefinition> result = QuestDefinition.CODEC.parse(JsonOps.INSTANCE, json);

				result.resultOrPartial(error ->
						WanderersQuestsMod.LOGGER.error("Invalid quest JSON at '{}': {}", fileLocation, error)
				).ifPresent(definition -> {
					if (loaded.containsKey(definition.id())) {
						WanderersQuestsMod.LOGGER.warn(
								"Duplicate quest id '{}' in '{}'; overriding previous definition.",
								definition.id(),
								fileLocation
						);
					}
					loaded.put(definition.id(), definition);
				});
			} catch (IOException | JsonParseException e) {
				WanderersQuestsMod.LOGGER.error("Failed to read quest JSON file '{}'.", fileLocation, e);
			}
		}

		this.staticQuests = Collections.unmodifiableMap(loaded);
		this.quests = this.staticQuests;
		this.lastCompatReport = DynamicModQuestGenerator.GenerationReport.empty(ModConfig.get().enableExternalModQuests);
		WanderersQuestsMod.LOGGER.info("Loaded {} static quest definitions.", this.staticQuests.size());
		return this.staticQuests.size();
	}

	public int regenerateExternalQuests(MinecraftServer server) {
		ModConfig config = ModConfig.get();
		DynamicModQuestGenerator.GenerationReport report =
				DynamicModQuestGenerator.generate(server, this.staticQuests.values(), config);

		Map<ResourceLocation, QuestDefinition> combined = new LinkedHashMap<>(this.staticQuests);
		for (QuestDefinition dynamicDef : report.quests()) {
			combined.putIfAbsent(dynamicDef.id(), dynamicDef);
		}

		this.quests = Collections.unmodifiableMap(combined);
		this.lastCompatReport = report;
		WanderersQuestsMod.LOGGER.info(
				"Quest catalog ready: {} static + {} dynamic external quests ({} external mods detected).",
				this.staticQuests.size(),
				report.quests().size(),
				report.detectedModsCount()
		);
		return this.quests.size();
	}

	public int getStaticQuestCount() {
		return staticQuests.size();
	}

	public int getDynamicQuestCount() {
		return lastCompatReport.quests().size();
	}

	public List<QuestDefinition> getDynamicQuests() {
		return lastCompatReport.quests();
	}

	public DynamicModQuestGenerator.GenerationReport getLastCompatReport() {
		return lastCompatReport;
	}

	public Optional<QuestDefinition> getQuest(ResourceLocation questId) {
		return Optional.ofNullable(quests.get(questId));
	}

	public Collection<QuestDefinition> getAllQuests() {
		return quests.values();
	}

	public Map<ResourceLocation, QuestDefinition> getQuestsMap() {
		return quests;
	}

	public List<QuestDefinition> getQuestsByRarity(QuestRarity rarity) {
		return quests.values().stream()
				.filter(def -> def.rarity() == rarity)
				.toList();
	}
}
