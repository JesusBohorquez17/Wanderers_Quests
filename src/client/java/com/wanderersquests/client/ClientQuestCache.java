package com.wanderersquests.client;

import com.wanderersquests.compat.DynamicSpecialQuestGenerator;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.NpcArchetype;
import com.wanderersquests.network.payload.OpenNpcScreenPayload;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.progression.PlayerQuestData;
import com.wanderersquests.quest.QuestDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class ClientQuestCache {
	private static Map<ResourceLocation, QuestDefinition> definitions = Collections.emptyMap();
	private static PlayerQuestData playerData = new PlayerQuestData();
	private static Optional<OpenNpcScreenPayload> lastNpcScreenPayload = Optional.empty();
	private static Consumer<OpenNpcScreenPayload> openNpcScreenHandler = null;

	private ClientQuestCache() {
	}

	public static void setDefinitions(List<QuestDefinition> syncedDefinitions) {
		Map<ResourceLocation, QuestDefinition> map = new LinkedHashMap<>();
		if (syncedDefinitions != null) {
			for (QuestDefinition def : syncedDefinitions) {
				map.put(def.id(), def);
			}
		}
		definitions = Collections.unmodifiableMap(map);
	}

	public static Optional<QuestDefinition> getDefinition(ResourceLocation questId) {
		return Optional.ofNullable(definitions.get(questId));
	}

	public static Collection<QuestDefinition> getAllDefinitions() {
		return definitions.values();
	}

	public static Map<ResourceLocation, QuestDefinition> getDefinitionsMap() {
		return definitions;
	}

	public static void setPlayerData(PlayerQuestData syncedData) {
		playerData = syncedData == null ? new PlayerQuestData() : syncedData.copy();
	}

	public static PlayerQuestData getPlayerData() {
		return playerData;
	}

	public static Optional<OpenNpcScreenPayload> getLastNpcScreenPayload() {
		return lastNpcScreenPayload;
	}

	public static void setOpenNpcScreenHandler(Consumer<OpenNpcScreenPayload> handler) {
		openNpcScreenHandler = Objects.requireNonNull(handler, "openNpcScreenHandler");
	}

	public static boolean hasOpenNpcScreenHandler() {
		return openNpcScreenHandler != null;
	}

	public static void handleOpenNpcScreen(OpenNpcScreenPayload payload) {
		lastNpcScreenPayload = Optional.ofNullable(payload);
		if (payload != null && openNpcScreenHandler != null) {
			openNpcScreenHandler.accept(payload);
		}
	}

	public static Optional<ActiveQuest> getPinnedActiveQuest() {
		return playerData.getPinnedQuestId().flatMap(playerData::getActiveQuest);
	}

	public static boolean hasReadyToTurnInQuest(String npcArchetype) {
		return hasReadyToTurnInQuest(npcArchetype, null);
	}

	public static boolean hasReadyToTurnInQuest(String npcArchetype, UUID npcUuid) {
		boolean allowAnyNpc = ModConfig.get().allowTurnInAtAnyNpc;
		boolean isChief = NpcArchetype.fromId(npcArchetype).map(NpcArchetype::isVillageChief).orElse(false);

		for (ActiveQuest active : playerData.getActiveQuests()) {
			if (!active.isReadyToTurnIn()) {
				continue;
			}
			Optional<QuestDefinition> defOpt = getDefinition(active.getQuestId());
			if (defOpt.isPresent() && defOpt.get().isSpecial()) {
				if (isChief && DynamicSpecialQuestGenerator.isSpecialQuestOwnedByNpc(active.getQuestId(), npcUuid)) {
					return true;
				}
				continue;
			}
			if (isChief) {
				continue;
			}
			if (allowAnyNpc || defOpt.isEmpty() || defOpt.get().matchesNpcArchetype(npcArchetype)) {
				return true;
			}
		}
		return false;
	}

	public static boolean hasAcceptableQuest(String npcArchetype, long clientGameTime) {
		return hasAcceptableQuest(npcArchetype, null, clientGameTime);
	}

	public static boolean hasAcceptableQuest(String npcArchetype, UUID npcUuid, long clientGameTime) {
		if (playerData.getActiveQuests().size() >= playerData.getAdventurerRank().getMaxActiveQuests()) {
			return false;
		}
		Optional<NpcArchetype> specialist = NpcArchetype.fromId(npcArchetype);
		if (specialist.isPresent() && specialist.get().isVillageChief()) {
			if (npcUuid == null || playerData.getRank() < ModConfig.get().villageChiefMinRank) {
				return false;
			}
			int batchSize = DynamicSpecialQuestGenerator.computeChiefBatchSize(npcUuid, ModConfig.get());
			return playerData.getCompletedChiefContractsFor(npcUuid).size() < batchSize;
		}

		boolean strict = ModConfig.get().strictNpcSpecialization;
		for (QuestDefinition def : definitions.values()) {
			if (def.isSpecial()) {
				continue;
			}
			if (def.minRank() <= playerData.getRank()
					&& !playerData.hasActiveQuest(def.id())
					&& !playerData.isOnCooldown(def.id(), clientGameTime)) {
				if (strict && specialist.isPresent() && !specialist.get().matchesQuestStrictly(def)) {
					continue;
				}
				return true;
			}
		}
		return false;
	}

	public static void clear() {
		definitions = Collections.emptyMap();
		playerData = new PlayerQuestData();
		lastNpcScreenPayload = Optional.empty();
	}
}
