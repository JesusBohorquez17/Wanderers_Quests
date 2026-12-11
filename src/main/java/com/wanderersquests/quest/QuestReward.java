package com.wanderersquests.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wanderersquests.WanderersQuestsMod;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record QuestReward(
		int xp,
		int reputation,
		List<RewardItem> items,
		Optional<ResourceLocation> lootTable,
		List<ItemStack> customStacks,
		boolean fullArmorSetReward
) {
	public QuestReward(int xp, int reputation, List<RewardItem> items, Optional<ResourceLocation> lootTable) {
		this(xp, reputation, items, lootTable, List.of(), false);
	}

	public QuestReward {
		items = items == null ? List.of() : List.copyOf(items);
		lootTable = lootTable == null ? Optional.empty() : lootTable;
		if (customStacks == null || customStacks.isEmpty()) {
			customStacks = List.of();
		} else {
			List<ItemStack> copies = new ArrayList<>(customStacks.size());
			for (ItemStack stack : customStacks) {
				if (stack != null && !stack.isEmpty()) {
					copies.add(stack.copy());
				}
			}
			customStacks = List.copyOf(copies);
		}
	}

	public static final Codec<QuestReward> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.intRange(0, 1_000_000).optionalFieldOf("xp", 0).forGetter(QuestReward::xp),
			Codec.intRange(0, 1_000_000).optionalFieldOf("reputation", 0).forGetter(QuestReward::reputation),
			RewardItem.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(QuestReward::items),
			ResourceLocation.CODEC.optionalFieldOf("loot_table").forGetter(QuestReward::lootTable)
	).apply(instance, QuestReward::new));

	public record RewardItem(
			ResourceLocation id,
			int count,
			Optional<ResourceLocation> potion
	) {
		public RewardItem(ResourceLocation id, int count) {
			this(id, count, Optional.empty());
		}

		public RewardItem {
			potion = potion == null ? Optional.empty() : potion;
		}

		public static final Codec<RewardItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ResourceLocation.CODEC.fieldOf("id").forGetter(RewardItem::id),
				Codec.intRange(1, 6400).fieldOf("count").forGetter(RewardItem::count),
				ResourceLocation.CODEC.optionalFieldOf("potion").forGetter(RewardItem::potion)
		).apply(instance, RewardItem::new));

		public List<ItemStack> createItemStacks() {
			Optional<Item> optionalItem = BuiltInRegistries.ITEM.getOptional(id);
			if (optionalItem.isEmpty() || optionalItem.get() == Items.AIR) {
				WanderersQuestsMod.LOGGER.warn("Reward item '{}' does not exist in ITEM registry; skipping.", id);
				return List.of();
			}

			Item item = optionalItem.get();
			ItemStack template = new ItemStack(item);

			if (potion.isPresent()) {
				//? if >=1.21.2 {
				/*Optional<Holder.Reference<Potion>> potionHolder = BuiltInRegistries.POTION.get(potion.get());*/
				//?} else {
				Optional<Holder.Reference<Potion>> potionHolder = BuiltInRegistries.POTION.getHolder(potion.get());
				//?}
				if (potionHolder.isPresent()) {
					template = PotionContents.createItemStack(item, potionHolder.get());
				} else {
					WanderersQuestsMod.LOGGER.warn("Reward potion '{}' does not exist in POTION registry.", potion.get());
				}
			}

			int maxStack = Math.max(1, template.getMaxStackSize());
			int remaining = count;
			List<ItemStack> stacks = new ArrayList<>();
			while (remaining > 0) {
				int stackCount = Math.min(remaining, maxStack);
				ItemStack copy = template.copy();
				copy.setCount(stackCount);
				stacks.add(copy);
				remaining -= stackCount;
			}
			return stacks;
		}
	}
}
