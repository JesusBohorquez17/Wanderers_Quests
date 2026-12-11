package com.wanderersquests.compat;

import com.wanderersquests.config.ModConfig;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.SpecialDifficultyTier;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Deterministically rolls God-Roll Weapons, Complete 4-Piece Enchanted Armor Sets, and
 * generous Secondary Loot bundles for Village Chief SPECIAL contracts.
 */
public final class DynamicRewardRoller {
	public record RolledSpecialReward(
			List<ItemStack> stacks,
			boolean fullArmorSet
	) {
	}

	private DynamicRewardRoller() {
	}

	public static RolledSpecialReward rollSpecialReward(
			SpecialDifficultyTier tier,
			ObjectiveType objectiveType,
			RandomSource random,
			@Nullable RegistryAccess registryAccess,
			ModConfig config
	) {
		List<ItemStack> stacks = new ArrayList<>();
		Registry<Enchantment> enchRegistry = resolveEnchantmentRegistry(registryAccess);
		DynamicRewardScanner.RewardPool externalPool = DynamicRewardScanner.getCachedPool();

		boolean guaranteeFullSet = (tier == SpecialDifficultyTier.TIER_III && objectiveType == ObjectiveType.KILL_BOSS);
		boolean rollFullSet = guaranteeFullSet
				|| (tier.getLevel() >= 2 && random.nextDouble() < config.chiefFullArmorSetChance);

		// Layer 1: Elite Main Reward (Full 4-Piece Enchanted Armor Set OR God-Roll Master Weapon/Piece)
		boolean rolledFullArmorSet = false;
		if (rollFullSet) {
			for (ItemStack piece : rollFullArmorSet(random, enchRegistry, externalPool, config)) {
				addSplitStacks(stacks, piece);
			}
			rolledFullArmorSet = true;
		} else {
			ItemStack masterPiece = rollMasterGodRollPiece(tier, random, enchRegistry, externalPool, config);
			addSplitStacks(stacks, masterPiece);
		}

		// Layer 2: Generous Secondary Loot (2 to 3 bundles scaled by Tier)
		int secondaryBundles = (tier == SpecialDifficultyTier.TIER_III) ? 3 : (2 + (tier == SpecialDifficultyTier.TIER_II && random.nextBoolean() ? 1 : 0));
		for (ItemStack sec : rollSecondaryLoot(tier, secondaryBundles, random, enchRegistry)) {
			addSplitStacks(stacks, sec);
		}

		return new RolledSpecialReward(List.copyOf(stacks), rolledFullArmorSet);
	}

	/**
	 * Guarantees no ItemStack ever exceeds its item's maxStackSize (e.g. 2 Totems of Undying
	 * become 2 independent ItemStacks of count 1 for clean network serialization, UI rendering, and inventory delivery).
	 */
	private static void addSplitStacks(List<ItemStack> out, ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		int maxStack = Math.max(1, stack.getMaxStackSize());
		int remaining = stack.getCount();
		while (remaining > 0) {
			int partCount = Math.min(remaining, maxStack);
			ItemStack copy = stack.copy();
			copy.setCount(partCount);
			out.add(copy);
			remaining -= partCount;
		}
	}

	private static List<ItemStack> rollFullArmorSet(
			RandomSource random,
			@Nullable Registry<Enchantment> enchRegistry,
			DynamicRewardScanner.RewardPool externalPool,
			ModConfig config
	) {
		boolean useExternalSet = config.enableDynamicRareRewards
				&& !externalPool.fullArmorSets().isEmpty()
				&& random.nextDouble() < config.chiefModdedRewardChance;

		ItemStack helmet;
		ItemStack chestplate;
		ItemStack leggings;
		ItemStack boots;

		if (useExternalSet) {
			List<DynamicRewardScanner.ExternalArmorSet> sets = externalPool.fullArmorSets();
			DynamicRewardScanner.ExternalArmorSet chosen = sets.get(random.nextInt(sets.size()));
			helmet = new ItemStack(chosen.helmet());
			chestplate = new ItemStack(chosen.chestplate());
			leggings = new ItemStack(chosen.leggings());
			boots = new ItemStack(chosen.boots());
		} else {
			helmet = new ItemStack(Items.NETHERITE_HELMET);
			chestplate = new ItemStack(Items.NETHERITE_CHESTPLATE);
			leggings = new ItemStack(Items.NETHERITE_LEGGINGS);
			boots = new ItemStack(Items.NETHERITE_BOOTS);
		}

		enchantArmorPiece(helmet, EquipmentSlot.HEAD, enchRegistry);
		enchantArmorPiece(chestplate, EquipmentSlot.CHEST, enchRegistry);
		enchantArmorPiece(leggings, EquipmentSlot.LEGS, enchRegistry);
		enchantArmorPiece(boots, EquipmentSlot.FEET, enchRegistry);

		return List.of(helmet, chestplate, leggings, boots);
	}

	private static ItemStack rollMasterGodRollPiece(
			SpecialDifficultyTier tier,
			RandomSource random,
			@Nullable Registry<Enchantment> enchRegistry,
			DynamicRewardScanner.RewardPool externalPool,
			ModConfig config
	) {
		boolean useExternal = config.enableDynamicRareRewards
				&& externalPool.hasSingleMasterCandidates()
				&& random.nextDouble() < config.chiefModdedRewardChance;

		if (useExternal) {
			List<DynamicRewardScanner.ExternalRewardCandidate> candidates = new ArrayList<>();
			candidates.addAll(externalPool.weapons());
			candidates.addAll(externalPool.armorPieces());
			if (candidates.isEmpty()) {
				candidates.addAll(externalPool.relics());
			}
			if (!candidates.isEmpty()) {
				DynamicRewardScanner.ExternalRewardCandidate chosen = candidates.get(random.nextInt(candidates.size()));
				ItemStack stack = new ItemStack(chosen.item());
				if (chosen.category() == DynamicRewardScanner.RewardCategory.ARMOR_PIECE && chosen.armorSlot() != null) {
					enchantArmorPiece(stack, chosen.armorSlot(), enchRegistry);
				} else if (chosen.category() == DynamicRewardScanner.RewardCategory.WEAPON) {
					enchantExternalWeapon(stack, random, enchRegistry);
				}
				return stack;
			}
		}

		// Vanilla Elite Pool (Netherite Sword, Netherite Axe, Mace, Trident, Bow, Crossbow, Netherite Pickaxe, Elytra, Heavy Core)
		List<Item> vanillaPool = new ArrayList<>(List.of(
				Items.NETHERITE_SWORD,
				Items.NETHERITE_AXE,
				Items.MACE,
				Items.TRIDENT,
				Items.BOW,
				Items.CROSSBOW,
				Items.NETHERITE_PICKAXE,
				Items.HEAVY_CORE
		));
		if (tier == SpecialDifficultyTier.TIER_III) {
			vanillaPool.add(Items.ELYTRA);
		}

		Item chosenItem = vanillaPool.get(random.nextInt(vanillaPool.size()));
		ItemStack stack = new ItemStack(chosenItem);
		enchantVanillaMasterItem(stack, random, enchRegistry);
		return stack;
	}

	private static void enchantArmorPiece(ItemStack stack, EquipmentSlot slot, @Nullable Registry<Enchantment> enchRegistry) {
		if (enchRegistry == null || stack.isEmpty()) {
			return;
		}
		applySafeEnchantment(stack, enchRegistry, Enchantments.PROTECTION, 4);
		applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
		applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);

		switch (slot) {
			case HEAD -> {
				applySafeEnchantment(stack, enchRegistry, Enchantments.RESPIRATION, 3);
				applySafeEnchantment(stack, enchRegistry, Enchantments.AQUA_AFFINITY, 1);
			}
			case LEGS -> applySafeEnchantment(stack, enchRegistry, Enchantments.SWIFT_SNEAK, 3);
			case FEET -> {
				applySafeEnchantment(stack, enchRegistry, Enchantments.FEATHER_FALLING, 4);
				applySafeEnchantment(stack, enchRegistry, Enchantments.DEPTH_STRIDER, 3);
				applySafeEnchantment(stack, enchRegistry, Enchantments.SOUL_SPEED, 3);
			}
			default -> {
			}
		}
	}

	private static void enchantVanillaMasterItem(ItemStack stack, RandomSource random, @Nullable Registry<Enchantment> enchRegistry) {
		if (enchRegistry == null || stack.isEmpty()) {
			return;
		}
		Item item = stack.getItem();
		if (item == Items.NETHERITE_SWORD) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.SHARPNESS, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.LOOTING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.FIRE_ASPECT, 2);
			applySafeEnchantment(stack, enchRegistry, Enchantments.SWEEPING_EDGE, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else if (item == Items.NETHERITE_AXE) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.SHARPNESS, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.EFFICIENCY, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else if (item == Items.MACE) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.DENSITY, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.WIND_BURST, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else if (item == Items.TRIDENT) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.IMPALING, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.LOYALTY, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.CHANNELING, 1);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else if (item == Items.BOW) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.POWER, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.FLAME, 1);
			applySafeEnchantment(stack, enchRegistry, Enchantments.PUNCH, 2);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			if (random.nextBoolean()) {
				applySafeEnchantment(stack, enchRegistry, Enchantments.INFINITY, 1);
			} else {
				applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
			}
		} else if (item == Items.CROSSBOW) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.QUICK_CHARGE, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MULTISHOT, 1);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else if (item == Items.NETHERITE_PICKAXE) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.EFFICIENCY, 5);
			applySafeEnchantment(stack, enchRegistry, Enchantments.FORTUNE, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else if (item == Items.ELYTRA) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		}
	}

	private static void enchantExternalWeapon(ItemStack stack, RandomSource random, @Nullable Registry<Enchantment> enchRegistry) {
		if (enchRegistry == null || stack.isEmpty()) {
			return;
		}
		// Safely apply only compatible max-level combat enchantments so modded weapons never break
		applySafeEnchantment(stack, enchRegistry, Enchantments.SHARPNESS, 5);
		applySafeEnchantment(stack, enchRegistry, Enchantments.LOOTING, 3);
		applySafeEnchantment(stack, enchRegistry, Enchantments.FIRE_ASPECT, 2);
		applySafeEnchantment(stack, enchRegistry, Enchantments.SWEEPING_EDGE, 3);
		applySafeEnchantment(stack, enchRegistry, Enchantments.POWER, 5);
		applySafeEnchantment(stack, enchRegistry, Enchantments.FLAME, 1);
		applySafeEnchantment(stack, enchRegistry, Enchantments.PUNCH, 2);
		applySafeEnchantment(stack, enchRegistry, Enchantments.QUICK_CHARGE, 3);
		applySafeEnchantment(stack, enchRegistry, Enchantments.UNBREAKING, 3);
		if (random.nextBoolean()) {
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		} else {
			applySafeEnchantment(stack, enchRegistry, Enchantments.INFINITY, 1);
			applySafeEnchantment(stack, enchRegistry, Enchantments.MENDING, 1);
		}
	}

	private static List<ItemStack> rollSecondaryLoot(
			SpecialDifficultyTier tier,
			int bundleCount,
			RandomSource random,
			@Nullable Registry<Enchantment> enchRegistry
	) {
		List<Integer> availableBuckets = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6, 7, 8));
		List<ItemStack> result = new ArrayList<>(bundleCount);
		int tierScale = tier.getLevel();

		for (int i = 0; i < bundleCount && !availableBuckets.isEmpty(); i++) {
			int bucket = availableBuckets.remove(random.nextInt(availableBuckets.size()));
			ItemStack stack = switch (bucket) {
				case 0 -> new ItemStack(Items.NETHERITE_INGOT, Math.min(5, 1 + tierScale + random.nextInt(2)));
				case 1 -> new ItemStack(Items.NETHERITE_SCRAP, Math.min(8, 3 + tierScale + random.nextInt(3)));
				case 2 -> new ItemStack(Items.DIAMOND_BLOCK, Math.min(3, Math.max(1, tierScale - 1 + random.nextInt(2))));
				case 3 -> new ItemStack(Items.EMERALD_BLOCK, Math.min(10, 3 + tierScale * 2 + random.nextInt(2)));
				case 4 -> new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, Math.min(3, Math.max(1, tierScale - 1 + random.nextInt(2))));
				case 5 -> {
					// Add 1 or 2 separate Totem stacks (maxStackSize == 1)
					result.add(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
					if (tierScale >= 3) {
						result.add(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
					}
					yield ItemStack.EMPTY;
				}
				case 6 -> {
					Item[] templates = {
							Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,
							Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE,
							Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE
					};
					yield new ItemStack(templates[random.nextInt(templates.length)], 1);
				}
				case 7 -> new ItemStack(Items.EXPERIENCE_BOTTLE, Math.min(64, 24 + tierScale * 12 + random.nextInt(9)));
				default -> createMaxLevelEnchantedBook(random, enchRegistry);
			};
			if (!stack.isEmpty()) {
				result.add(stack);
			}
		}

		return result;
	}

	private static ItemStack createMaxLevelEnchantedBook(RandomSource random, @Nullable Registry<Enchantment> enchRegistry) {
		if (enchRegistry == null) {
			return new ItemStack(Items.DIAMOND_BLOCK, 1);
		}
		@SuppressWarnings("unchecked")
		ResourceKey<Enchantment>[] keys = new ResourceKey[]{
				Enchantments.MENDING,
				Enchantments.SHARPNESS,
				Enchantments.PROTECTION,
				Enchantments.FORTUNE,
				Enchantments.LOOTING,
				Enchantments.EFFICIENCY
		};
		int[] levels = {1, 5, 4, 3, 3, 5};
		int pick = random.nextInt(keys.length);
		Optional<Holder.Reference<Enchantment>> holderOpt = getEnchantmentHolder(enchRegistry, keys[pick]);
		if (holderOpt.isEmpty()) {
			return new ItemStack(Items.DIAMOND_BLOCK, 1);
		}
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		mutable.set(holderOpt.get(), levels[pick]);
		book.set(DataComponents.STORED_ENCHANTMENTS, mutable.toImmutable());
		return book;
	}

	private static void applySafeEnchantment(
			ItemStack stack,
			Registry<Enchantment> enchRegistry,
			ResourceKey<Enchantment> key,
			int level
	) {
		Optional<Holder.Reference<Enchantment>> holderOpt = getEnchantmentHolder(enchRegistry, key);
		if (holderOpt.isEmpty()) {
			return;
		}
		Holder<Enchantment> holder = holderOpt.get();
		if (!holder.value().canEnchant(stack)) {
			return;
		}
		ItemEnchantments existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		for (Holder<Enchantment> present : existing.keySet()) {
			if (present.equals(holder) || !Enchantment.areCompatible(present, holder)) {
				return;
			}
		}
		stack.enchant(holder, level);
	}

	private static @Nullable Registry<Enchantment> resolveEnchantmentRegistry(@Nullable RegistryAccess access) {
		if (access == null) {
			return null;
		}
		//? if >=1.21.2 {
		/*return access.lookup(Registries.ENCHANTMENT).orElse(null);*/
		//?} else {
		return access.registry(Registries.ENCHANTMENT).orElse(null);
		//?}
	}

	private static Optional<Holder.Reference<Enchantment>> getEnchantmentHolder(
			Registry<Enchantment> registry,
			ResourceKey<Enchantment> key
	) {
		//? if >=1.21.2 {
		/*return registry.get(key);*/
		//?} else {
		return registry.getHolder(key);
		//?}
	}
}
