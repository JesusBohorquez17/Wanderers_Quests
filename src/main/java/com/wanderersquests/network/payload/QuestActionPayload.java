package com.wanderersquests.network.payload;

import com.wanderersquests.WanderersQuestsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record QuestActionPayload(
		Action action,
		ResourceLocation questId,
		int npcEntityId
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<QuestActionPayload> TYPE =
			new CustomPacketPayload.Type<>(WanderersQuestsMod.id("quest_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, QuestActionPayload> STREAM_CODEC =
			StreamCodec.of(QuestActionPayload::encode, QuestActionPayload::decode);

	public enum Action {
		ACCEPT,
		TURN_IN,
		ABANDON,
		PIN
	}

	private static void encode(RegistryFriendlyByteBuf buf, QuestActionPayload payload) {
		buf.writeEnum(payload.action());
		buf.writeResourceLocation(payload.questId());
		buf.writeVarInt(payload.npcEntityId());
	}

	private static QuestActionPayload decode(RegistryFriendlyByteBuf buf) {
		Action action = buf.readEnum(Action.class);
		ResourceLocation questId = buf.readResourceLocation();
		int npcEntityId = buf.readVarInt();
		return new QuestActionPayload(action, questId, npcEntityId);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
