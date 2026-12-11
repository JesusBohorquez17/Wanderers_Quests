package com.wanderersquests.network.payload;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.progression.ActiveQuest;
import com.wanderersquests.progression.PlayerQuestData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public record SyncQuestDataPayload(PlayerQuestData questData) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SyncQuestDataPayload> TYPE =
			new CustomPacketPayload.Type<>(WanderersQuestsMod.id("sync_quest_data"));

	private static final int MAX_COLLECTION_ENTRIES = 4096;
	private static final int MAX_OBJECTIVES_PER_QUEST = 64;

	public static final StreamCodec<RegistryFriendlyByteBuf, SyncQuestDataPayload> STREAM_CODEC =
			StreamCodec.of(SyncQuestDataPayload::encode, SyncQuestDataPayload::decode);

	private static void encode(RegistryFriendlyByteBuf buf, SyncQuestDataPayload payload) {
		PlayerQuestData data = payload.questData();
		buf.writeVarInt(data.getReputation());
		buf.writeVarInt(data.getRank());

		List<ActiveQuest> activeQuests = data.getActiveQuests();
		buf.writeVarInt(activeQuests.size());
		for (ActiveQuest active : activeQuests) {
			buf.writeResourceLocation(active.getQuestId());
			int[] progress = active.getObjectiveProgress();
			buf.writeVarInt(progress.length);
			for (int value : progress) {
				buf.writeVarInt(value);
			}
			buf.writeVarLong(active.getAcceptedGameTime());
			buf.writeBoolean(active.isReadyToTurnIn());
		}

		Map<ResourceLocation, Integer> completed = data.getCompletedCounts();
		buf.writeVarInt(completed.size());
		for (Map.Entry<ResourceLocation, Integer> entry : completed.entrySet()) {
			buf.writeResourceLocation(entry.getKey());
			buf.writeVarInt(entry.getValue());
		}

		Map<ResourceLocation, Long> cooldowns = data.getCooldowns();
		buf.writeVarInt(cooldowns.size());
		for (Map.Entry<ResourceLocation, Long> entry : cooldowns.entrySet()) {
			buf.writeResourceLocation(entry.getKey());
			buf.writeVarLong(entry.getValue());
		}

		Optional<ResourceLocation> pinned = data.getPinnedQuestId();
		buf.writeBoolean(pinned.isPresent());
		pinned.ifPresent(buf::writeResourceLocation);

		Map<UUID, Set<ResourceLocation>> chiefContracts = data.getCompletedChiefContracts();
		buf.writeVarInt(chiefContracts.size());
		for (Map.Entry<UUID, Set<ResourceLocation>> entry : chiefContracts.entrySet()) {
			buf.writeUUID(entry.getKey());
			Set<ResourceLocation> ids = entry.getValue();
			buf.writeVarInt(ids.size());
			for (ResourceLocation id : ids) {
				buf.writeResourceLocation(id);
			}
		}
	}

	private static SyncQuestDataPayload decode(RegistryFriendlyByteBuf buf) {
		int reputation = buf.readVarInt();
		int rank = buf.readVarInt();

		int activeSize = Math.min(MAX_COLLECTION_ENTRIES, Math.max(0, buf.readVarInt()));
		List<ActiveQuest> activeQuests = new ArrayList<>(activeSize);
		for (int i = 0; i < activeSize; i++) {
			ResourceLocation questId = buf.readResourceLocation();
			int progressLen = Math.min(MAX_OBJECTIVES_PER_QUEST, Math.max(0, buf.readVarInt()));
			int[] progress = new int[progressLen];
			for (int j = 0; j < progressLen; j++) {
				progress[j] = buf.readVarInt();
			}
			long acceptedTime = buf.readVarLong();
			boolean ready = buf.readBoolean();
			activeQuests.add(new ActiveQuest(questId, progress, acceptedTime, ready));
		}

		int completedSize = Math.min(MAX_COLLECTION_ENTRIES, Math.max(0, buf.readVarInt()));
		Map<ResourceLocation, Integer> completed = new LinkedHashMap<>(completedSize);
		for (int i = 0; i < completedSize; i++) {
			completed.put(buf.readResourceLocation(), buf.readVarInt());
		}

		int cooldownSize = Math.min(MAX_COLLECTION_ENTRIES, Math.max(0, buf.readVarInt()));
		Map<ResourceLocation, Long> cooldowns = new LinkedHashMap<>(cooldownSize);
		for (int i = 0; i < cooldownSize; i++) {
			cooldowns.put(buf.readResourceLocation(), buf.readVarLong());
		}

		Optional<ResourceLocation> pinned = buf.readBoolean()
				? Optional.of(buf.readResourceLocation())
				: Optional.empty();

		int chiefMapSize = Math.min(MAX_COLLECTION_ENTRIES, Math.max(0, buf.readVarInt()));
		Map<UUID, Set<ResourceLocation>> chiefContracts = new LinkedHashMap<>(chiefMapSize);
		for (int i = 0; i < chiefMapSize; i++) {
			UUID chiefUuid = buf.readUUID();
			int setSize = Math.min(MAX_OBJECTIVES_PER_QUEST, Math.max(0, buf.readVarInt()));
			Set<ResourceLocation> ids = new LinkedHashSet<>(setSize);
			for (int j = 0; j < setSize; j++) {
				ids.add(buf.readResourceLocation());
			}
			chiefContracts.put(chiefUuid, ids);
		}

		return new SyncQuestDataPayload(new PlayerQuestData(
				reputation,
				rank,
				activeQuests,
				completed,
				cooldowns,
				pinned,
				0,
				chiefContracts
		));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
