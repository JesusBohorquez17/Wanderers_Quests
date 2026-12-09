package com.wanderersquests.compat;

import com.wanderersquests.WanderersQuestsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;

public final class CompatTags {
	public static final TagKey<EntityType<?>> COMPAT_BOSSES =
			TagKey.create(Registries.ENTITY_TYPE, WanderersQuestsMod.id("compat_bosses"));
	public static final TagKey<EntityType<?>> COMPAT_BLACKLIST =
			TagKey.create(Registries.ENTITY_TYPE, WanderersQuestsMod.id("compat_blacklist"));
	public static final TagKey<EntityType<?>> COMMON_BOSSES =
			TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
	public static final TagKey<EntityType<?>> FABRIC_BOSSES =
			TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("fabric", "bosses"));

	public static final TagKey<Biome> IS_OVERWORLD_MINECRAFT = BiomeTags.IS_OVERWORLD;
	public static final TagKey<Biome> IS_NETHER_MINECRAFT = BiomeTags.IS_NETHER;
	public static final TagKey<Biome> IS_END_MINECRAFT = BiomeTags.IS_END;

	public static final TagKey<Biome> IS_OVERWORLD_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_overworld"));
	public static final TagKey<Biome> IS_NETHER_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_nether"));
	public static final TagKey<Biome> IS_END_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_end"));
	public static final TagKey<Biome> IS_CAVE_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_cave"));
	public static final TagKey<Biome> IS_MUSHROOM_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_mushroom"));
	public static final TagKey<Biome> IS_MAGICAL_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_magical"));
	public static final TagKey<Biome> IS_UNDERGROUND_C =
			TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_underground"));

	private CompatTags() {
	}

	public static boolean isBossEntity(EntityType<?> entityType) {
		return entityType.is(COMPAT_BOSSES)
				|| entityType.is(COMMON_BOSSES)
				|| entityType.is(FABRIC_BOSSES);
	}

	public static boolean isBlacklistedEntity(EntityType<?> entityType) {
		return entityType.is(COMPAT_BLACKLIST);
	}
}
