package com.wanderersquests.network.payload;

import com.wanderersquests.WanderersQuestsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record OpenNpcScreenPayload(
		int npcEntityId,
		String archetype,
		Component npcName,
		List<ResourceLocation> offeredQuestIds
) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenNpcScreenPayload> TYPE =
			new CustomPacketPayload.Type<>(WanderersQuestsMod.id("open_npc_screen"));

	public static final StreamCodec<RegistryFriendlyByteBuf, OpenNpcScreenPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT,
			OpenNpcScreenPayload::npcEntityId,
			ByteBufCodecs.STRING_UTF8,
			OpenNpcScreenPayload::archetype,
			ComponentSerialization.TRUSTED_STREAM_CODEC,
			OpenNpcScreenPayload::npcName,
			ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(32)),
			OpenNpcScreenPayload::offeredQuestIds,
			OpenNpcScreenPayload::new
	);

	public OpenNpcScreenPayload {
		archetype = archetype == null ? "explorer" : archetype;
		npcName = npcName == null ? Component.empty() : npcName;
		offeredQuestIds = offeredQuestIds == null ? List.of() : List.copyOf(offeredQuestIds);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
