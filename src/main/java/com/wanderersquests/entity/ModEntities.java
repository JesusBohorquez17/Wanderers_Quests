package com.wanderersquests.entity;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.network.ModNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final ResourceKey<EntityType<?>> GUILD_NPC_KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, WanderersQuestsMod.id("guild_npc"));

	public static final EntityType<GuildNpcEntity> GUILD_NPC = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			GUILD_NPC_KEY,
			EntityType.Builder.<GuildNpcEntity>of(GuildNpcEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.95F)
					.clientTrackingRange(10)
					//? if >=1.21.2 {
					/*.build(GUILD_NPC_KEY)*/
					//?} else {
					.build(null)
					//?}
	);

	private ModEntities() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(GUILD_NPC, GuildNpcEntity.createAttributes());
		ModNetworking.setValidGuildNpcPredicate(entity -> entity instanceof GuildNpcEntity);
		ModNetworking.setNpcArchetypeResolver(entity ->
				entity instanceof GuildNpcEntity npc ? npc.getArchetype().getId() : NpcArchetype.EXPLORER.getId()
		);
	}
}
