package com.wanderersquests;

import com.wanderersquests.command.QuestCommands;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.item.ModItems;
import com.wanderersquests.network.ModNetworking;
import com.wanderersquests.progression.QuestAttachments;
import com.wanderersquests.progression.QuestEventListeners;
import com.wanderersquests.quest.QuestManager;
import com.wanderersquests.world.ModStructures;
import com.wanderersquests.world.VillageChiefSpawner;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WanderersQuestsMod implements ModInitializer {
	public static final String MOD_ID = "wanderers_quests";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModConfig.load();
		QuestAttachments.register();
		ModEntities.register();
		ModItems.register();
		ModStructures.register();
		QuestManager.register();
		ModNetworking.register();
		QuestEventListeners.register();
		VillageChiefSpawner.register();
		QuestCommands.register();
		LOGGER.info("Wanderer's Quests ({}) initialized.", MOD_ID);
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
