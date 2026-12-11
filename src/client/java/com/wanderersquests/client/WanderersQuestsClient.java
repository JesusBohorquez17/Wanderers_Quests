package com.wanderersquests.client;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.client.gui.NpcContractScreen;
import com.wanderersquests.client.gui.QuestJournalScreen;
import com.wanderersquests.client.hud.QuestHudOverlay;
import com.wanderersquests.client.render.GuildNpcAccessoriesModel;
import com.wanderersquests.client.render.GuildNpcRenderer;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.item.QuestJournalItem;
import com.wanderersquests.network.payload.OpenNpcScreenPayload;
import com.wanderersquests.network.payload.QuestActionPayload;
import com.wanderersquests.network.payload.SyncQuestDataPayload;
import com.wanderersquests.network.payload.SyncQuestDefinitionsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

public class WanderersQuestsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityModelLayerRegistry.registerModelLayer(
				GuildNpcAccessoriesModel.LAYER_LOCATION,
				GuildNpcAccessoriesModel::createBodyLayer
		);
		EntityRendererRegistry.register(ModEntities.GUILD_NPC, GuildNpcRenderer::new);

		QuestJournalItem.setClientOpenScreenHandler(WanderersQuestsClient::openQuestJournalScreen);
		KeyBindings.register(WanderersQuestsClient::openQuestJournalScreen);

		ClientQuestCache.setOpenNpcScreenHandler(payload -> {
			Minecraft client = Minecraft.getInstance();
			if (client.screen instanceof NpcContractScreen openScreen
					&& openScreen.getNpcEntityId() == payload.npcEntityId()) {
				openScreen.updatePayload(payload);
			} else {
				client.setScreen(new NpcContractScreen(payload));
			}
		});

		QuestHudOverlay.register();
		registerClientNetworking();

		WanderersQuestsMod.LOGGER.info("Wanderer's Quests client initialized.");
	}

	public static void openQuestJournalScreen() {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null) {
			client.setScreen(new QuestJournalScreen());
		}
	}

	private static void registerClientNetworking() {
		ClientPlayNetworking.registerGlobalReceiver(SyncQuestDefinitionsPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					ClientQuestCache.setDefinitions(payload.definitions());
					refreshOpenQuestScreen(context.client());
				})
		);

		ClientPlayNetworking.registerGlobalReceiver(SyncQuestDataPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					ClientQuestCache.setPlayerData(payload.questData());
					refreshOpenQuestScreen(context.client());
				})
		);

		ClientPlayNetworking.registerGlobalReceiver(OpenNpcScreenPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientQuestCache.handleOpenNpcScreen(payload))
		);

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
				client.execute(ClientQuestCache::clear)
		);
	}

	private static void refreshOpenQuestScreen(Minecraft client) {
		if (client.screen instanceof NpcContractScreen contractScreen) {
			contractScreen.refreshFromCache();
		} else if (client.screen instanceof QuestJournalScreen journalScreen) {
			journalScreen.refreshFromCache();
		}
	}

	public static void sendQuestAction(QuestActionPayload.Action action, ResourceLocation questId, int npcEntityId) {
		if (ClientPlayNetworking.canSend(QuestActionPayload.TYPE)) {
			ClientPlayNetworking.send(new QuestActionPayload(action, questId, npcEntityId));
		}
	}
}
