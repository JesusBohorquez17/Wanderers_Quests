package com.wanderersquests.world;

import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.BiomeClimate;
import com.wanderersquests.entity.NpcArchetype;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * StructurePiece for the adaptive Frontier Nomads cabin.
 * Detects BiomeClimate at worldgen time, selects NomadCabinPalette, builds the full
 * cabin with smart foundations via NomadCabinBuilder, and spawns 1 specialist GuildNpcEntity.
 */
public class NomadCabinStructurePiece extends StructurePiece {
	private static final String NBT_ORIGIN_X = "OriginX";
	private static final String NBT_ORIGIN_Y = "OriginY";
	private static final String NBT_ORIGIN_Z = "OriginZ";
	private static final String NBT_FACING = "Facing";
	private static final String NBT_ARCHETYPE = "Archetype";
	private static final String NBT_NPC_SPAWNED = "NpcSpawned";

	private final BlockPos origin;
	private final Direction facing;
	private final NpcArchetype archetype;
	private boolean npcSpawned;

	public NomadCabinStructurePiece(BlockPos origin, Direction facing, NpcArchetype archetype) {
		super(ModStructures.NOMAD_CABIN_PIECE, 0, createBoundingBox(origin));
		this.origin = origin.immutable();
		this.facing = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
		this.archetype = (archetype == null || archetype.isVillageChief()) ? NpcArchetype.EXPLORER : archetype;
		this.npcSpawned = false;
	}

	public NomadCabinStructurePiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(ModStructures.NOMAD_CABIN_PIECE, tag);
		//? if >=1.21.5 {
		/*this.origin = new BlockPos(
				tag.getIntOr(NBT_ORIGIN_X, 0),
				tag.getIntOr(NBT_ORIGIN_Y, 64),
				tag.getIntOr(NBT_ORIGIN_Z, 0)
		);
		Direction parsedFacing = Direction.from2DDataValue(tag.getIntOr(NBT_FACING, Direction.SOUTH.get2DDataValue()));
		this.facing = parsedFacing.getAxis().isHorizontal() ? parsedFacing : Direction.SOUTH;
		this.archetype = NpcArchetype.fromIdOrDefault(tag.getStringOr(NBT_ARCHETYPE, NpcArchetype.EXPLORER.getId()));
		this.npcSpawned = tag.getBooleanOr(NBT_NPC_SPAWNED, false);*/
		//?} else {
		this.origin = new BlockPos(
				tag.getInt(NBT_ORIGIN_X),
				tag.getInt(NBT_ORIGIN_Y),
				tag.getInt(NBT_ORIGIN_Z)
		);
		Direction parsedFacing = Direction.from2DDataValue(tag.getInt(NBT_FACING));
		this.facing = parsedFacing.getAxis().isHorizontal() ? parsedFacing : Direction.SOUTH;
		this.archetype = NpcArchetype.fromIdOrDefault(tag.getString(NBT_ARCHETYPE));
		this.npcSpawned = tag.getBoolean(NBT_NPC_SPAWNED);
		//?}
	}

	private static BoundingBox createBoundingBox(BlockPos origin) {
		return new BoundingBox(
				origin.getX() - 6,
				origin.getY() - 18,
				origin.getZ() - 6,
				origin.getX() + 6,
				origin.getY() + 12,
				origin.getZ() + 6
		);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt(NBT_ORIGIN_X, this.origin.getX());
		tag.putInt(NBT_ORIGIN_Y, this.origin.getY());
		tag.putInt(NBT_ORIGIN_Z, this.origin.getZ());
		tag.putInt(NBT_FACING, this.facing.get2DDataValue());
		tag.putString(NBT_ARCHETYPE, this.archetype.getId());
		tag.putBoolean(NBT_NPC_SPAWNED, this.npcSpawned);
	}

	@Override
	public void postProcess(
			WorldGenLevel level,
			StructureManager structureManager,
			ChunkGenerator generator,
			RandomSource random,
			BoundingBox box,
			ChunkPos chunkPos,
			BlockPos pos
	) {
		ModConfig config = ModConfig.get();
		BiomeClimate climate = config.enableBiomeAdaptation
				? BiomeClimate.fromBiome(level.getBiome(this.origin))
				: BiomeClimate.TEMPERATE;

		boolean spawnedNow;
		if (config.enableNomadCabinStructures) {
			spawnedNow = NomadCabinBuilder.buildCabin(
					level,
					this.origin,
					this.facing,
					climate,
					this.archetype,
					box,
					!this.npcSpawned,
					false
			);
		} else {
			spawnedNow = NomadCabinBuilder.buildLegacyFallbackCamp(
					level,
					this.origin,
					this.facing,
					climate,
					this.archetype,
					box,
					!this.npcSpawned
			);
		}
		if (spawnedNow) {
			this.npcSpawned = true;
		}
	}
}
