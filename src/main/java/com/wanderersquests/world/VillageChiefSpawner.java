package com.wanderersquests.world;

import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.BiomeClimate;
import com.wanderersquests.entity.GuildNpcEntity;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.entity.NpcArchetype;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
//? if >=1.21.2 {
/*import net.minecraft.world.entity.EntitySpawnReason;*/
//?}
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class VillageChiefSpawner {
	private static final int CHECK_INTERVAL_TICKS = 80;
	private static final int BELL_SEARCH_RADIUS_XZ = 24;
	private static final int BELL_SEARCH_RADIUS_Y = 12;
	private static final int MAX_UNLOADED_RETRIES = 3;

	private static final Map<Long, Integer> UNLOADED_RETRY_COUNTS = new HashMap<>();

	private VillageChiefSpawner() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(VillageChiefSpawner::onEndServerTick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> UNLOADED_RETRY_COUNTS.clear());
	}

	private static void onEndServerTick(MinecraftServer server) {
		if ((server.getTickCount() % CHECK_INTERVAL_TICKS) != 0) {
			return;
		}
		ModConfig config = ModConfig.get();
		if (!config.enableVillageChief || config.villageChiefSpawnChance <= 0.0D) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive()) {
				continue;
			}
			ServerLevel level = player.serverLevel();
			if (level.dimension() != Level.OVERWORLD) {
				continue;
			}
			checkPlayerVillage(level, player.blockPosition(), config);
		}
	}

	private static void checkPlayerVillage(ServerLevel level, BlockPos playerPos, ModConfig config) {
		StructureManager structureManager = level.structureManager();
		Map<Structure, LongSet> structuresAtPos = structureManager.getAllStructuresAt(playerPos);
		if (structuresAtPos.isEmpty()) {
			return;
		}

		//? if >=1.21.2 {
		/*Registry<Structure> structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);*/
		//?} else {
		Registry<Structure> structureRegistry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		//?}

		VillageChiefSavedData savedData = VillageChiefSavedData.get(level);

		for (Structure structure : structuresAtPos.keySet()) {
			if (!structureRegistry.wrapAsHolder(structure).is(StructureTags.VILLAGE)) {
				continue;
			}

			StructureStart start = structureManager.getStructureAt(playerPos, structure);
			if (start == null || !start.isValid()) {
				continue;
			}

			ChunkPos villageOrigin = start.getChunkPos();
			long villageKey = villageOrigin.toLong();
			boolean isPendingRetry = savedData.isPendingChiefHall(villageOrigin);

			if (!isPendingRetry) {
				if (!savedData.tryMarkEvaluated(villageOrigin)) {
					// Already evaluated in the lifetime of this world -> skip permanently
					continue;
				}
				double roll = level.getRandom().nextDouble();
				if (roll >= config.villageChiefSpawnChance) {
					continue;
				}
			}

			BlockPos center = start.getBoundingBox().getCenter();
			if (config.enableVillageChiefHall) {
				ChiefHallSiteFinder.SiteSearchResult search = ChiefHallSiteFinder.findSite(level, center);
				if (search.site().isPresent()) {
					ChiefHallSiteFinder.HallSite chosen = search.site().get();
					BiomeClimate climate = config.enableBiomeAdaptation
							? BiomeClimate.fromBiome(level.getBiome(chosen.origin()))
							: BiomeClimate.TEMPERATE;
					if (VillageChiefHallBuilder.buildHall(level, chosen.origin(), chosen.facing(), climate, true, false)) {
						savedData.clearPendingChiefHall(villageOrigin);
						UNLOADED_RETRY_COUNTS.remove(villageKey);
						WanderersQuestsMod.LOGGER.info(
								"Built Village Chief's Hall ({}, pass={}, score={}) in village origin {} at {} facing {}.",
								climate.getId(),
								chosen.permissivePass() ? "permissive" : "ideal",
								String.format(java.util.Locale.ROOT, "%.1f", chosen.score()),
								villageOrigin,
								chosen.origin().toShortString(),
								chosen.facing().getName()
						);
						continue;
					}
				}

				if (search.mostlyUnloaded()) {
					int attempts = UNLOADED_RETRY_COUNTS.getOrDefault(villageKey, 0) + 1;
					if (attempts < MAX_UNLOADED_RETRIES) {
						UNLOADED_RETRY_COUNTS.put(villageKey, attempts);
						savedData.markPendingChiefHall(villageOrigin);
						WanderersQuestsMod.LOGGER.debug(
								"Deferred Village Chief's Hall for village {} ({}/{} candidates in unloaded chunks; retry {}/{}).",
								villageOrigin,
								search.unloadedCandidates(),
								search.totalCandidates(),
								attempts,
								MAX_UNLOADED_RETRIES
						);
						continue;
					}
					WanderersQuestsMod.LOGGER.debug(
							"Village Chief's Hall retries exhausted ({}/{}) for village {} ({}/{} unloaded); falling back to plaza spawn.",
							attempts,
							MAX_UNLOADED_RETRIES,
							villageOrigin,
							search.unloadedCandidates(),
							search.totalCandidates()
					);
				} else {
					WanderersQuestsMod.LOGGER.debug(
							"No valid non-overlapping terrain found for Village Chief's Hall near village {} (center {}, {}/{} unloaded); falling back to plaza spawn.",
							villageOrigin,
							center.toShortString(),
							search.unloadedCandidates(),
							search.totalCandidates()
					);
				}
				savedData.clearPendingChiefHall(villageOrigin);
				UNLOADED_RETRY_COUNTS.remove(villageKey);
			} else if (isPendingRetry) {
				savedData.clearPendingChiefHall(villageOrigin);
				UNLOADED_RETRY_COUNTS.remove(villageKey);
			}

			BlockPos spawnPos = findSafeVillageSpawnPos(level, center, playerPos);
			spawnVillageChief(level, spawnPos, villageOrigin);
		}
	}

	private static BlockPos findSafeVillageSpawnPos(ServerLevel level, BlockPos villageCenter, BlockPos fallbackPos) {
		BlockPos anchor = findNearbyBell(level, villageCenter);
		if (anchor == null) {
			anchor = findNearbyBell(level, fallbackPos);
		}
		if (anchor == null) {
			anchor = villageCenter;
		}

		// Try safe offsets around the bell / village center
		int[] offsets = {0, 1, -1, 2, -2, 3, -3, 4, -4};
		for (int dx : offsets) {
			for (int dz : offsets) {
				int x = anchor.getX() + dx;
				int z = anchor.getZ() + dz;
				if (!level.hasChunkAt(new BlockPos(x, anchor.getY(), z))) {
					continue;
				}
				int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos candidate = new BlockPos(x, surfaceY, z);
				if (isStandable(level, candidate)) {
					return candidate;
				}
			}
		}

		int fallbackY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fallbackPos.getX(), fallbackPos.getZ());
		return new BlockPos(fallbackPos.getX(), fallbackY, fallbackPos.getZ());
	}

	private static BlockPos findNearbyBell(ServerLevel level, BlockPos center) {
		int centerSurfaceY = level.hasChunkAt(center)
				? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ())
				: center.getY();

		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -BELL_SEARCH_RADIUS_XZ; dx <= BELL_SEARCH_RADIUS_XZ; dx++) {
			for (int dz = -BELL_SEARCH_RADIUS_XZ; dz <= BELL_SEARCH_RADIUS_XZ; dz++) {
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				if (!level.hasChunkAt(cursor.set(x, centerSurfaceY, z))) {
					continue;
				}
				for (int dy = -BELL_SEARCH_RADIUS_Y; dy <= BELL_SEARCH_RADIUS_Y; dy++) {
					cursor.set(x, centerSurfaceY + dy, z);
					if (level.getBlockState(cursor).is(Blocks.BELL)) {
						return cursor.immutable();
					}
				}
			}
		}
		return null;
	}

	private static boolean isStandable(ServerLevel level, BlockPos pos) {
		BlockPos belowPos = pos.below();
		BlockState below = level.getBlockState(belowPos);
		if (below.getCollisionShape(level, belowPos).isEmpty()
				|| below.is(Blocks.LAVA)
				|| below.is(Blocks.MAGMA_BLOCK)
				|| below.is(Blocks.CACTUS)) {
			return false;
		}
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
				&& level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
	}

	private static void spawnVillageChief(ServerLevel level, BlockPos pos, ChunkPos villageOrigin) {
		//? if >=1.21.2 {
		/*GuildNpcEntity chief = ModEntities.GUILD_NPC.create(level, EntitySpawnReason.STRUCTURE);*/
		//?} else {
		GuildNpcEntity chief = ModEntities.GUILD_NPC.create(level);
		//?}
		if (chief == null) {
			return;
		}

		double x = pos.getX() + 0.5D;
		double y = pos.getY();
		double z = pos.getZ() + 0.5D;
		//? if >=1.21.5 {
		/*chief.snapTo(x, y, z, level.getRandom().nextFloat() * 360.0F, 0.0F);*/
		//?} else {
		chief.moveTo(x, y, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
		//?}
		chief.setArchetype(NpcArchetype.VILLAGE_CHIEF);
		if (ModConfig.get().enableBiomeAdaptation) {
			chief.setBiomeClimate(BiomeClimate.fromBiome(level.getBiome(pos)));
		} else {
			chief.setBiomeClimate(BiomeClimate.TEMPERATE);
		}
		chief.applyAppearanceFromConfig();
		chief.setHomePos(pos);
		chief.setPersistenceRequired();

		if (level.addFreshEntity(chief)) {
			WanderersQuestsMod.LOGGER.info(
					"Spawned Village Chief ({}) in village origin {} at {}.",
					chief.getUUID(),
					villageOrigin,
					pos.toShortString()
			);
		}
	}
}
