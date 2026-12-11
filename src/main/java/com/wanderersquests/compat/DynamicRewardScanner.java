package com.wanderersquests.compat;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.config.ModConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
//? if >=1.21.4 {
/*import net.minecraft.world.item.equipment.Equippable;*/
//?} else {
import net.minecraft.world.item.ArmorItem;
//?}
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.GameMasterBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Scans BuiltInRegistries.ITEM for external mod rare weapons, armor pieces, complete 4-piece
 * armor sets, and useful rare relics for Village Chief SPECIAL contract rewards.
 */
public final class DynamicRewardScanner {
	private static final Set<String> EXCLUDED_NAMESPACES = Set.of(
			"minecraft",
			WanderersQuestsMod.MOD_ID
	);

	private static final List<String> TECHNICAL_NAME_TOKENS = List.of(
			"debug", "creative", "admin", "test", "dev", "placeholder", "icon", "dummy", "trophy", "key"
	);

	private static final List<String> ARMOR_SLOT_SUFFIXES = List.of(
			"_helmet", "_helm", "_hat", "_hood", "_crown", "_head",
			"_chestplate", "_chest", "_tunic", "_robe", "_cuirass", "_body",
			"_leggings", "_legs", "_greaves", "_pants", "_trousers",
			"_boots", "_feet", "_shoes", "_sabaton", "_sabatons"
	);

	private static volatile RewardPool cachedPool = RewardPool.empty();

	private DynamicRewardScanner() {
	}

	public enum RewardCategory {
		WEAPON,
		ARMOR_PIECE,
		RELIC
	}

	public record ExternalRewardCandidate(
			ResourceLocation itemId,
			String modId,
			Item item,
			RewardCategory category,
			Rarity rarity,
			double attackDamage,
			double armor,
			double armorToughness,
			EquipmentSlot armorSlot
	) {
	}

	public record ExternalArmorSet(
			String modId,
			String setKey,
			Item helmet,
			Item chestplate,
			Item leggings,
			Item boots,
			double totalArmor,
			Rarity highestRarity
	) {
		public List<Item> piecesInOrder() {
			return List.of(helmet, chestplate, leggings, boots);
		}
	}

	public record RewardPool(
			List<ExternalRewardCandidate> weapons,
			List<ExternalRewardCandidate> armorPieces,
			List<ExternalArmorSet> fullArmorSets,
			List<ExternalRewardCandidate> relics
	) {
		public static RewardPool empty() {
			return new RewardPool(List.of(), List.of(), List.of(), List.of());
		}

		public boolean hasSingleMasterCandidates() {
			return !weapons.isEmpty() || !armorPieces.isEmpty() || !relics.isEmpty();
		}

		public int totalSingleCandidates() {
			return weapons.size() + armorPieces.size() + relics.size();
		}
	}

	public static RewardPool getCachedPool() {
		return cachedPool;
	}

	public static void clearCache() {
		cachedPool = RewardPool.empty();
	}

	public static RewardPool scanAndCache(ModConfig config) {
		if (config == null || !config.enableDynamicRareRewards) {
			cachedPool = RewardPool.empty();
			return cachedPool;
		}

		Set<String> blacklistedMods = toLowerSet(config.compatBlacklistMods);
		Set<String> blacklistedItems = toLowerSet(config.chiefRewardBlacklist);
		Set<String> whitelistedItems = toLowerSet(config.chiefRewardWhitelist);
		double maxDamage = Math.max(1.0D, config.maxRewardAttackDamage);

		// Collect active creative tab items when populated (client/integrated server); skip cleanly if empty on dedicated server
		Set<Item> creativeTabItems = collectActiveCreativeTabItems();

		List<ExternalRewardCandidate> weapons = new ArrayList<>();
		List<ExternalRewardCandidate> armorPieces = new ArrayList<>();
		List<ExternalRewardCandidate> relics = new ArrayList<>();
		Map<String, EnumMap<EquipmentSlot, ExternalRewardCandidate>> armorSetBuckets = new LinkedHashMap<>();

		List<ResourceLocation> itemIds = new ArrayList<>(BuiltInRegistries.ITEM.keySet());
		itemIds.sort(Comparator.comparing(ResourceLocation::toString));

		for (ResourceLocation itemId : itemIds) {
			String namespace = itemId.getNamespace().toLowerCase(Locale.ROOT);
			if (EXCLUDED_NAMESPACES.contains(namespace) || blacklistedMods.contains(namespace)) {
				continue;
			}

			String idStr = itemId.toString().toLowerCase(Locale.ROOT);
			if (blacklistedItems.contains(idStr)) {
				continue;
			}

			Optional<Item> itemOpt = BuiltInRegistries.ITEM.getOptional(itemId);
			if (itemOpt.isEmpty() || itemOpt.get() == Items.AIR) {
				continue;
			}
			Item item = itemOpt.get();
			ItemStack defaultStack = item.getDefaultInstance();
			if (defaultStack.isEmpty()) {
				continue;
			}

			if (defaultStack.is(CompatTags.CHIEF_REWARD_BLACKLIST)) {
				continue;
			}

			boolean explicitlyWhitelisted = whitelistedItems.contains(idStr)
					|| defaultStack.is(CompatTags.CHIEF_RARE_REWARDS);

			// Safety & integrity filters
			if (item instanceof SpawnEggItem || item instanceof GameMasterBlockItem) {
				continue;
			}
			if (item instanceof BlockItem blockItem) {
				float destroyTime = blockItem.getBlock().defaultDestroyTime();
				if (destroyTime < 0.0F) {
					continue;
				}
			}
			if (!explicitlyWhitelisted) {
				if (containsAnyToken(itemId.getPath(), TECHNICAL_NAME_TOKENS)) {
					continue;
				}
				if (!creativeTabItems.isEmpty() && !creativeTabItems.contains(item)) {
					continue;
				}
			}

			Rarity rarity = defaultStack.getOrDefault(DataComponents.RARITY, Rarity.COMMON);
			boolean rareOrEpic = rarity == Rarity.RARE || rarity == Rarity.EPIC;

			double attackDamage = extractAttackDamage(defaultStack);
			double armor = extractArmor(defaultStack);
			double toughness = extractArmorToughness(defaultStack);
			EquipmentSlot armorSlot = detectArmorSlot(item, defaultStack);

			// Reject overpowered / anomalous weapons
			if (attackDamage > maxDamage) {
				continue;
			}

			boolean isWeaponTagged = defaultStack.is(CompatTags.SWORDS)
					|| defaultStack.is(CompatTags.AXES)
					|| defaultStack.is(CompatTags.COMMON_MELEE_WEAPONS)
					|| defaultStack.is(CompatTags.COMMON_RANGED_WEAPONS);
			boolean isArmorTagged = armorSlot != null || defaultStack.is(CompatTags.COMMON_ARMORS);

			if (armorSlot != null && (armor >= 4.0D || toughness >= 2.0D || rareOrEpic || explicitlyWhitelisted)) {
				ExternalRewardCandidate candidate = new ExternalRewardCandidate(
						itemId, namespace, item, RewardCategory.ARMOR_PIECE, rarity, attackDamage, armor, toughness, armorSlot
				);
				armorPieces.add(candidate);
				String setPrefix = extractArmorSetPrefix(itemId.getPath());
				if (!setPrefix.isEmpty()) {
					String setKey = namespace + ":" + setPrefix;
					armorSetBuckets
							.computeIfAbsent(setKey, k -> new EnumMap<>(EquipmentSlot.class))
							.putIfAbsent(armorSlot, candidate);
				}
			} else if ((isWeaponTagged && (attackDamage >= 7.5D || rareOrEpic || explicitlyWhitelisted))
					|| (!isArmorTagged && attackDamage >= 7.5D)) {
				weapons.add(new ExternalRewardCandidate(
						itemId, namespace, item, RewardCategory.WEAPON, rarity, attackDamage, armor, toughness, null
				));
			} else if (rareOrEpic || explicitlyWhitelisted) {
				relics.add(new ExternalRewardCandidate(
						itemId, namespace, item, RewardCategory.RELIC, rarity, attackDamage, armor, toughness, null
				));
			}
		}

		// Assemble complete 4-piece external armor sets (HEAD + CHEST + LEGS + FEET)
		List<ExternalArmorSet> fullArmorSets = new ArrayList<>();
		for (Map.Entry<String, EnumMap<EquipmentSlot, ExternalRewardCandidate>> entry : armorSetBuckets.entrySet()) {
			EnumMap<EquipmentSlot, ExternalRewardCandidate> slots = entry.getValue();
			ExternalRewardCandidate head = slots.get(EquipmentSlot.HEAD);
			ExternalRewardCandidate chest = slots.get(EquipmentSlot.CHEST);
			ExternalRewardCandidate legs = slots.get(EquipmentSlot.LEGS);
			ExternalRewardCandidate feet = slots.get(EquipmentSlot.FEET);
			if (head != null && chest != null && legs != null && feet != null) {
				double totalArmor = head.armor() + chest.armor() + legs.armor() + feet.armor();
				Rarity highest = maxRarity(head.rarity(), chest.rarity(), legs.rarity(), feet.rarity());
				fullArmorSets.add(new ExternalArmorSet(
						head.modId(),
						entry.getKey(),
						head.item(),
						chest.item(),
						legs.item(),
						feet.item(),
						totalArmor,
						highest
				));
			}
		}

		cachedPool = new RewardPool(
				List.copyOf(weapons),
				List.copyOf(armorPieces),
				List.copyOf(fullArmorSets),
				List.copyOf(relics)
		);

		WanderersQuestsMod.LOGGER.info(
				"DynamicRewardScanner ready: {} external weapons, {} armor pieces, {} complete 4-piece sets, {} relics.",
				weapons.size(), armorPieces.size(), fullArmorSets.size(), relics.size()
		);
		return cachedPool;
	}

	private static EquipmentSlot detectArmorSlot(Item item, ItemStack stack) {
		//? if >=1.21.4 {
		/*Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable != null) {
			EquipmentSlot slot = equippable.slot();
			if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
					|| slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET) {
				return slot;
			}
		}
		return null;*/
		//?} else {
		if (item instanceof ArmorItem armorItem) {
			EquipmentSlot slot = armorItem.getEquipmentSlot();
			if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
					|| slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET) {
				return slot;
			}
		}
		return null;
		//?}
	}

	private static String extractArmorSetPrefix(String path) {
		String lower = path.toLowerCase(Locale.ROOT);
		for (String suffix : ARMOR_SLOT_SUFFIXES) {
			if (lower.endsWith(suffix) && lower.length() > suffix.length()) {
				return lower.substring(0, lower.length() - suffix.length());
			}
		}
		return "";
	}

	private static double extractAttackDamage(ItemStack stack) {
		ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		double added = 0.0D;
		boolean found = false;
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)) {
				added += entry.modifier().amount();
				found = true;
			}
		}
		return found ? (1.0D + added) : 0.0D;
	}

	private static double extractArmor(ItemStack stack) {
		ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		double total = 0.0D;
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(Attributes.ARMOR)) {
				total += entry.modifier().amount();
			}
		}
		return total;
	}

	private static double extractArmorToughness(ItemStack stack) {
		ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		double total = 0.0D;
		for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) {
				total += entry.modifier().amount();
			}
		}
		return total;
	}

	private static Set<Item> collectActiveCreativeTabItems() {
		Set<Item> items = new HashSet<>();
		try {
			for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
				for (ItemStack display : tab.getDisplayItems()) {
					if (!display.isEmpty()) {
						items.add(display.getItem());
					}
				}
			}
		} catch (RuntimeException ignored) {
			// On dedicated servers creative tab display caches are not populated; skip gracefully
			return Set.of();
		}
		return items;
	}

	private static Rarity maxRarity(Rarity... rarities) {
		Rarity best = Rarity.COMMON;
		for (Rarity r : rarities) {
			if (r != null && r.ordinal() > best.ordinal()) {
				best = r;
			}
		}
		return best;
	}

	private static boolean containsAnyToken(String path, List<String> tokens) {
		String lower = path.toLowerCase(Locale.ROOT);
		for (String token : tokens) {
			if (lower.contains(token)) {
				return true;
			}
		}
		return false;
	}

	private static Set<String> toLowerSet(List<String> values) {
		Set<String> set = new HashSet<>();
		if (values != null) {
			for (String v : values) {
				if (v != null && !v.isBlank()) {
					set.add(v.trim().toLowerCase(Locale.ROOT));
				}
			}
		}
		return set;
	}
}
