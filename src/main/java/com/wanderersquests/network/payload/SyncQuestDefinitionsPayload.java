package com.wanderersquests.network.payload;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import com.wanderersquests.quest.QuestRarity;
import com.wanderersquests.quest.QuestReward;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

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

			List<ItemStack> customStacks = rewards.customStacks();
			RegistryAccess targetRegistry = buf.registryAccess();
			List<ItemStack> sanitizedStacks = new ArrayList<>(customStacks.size());
			for (ItemStack customStack : customStacks) {
				ItemStack clean = sanitizeStackForNetwork(customStack, targetRegistry);
				if (!clean.isEmpty()) {
					sanitizedStacks.add(clean);
				}
			}
			buf.writeVarInt(sanitizedStacks.size());
			for (ItemStack cleanStack : sanitizedStacks) {
				ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, cleanStack);
			}
			buf.writeBoolean(rewards.fullArmorSetReward());

			buf.writeBoolean(def.sourceModId().isPresent());
			def.sourceModId().ifPresent(buf::writeUtf);
			buf.writeBoolean(def.dynamicTitleArg().isPresent());
			def.dynamicTitleArg().ifPresent(buf::writeUtf);
			buf.writeVarInt(def.specialTier());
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

			int customStackCount = Math.min(MAX_ITEMS, Math.max(0, buf.readVarInt()));
			List<ItemStack> customStacks = new ArrayList<>(customStackCount);
			for (int j = 0; j < customStackCount; j++) {
				ItemStack decodedStack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
				if (!decodedStack.isEmpty()) {
					customStacks.add(decodedStack);
				}
			}
			boolean fullArmorSetReward = buf.readBoolean();

			Optional<String> sourceModId = buf.readBoolean()
					? Optional.of(buf.readUtf())
					: Optional.empty();
			Optional<String> dynamicTitleArg = buf.readBoolean()
					? Optional.of(buf.readUtf())
					: Optional.empty();
			int specialTier = buf.readVarInt();

			defs.add(new QuestDefinition(
					id,
					rarity,
					minRank,
					archetype,
					titleKey,
					descriptionKey,
					objectives,
					new QuestReward(xp, reputation, items, lootTable, customStacks, fullArmorSetReward),
					sourceModId,
					dynamicTitleArg,
					specialTier
			));
		}

		return new SyncQuestDefinitionsPayload(defs);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/**
	 * Defensively re-resolves dynamic Enchantment Holders against the active RegistryFriendlyByteBuf
	 * RegistryAccess and clamps stack count to [1, maxStackSize] so stale Holders can never throw
	 * IllegalArgumentException / EncoderException during network serialization.
	 */
	private static ItemStack sanitizeStackForNetwork(ItemStack rawStack, RegistryAccess targetRegistry) {
		if (rawStack == null || rawStack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack clean = rawStack.copy();
		int maxStack = Math.max(1, clean.getMaxStackSize());
		if (clean.getCount() < 1) {
			clean.setCount(1);
		} else if (clean.getCount() > maxStack) {
			clean.setCount(maxStack);
		}

		if (targetRegistry == null) {
			return clean;
		}

		//? if >=1.21.2 {
		/*Optional<Registry<Enchantment>> enchRegistryOpt = targetRegistry.lookup(Registries.ENCHANTMENT);*/
		//?} else {
		Optional<Registry<Enchantment>> enchRegistryOpt = targetRegistry.registry(Registries.ENCHANTMENT);
		//?}
		if (enchRegistryOpt.isEmpty()) {
			return clean;
		}
		Registry<Enchantment> enchRegistry = enchRegistryOpt.get();

		if (clean.has(DataComponents.ENCHANTMENTS)) {
			ItemEnchantments oldEnch = clean.get(DataComponents.ENCHANTMENTS);
			clean.set(DataComponents.ENCHANTMENTS, rebindEnchantments(oldEnch, enchRegistry));
		}
		if (clean.has(DataComponents.STORED_ENCHANTMENTS)) {
			ItemEnchantments oldStored = clean.get(DataComponents.STORED_ENCHANTMENTS);
			clean.set(DataComponents.STORED_ENCHANTMENTS, rebindEnchantments(oldStored, enchRegistry));
		}
		return clean;
	}

	private static ItemEnchantments rebindEnchantments(ItemEnchantments source, Registry<Enchantment> targetRegistry) {
		if (source == null || source.isEmpty()) {
			return ItemEnchantments.EMPTY;
		}
		ItemEnchantments.Mutable rebound = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (Holder<Enchantment> oldHolder : source.keySet()) {
			int level = source.getLevel(oldHolder);
			if (level <= 0) {
				continue;
			}
			Optional<ResourceKey<Enchantment>> keyOpt = oldHolder.unwrapKey();
			if (keyOpt.isEmpty()) {
				continue;
			}
			//? if >=1.21.2 {
			/*Optional<Holder.Reference<Enchantment>> liveHolder = targetRegistry.get(keyOpt.get());*/
			//?} else {
			Optional<Holder.Reference<Enchantment>> liveHolder = targetRegistry.getHolder(keyOpt.get());
			//?}
			liveHolder.ifPresent(holder -> rebound.set(holder, level));
		}
		return rebound.toImmutable();
	}
}
