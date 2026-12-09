package com.wanderersquests.network.payload;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.QuestReward;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record SyncQuestDefinitionsPayload(List<QuestDefinition> definitions) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SyncQuestDefinitionsPayload> TYPE =
			new CustomPacketPayload.Type<>(WanderersQuestsMod.id("sync_quest_definitions"));

	private static final int MAX_DEFINITIONS = 4096;
	private static final int MAX_ITEMS = 64;

	public static final StreamCodec<RegistryFriendlyByteBuf, SyncQuestDefinitionsPayload> STREAM_CODEC =
			StreamCodec.of(SyncQuestDefinitionsPayload::encode, SyncQuestDefinitionsPayload::decode);

	public SyncQuestDefinitionsPayload {
		definitions = definitions == null ? List.of() : List.copyOf(definitions);
	}

	private static void encode(RegistryFriendlyByteBuf buf, SyncQuestDefinitionsPayload payload) {
		List<QuestDefinition> defs = payload.definitions();
		buf.writeVarInt(defs.size());
		for (QuestDefinition def : defs) {
			buf.writeResourceLocation(def.id());
			buf.writeEnum(def.rarity());
			buf.writeVarInt(def.minRank());
			buf.writeUtf(def.archetype());
			buf.writeUtf(def.titleKey());
			buf.writeUtf(def.descriptionKey());

			List<QuestObjective> objectives = def.objectives();
			buf.writeVarInt(objectives.size());
			for (QuestObjective obj : objectives) {
				buf.writeEnum(obj.type());
				buf.writeUtf(obj.target());
				buf.writeVarInt(obj.count());
			}

			QuestReward rewards = def.rewards();
			buf.writeVarInt(rewards.xp());
			buf.writeVarInt(rewards.reputation());
			List<QuestReward.RewardItem> items = rewards.items();
			buf.writeVarInt(items.size());
			for (QuestReward.RewardItem item : items) {
				buf.writeResourceLocation(item.id());
				buf.writeVarInt(item.count());
				buf.writeBoolean(item.potion().isPresent());
				item.potion().ifPresent(buf::writeResourceLocation);
			}
			buf.writeBoolean(rewards.lootTable().isPresent());
			rewards.lootTable().ifPresent(buf::writeResourceLocation);

			buf.writeBoolean(def.sourceModId().isPresent());
			def.sourceModId().ifPresent(buf::writeUtf);
			buf.writeBoolean(def.dynamicTitleArg().isPresent());
			def.dynamicTitleArg().ifPresent(buf::writeUtf);
		}
	}

	private static SyncQuestDefinitionsPayload decode(RegistryFriendlyByteBuf buf) {
		int count = Math.min(MAX_DEFINITIONS, Math.max(0, buf.readVarInt()));
		List<QuestDefinition> defs = new ArrayList<>(count);

		for (int i = 0; i < count; i++) {
			ResourceLocation id = buf.readResourceLocation();
			QuestRarity rarity = buf.readEnum(QuestRarity.class);
			int minRank = buf.readVarInt();
			String archetype = buf.readUtf();
			String titleKey = buf.readUtf();
			String descriptionKey = buf.readUtf();

			int objCount = Math.min(MAX_ITEMS, Math.max(0, buf.readVarInt()));
			List<QuestObjective> objectives = new ArrayList<>(objCount);
			for (int j = 0; j < objCount; j++) {
				ObjectiveType type = buf.readEnum(ObjectiveType.class);
				String target = buf.readUtf();
				int targetCount = buf.readVarInt();
				objectives.add(new QuestObjective(type, target, targetCount));
			}

			int xp = buf.readVarInt();
			int reputation = buf.readVarInt();
			int itemCount = Math.min(MAX_ITEMS, Math.max(0, buf.readVarInt()));
			List<QuestReward.RewardItem> items = new ArrayList<>(itemCount);
			for (int j = 0; j < itemCount; j++) {
				ResourceLocation itemId = buf.readResourceLocation();
				int stackCount = buf.readVarInt();
				Optional<ResourceLocation> potion = buf.readBoolean()
						? Optional.of(buf.readResourceLocation())
						: Optional.empty();
				items.add(new QuestReward.RewardItem(itemId, stackCount, potion));
			}
			Optional<ResourceLocation> lootTable = buf.readBoolean()
					? Optional.of(buf.readResourceLocation())
					: Optional.empty();

			Optional<String> sourceModId = buf.readBoolean()
					? Optional.of(buf.readUtf())
					: Optional.empty();
			Optional<String> dynamicTitleArg = buf.readBoolean()
					? Optional.of(buf.readUtf())
					: Optional.empty();

			defs.add(new QuestDefinition(
					id,
					rarity,
					minRank,
					archetype,
					titleKey,
					descriptionKey,
					objectives,
					new QuestReward(xp, reputation, items, lootTable),
					sourceModId,
					dynamicTitleArg
			));
		}

		return new SyncQuestDefinitionsPayload(defs);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
