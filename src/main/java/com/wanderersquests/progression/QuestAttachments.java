package com.wanderersquests.progression;

import com.wanderersquests.WanderersQuestsMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

public final class QuestAttachments {
	public static final AttachmentType<PlayerQuestData> PLAYER_QUEST_DATA = AttachmentRegistry.create(
			WanderersQuestsMod.id("player_quest_data"),
			builder -> builder
					.persistent(PlayerQuestData.CODEC)
					.initializer(PlayerQuestData::new)
					.copyOnDeath()
	);

	private QuestAttachments() {
	}

	public static void register() {
		// Triggers static registration of PLAYER_QUEST_DATA during mod initialization
	}

	public static PlayerQuestData get(ServerPlayer player) {
		return player.getAttachedOrCreate(PLAYER_QUEST_DATA);
	}

	public static void save(ServerPlayer player, PlayerQuestData data) {
		player.setAttached(PLAYER_QUEST_DATA, data.copy());
	}
}
