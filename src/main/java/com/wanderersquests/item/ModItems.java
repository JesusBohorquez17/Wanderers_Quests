package com.wanderersquests.item;

import com.wanderersquests.WanderersQuestsMod;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class ModItems {
	public static final ResourceKey<Item> QUEST_JOURNAL_KEY =
			ResourceKey.create(Registries.ITEM, WanderersQuestsMod.id("quest_journal"));

	public static final Item QUEST_JOURNAL = Registry.register(
			BuiltInRegistries.ITEM,
			QUEST_JOURNAL_KEY,
			new QuestJournalItem(createJournalProperties())
	);

	private ModItems() {
	}

	private static Item.Properties createJournalProperties() {
		Item.Properties props = new Item.Properties().stacksTo(1);
		//? if >=1.21.2 {
		/*props.setId(QUEST_JOURNAL_KEY);*/
		//?}
		return props;
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries ->
				entries.accept(QUEST_JOURNAL)
		);
	}
}
