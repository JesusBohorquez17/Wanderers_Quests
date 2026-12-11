package com.wanderersquests.world;

import com.wanderersquests.entity.BiomeClimate;
import com.wanderersquests.entity.GuildNpcEntity;
import com.wanderersquests.entity.ModEntities;
import com.wanderersquests.entity.NpcArchetype;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
//? if >=1.21.2 {
/*import net.minecraft.world.entity.EntitySpawnReason;*/
//?}
import org.jetbrains.annotations.Nullable;

/**
 * Modular builder for the Frontier Nomads adaptive cabin (11x11 footprint) with smart
 * downward terrain foundations, climate-specific architecture, working signal chimney,
 * tall beacon mast, warm lighting, specialist interior decor, and safe Guild NPC placement.
 * Reused identically by worldgen (NomadCabinStructurePiece) and /quests spawn cabin.
 */
public final class NomadCabinBuilder {
	private static final int MAX_FOUNDATION_DEPTH = 18;

	private NomadCabinBuilder() {
	}

	/**
	 * Builds the full climate-adaptive Nomad Cabin centered at {@code origin} (where {@code ly = 0}
	 * is the cabin floor) with the front porch facing {@code facing}.
	 *
	 * @param clipBox optional chunk clipping box during worldgen; {@code null} for direct command placement.
	 * @return {@code true} if the specialist NPC was spawned during this call.
	 */
	public static boolean buildCabin(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction facing,
			BiomeClimate climate,
			NpcArchetype archetype,
			@Nullable BoundingBox clipBox,
			boolean spawnNpc,
			boolean fromCommand
	) {
		Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
		BiomeClimate safeClimate = climate == null ? BiomeClimate.TEMPERATE : climate;
		NpcArchetype safeRole = (archetype == null || archetype.isVillageChief()) ? NpcArchetype.EXPLORER : archetype;
		NomadCabinPalette palette = NomadCabinPalette.forClimate(safeClimate);

		// 1. Clear interior & porch volume of trees, leaves, tall grass, and snow
		for (int lx = -5; lx <= 5; lx++) {
			for (int lz = -5; lz <= 5; lz++) {
				for (int ly = 1; ly <= 9; ly++) {
					setBlock(level, origin, dir, lx, ly, lz, Blocks.AIR.defaultBlockState(), clipBox);
				}
			}
		}

		// 2. Smart automatic foundation pillars down to solid ground (prevents floating cabins on slopes)
		for (int lx = -4; lx <= 4; lx++) {
			for (int lz = -4; lz <= 3; lz++) {
				boolean isCornerPillar = (lx == -4 || lx == 4) && (lz == -4 || lz == 1 || lz == 3);
				buildFoundationColumn(level, origin, dir, lx, lz, -1, isCornerPillar, palette, clipBox);
			}
		}
		// Foundation under signal mast & exterior campfire hearth/benches
		buildFoundationColumn(level, origin, dir, -4, 4, -1, true, palette, clipBox);
		for (int lx = -2; lx <= 2; lx++) {
			buildFoundationColumn(level, origin, dir, lx, 5, -1, false, palette, clipBox);
		}
		// Front entry step foundation
		for (int lx = -1; lx <= 1; lx++) {
			buildFoundationColumn(level, origin, dir, lx, 4, -1, false, palette, clipBox);
		}

		// 3. Elevated floor platform (ly = 0)
		for (int lx = -4; lx <= 4; lx++) {
			for (int lz = -4; lz <= 3; lz++) {
				boolean isPerimeter = (lx == -4 || lx == 4 || lz == -4 || lz == 3);
				BlockState floorState = isPerimeter ? palette.foundationPrimary() : palette.planks();
				setBlock(level, origin, dir, lx, 0, lz, floorState, clipBox);
			}
		}
		// Entry steps in front of porch (lz = 4, ly = 0)
		BlockState entryStep = palette.roofSlab().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.BOTTOM);
		for (int lx = -1; lx <= 1; lx++) {
			setBlock(level, origin, dir, lx, 0, 4, entryStep, clipBox);
		}

		// 4. Corner structural log pillars & front porch support posts (ly = 1..4)
		int[][] pillars = {{-4, -4}, {4, -4}, {-4, 1}, {4, 1}, {-4, 3}, {4, 3}};
		for (int[] p : pillars) {
			for (int ly = 0; ly <= 4; ly++) {
				setBlock(level, origin, dir, p[0], ly, p[1], palette.log(), clipBox);
			}
		}

		// Horizontal tie beams at ly = 4
		BlockState beamAlongX = axisBlock(palette.strippedLog(), dir.getClockWise().getAxis());
		BlockState beamAlongZ = axisBlock(palette.strippedLog(), dir.getAxis());
		for (int lx = -3; lx <= 3; lx++) {
			setBlock(level, origin, dir, lx, 4, -4, beamAlongX, clipBox);
			setBlock(level, origin, dir, lx, 4, 1, beamAlongX, clipBox);
			setBlock(level, origin, dir, lx, 4, 3, beamAlongX, clipBox);
		}
		for (int lz = -3; lz <= 2; lz++) {
			if (lz != 1) {
				setBlock(level, origin, dir, -4, 4, lz, beamAlongZ, clipBox);
				setBlock(level, origin, dir, 4, 4, lz, beamAlongZ, clipBox);
			}
		}

		// 5. Cabin walls (ly = 1..3), framed windows, and wide 3x3 doorway for tall scaled NPCs
		// Back wall (lz = -4)
		for (int lx = -3; lx <= 3; lx++) {
			for (int ly = 1; ly <= 3; ly++) {
				BlockState state;
				if (ly == 2 && (lx == -1 || lx == 0 || lx == 1)) {
					state = palette.windowBlock();
				} else if (ly == 1 && Math.abs(lx) % 2 == 1) {
					state = palette.wallAccent();
				} else {
					state = palette.planks();
				}
				setBlock(level, origin, dir, lx, ly, -4, state, clipBox);
			}
		}
		// Left & right walls (lx = -4 and lx = 4, lz = -3..0)
		for (int lz = -3; lz <= 0; lz++) {
			for (int ly = 1; ly <= 3; ly++) {
				BlockState leftState = (ly == 2 && (lz == -2 || lz == -1))
						? palette.windowBlock()
						: (ly == 1 ? palette.wallAccent() : palette.planks());
				setBlock(level, origin, dir, -4, ly, lz, leftState, clipBox);

				// Right wall leaves room for chimney at lz = -2
				if (lz != -2) {
					BlockState rightState = (ly == 2 && lz == -1)
							? palette.windowBlock()
							: (ly == 1 ? palette.wallAccent() : palette.planks());
					setBlock(level, origin, dir, 4, ly, lz, rightState, clipBox);
				}
			}
		}
		// Front wall (lz = 1): wide 3x3 open archway at lx in [-1..1], ly in [1..3]
		for (int lx : new int[]{-3, -2, 2, 3}) {
			for (int ly = 1; ly <= 3; ly++) {
				BlockState frontState = (ly == 2 && Math.abs(lx) == 2) ? palette.windowBlock() : palette.planks();
				setBlock(level, origin, dir, lx, ly, 1, frontState, clipBox);
			}
		}

		// Porch railings (ly = 1)
		setBlock(level, origin, dir, -4, 1, 2, palette.fence(), clipBox);
		setBlock(level, origin, dir, 4, 1, 2, palette.fence(), clipBox);
		setBlock(level, origin, dir, -3, 1, 3, palette.fence(), clipBox);
		setBlock(level, origin, dir, -2, 1, 3, palette.fence(), clipBox);
		setBlock(level, origin, dir, 2, 1, 3, palette.fence(), clipBox);
		setBlock(level, origin, dir, 3, 1, 3, palette.fence(), clipBox);

		// 6. Gabled overhanging roof (lz = -5..4, lx = -5..5)
		Direction leftSlopeFacing = dir.getCounterClockWise();
		Direction rightSlopeFacing = dir.getClockWise();
		BlockState leftStair = palette.roofStairs().setValue(StairBlock.FACING, leftSlopeFacing).setValue(StairBlock.HALF, Half.BOTTOM);
		BlockState rightStair = palette.roofStairs().setValue(StairBlock.FACING, rightSlopeFacing).setValue(StairBlock.HALF, Half.BOTTOM);
		BlockState leftInverted = palette.roofStairs().setValue(StairBlock.FACING, rightSlopeFacing).setValue(StairBlock.HALF, Half.TOP);
		BlockState rightInverted = palette.roofStairs().setValue(StairBlock.FACING, leftSlopeFacing).setValue(StairBlock.HALF, Half.TOP);
		BlockState topSlab = palette.roofSlab().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.BOTTOM);

		for (int lz = -5; lz <= 4; lz++) {
			setBlock(level, origin, dir, -5, 4, lz, leftStair, clipBox);
			setBlock(level, origin, dir, -4, 5, lz, leftStair, clipBox);
			setBlock(level, origin, dir, -3, 6, lz, leftStair, clipBox);
			setBlock(level, origin, dir, -2, 7, lz, leftStair, clipBox);
			setBlock(level, origin, dir, -1, 8, lz, leftStair, clipBox);

			setBlock(level, origin, dir, 5, 4, lz, rightStair, clipBox);
			setBlock(level, origin, dir, 4, 5, lz, rightStair, clipBox);
			setBlock(level, origin, dir, 3, 6, lz, rightStair, clipBox);
			setBlock(level, origin, dir, 2, 7, lz, rightStair, clipBox);
			setBlock(level, origin, dir, 1, 8, lz, rightStair, clipBox);

			// Ridge beam & cap
			setBlock(level, origin, dir, 0, 8, lz, beamAlongZ, clipBox);
			setBlock(level, origin, dir, 0, 9, lz, topSlab, clipBox);

			// Artisan inverted stairs under front & back gable overhangs
			if (lz == -5 || lz == 4) {
				setBlock(level, origin, dir, -4, 4, lz, leftInverted, clipBox);
				setBlock(level, origin, dir, -3, 5, lz, leftInverted, clipBox);
				setBlock(level, origin, dir, -2, 6, lz, leftInverted, clipBox);
				setBlock(level, origin, dir, -1, 7, lz, leftInverted, clipBox);
				setBlock(level, origin, dir, 4, 4, lz, rightInverted, clipBox);
				setBlock(level, origin, dir, 3, 5, lz, rightInverted, clipBox);
				setBlock(level, origin, dir, 2, 6, lz, rightInverted, clipBox);
				setBlock(level, origin, dir, 1, 7, lz, rightInverted, clipBox);
			}

			// Climate roof flourishes (snow on COLD, moss on HUMID)
			if (palette.snowOnRoof() && (Math.abs(lz) % 2 == 0)) {
				BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);
				setBlock(level, origin, dir, -5, 5, lz, snow, clipBox);
				setBlock(level, origin, dir, 5, 5, lz, snow, clipBox);
			} else if (palette.mossOnRoof() && (Math.abs(lz) % 2 == 1)) {
				setBlock(level, origin, dir, -4, 6, lz, Blocks.MOSS_CARPET.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, 3, 7, lz, Blocks.MOSS_CARPET.defaultBlockState(), clipBox);
			}
		}

		// Gable triangle infill at back (lz = -4) and front cabin wall (lz = 1)
		for (int lz : new int[]{-4, 1}) {
			for (int lx = -3; lx <= 3; lx++) {
				setBlock(level, origin, dir, lx, 5, lz, palette.planks(), clipBox);
			}
			for (int lx = -2; lx <= 2; lx++) {
				setBlock(level, origin, dir, lx, 6, lz, palette.planks(), clipBox);
			}
			for (int lx = -1; lx <= 1; lx++) {
				setBlock(level, origin, dir, lx, 7, lz, palette.planks(), clipBox);
			}
		}

		// 7. Functional masonry chimney with tall signal smoke (lx = 4, lz = -2)
		for (int ly = 0; ly <= 7; ly++) {
			setBlock(level, origin, dir, 4, ly, -2, palette.chimneyBlock(), clipBox);
		}
		setBlock(level, origin, dir, 4, 8, -2, Blocks.HAY_BLOCK.defaultBlockState(), clipBox);
		BlockState signalCampfire = Blocks.CAMPFIRE.defaultBlockState()
				.setValue(CampfireBlock.LIT, true)
				.setValue(CampfireBlock.SIGNAL_FIRE, true);
		setBlock(level, origin, dir, 4, 9, -2, signalCampfire, clipBox);
		// Surround signal campfire with upright trapdoors
		placeChimneyTrapdoor(level, origin, dir, 3, 9, -2, Direction.WEST, palette.trapdoor(), clipBox);
		placeChimneyTrapdoor(level, origin, dir, 5, 9, -2, Direction.EAST, palette.trapdoor(), clipBox);
		placeChimneyTrapdoor(level, origin, dir, 4, 9, -3, Direction.NORTH, palette.trapdoor(), clipBox);
		placeChimneyTrapdoor(level, origin, dir, 4, 9, -1, Direction.SOUTH, palette.trapdoor(), clipBox);

		// 8. Tall beacon mast (8 blocks high at lx = -4, lz = 4) with banner + hanging lantern
		setBlock(level, origin, dir, -4, 0, 4, palette.log(), clipBox);
		setBlock(level, origin, dir, -4, 1, 4, palette.log(), clipBox);
		for (int ly = 2; ly <= 7; ly++) {
			setBlock(level, origin, dir, -4, ly, 4, palette.fence(), clipBox);
		}
		setBlock(level, origin, dir, -3, 7, 4, palette.fence(), clipBox);
		BlockState hangingLantern = palette.lantern().setValue(LanternBlock.HANGING, true);
		setBlock(level, origin, dir, -3, 6, 4, hangingLantern, clipBox);
		int bannerRotation = switch (dir) {
			case SOUTH -> 0;
			case WEST -> 4;
			case NORTH -> 8;
			case EAST -> 12;
			default -> 0;
		};
		setBlock(level, origin, dir, -4, 8, 4, palette.banner().setValue(BannerBlock.ROTATION, bannerRotation), clipBox);
		setBlock(level, origin, dir, -4, 6, 5, palette.wallBanner().setValue(WallBannerBlock.FACING, dir), clipBox);

		// 9. Warm porch & interior lighting + exterior community campfire with 2 log benches
		setBlock(level, origin, dir, -2, 3, 3, hangingLantern, clipBox);
		setBlock(level, origin, dir, 2, 3, 3, hangingLantern, clipBox);
		setBlock(level, origin, dir, 0, 7, -1, Blocks.CHAIN.defaultBlockState(), clipBox);
		setBlock(level, origin, dir, 0, 6, -1, hangingLantern, clipBox);

		// Exterior campfire & 2 horizontal log benches at lz = 5
		setBlock(level, origin, dir, 0, 0, 5, palette.foundationPrimary(), clipBox);
		setBlock(level, origin, dir, 0, 1, 5, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), clipBox);
		BlockState benchLog = axisBlock(palette.log(), dir.getAxis());
		setBlock(level, origin, dir, -2, 0, 5, palette.foundationSecondary(), clipBox);
		setBlock(level, origin, dir, -2, 1, 5, benchLog, clipBox);
		setBlock(level, origin, dir, 2, 0, 5, palette.foundationSecondary(), clipBox);
		setBlock(level, origin, dir, 2, 1, 5, benchLog, clipBox);

		// 10. Specialist-themed interior & porch decoration
		decorateForSpecialist(level, origin, dir, safeRole, palette, clipBox);

		// 11. Spawn 1 GuildNpcEntity safely on the covered front porch
		if (spawnNpc) {
			return trySpawnSpecialist(level, origin, dir, safeRole, safeClimate, clipBox, fromCommand);
		}
		return false;
	}

	/**
	 * Minimal fallback camp used only when ModConfig.enableNomadCabinStructures is false.
	 */
	public static boolean buildLegacyFallbackCamp(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction facing,
			BiomeClimate climate,
			NpcArchetype archetype,
			@Nullable BoundingBox clipBox,
			boolean spawnNpc
	) {
		Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
		BiomeClimate safeClimate = climate == null ? BiomeClimate.TEMPERATE : climate;
		NpcArchetype safeRole = (archetype == null || archetype.isVillageChief()) ? NpcArchetype.EXPLORER : archetype;
		NomadCabinPalette palette = NomadCabinPalette.forClimate(safeClimate);

		for (int lx = -2; lx <= 2; lx++) {
			for (int lz = -2; lz <= 2; lz++) {
				buildFoundationColumn(level, origin, dir, lx, lz, -1, false, palette, clipBox);
				setBlock(level, origin, dir, lx, 0, lz, palette.planks(), clipBox);
				for (int ly = 1; ly <= 4; ly++) {
					setBlock(level, origin, dir, lx, ly, lz, Blocks.AIR.defaultBlockState(), clipBox);
				}
			}
		}
		setBlock(level, origin, dir, -2, 1, -2, palette.fence(), clipBox);
		setBlock(level, origin, dir, 2, 1, -2, palette.fence(), clipBox);
		setBlock(level, origin, dir, -2, 2, -2, palette.fence(), clipBox);
		setBlock(level, origin, dir, 2, 2, -2, palette.fence(), clipBox);
		for (int lx = -2; lx <= 2; lx++) {
			setBlock(level, origin, dir, lx, 3, -2, palette.roofSlab(), clipBox);
			setBlock(level, origin, dir, lx, 3, -1, palette.roofSlab(), clipBox);
		}
		setBlock(level, origin, dir, 0, 1, 2, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), clipBox);
		setBlock(level, origin, dir, -2, 1, 0, Blocks.BARREL.defaultBlockState(), clipBox);
		setBlock(level, origin, dir, -2, 2, 0, palette.lantern(), clipBox);

		if (spawnNpc) {
			return trySpawnSpecialist(level, origin, dir, safeRole, safeClimate, clipBox, false);
		}
		return false;
	}

	private static void decorateForSpecialist(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction dir,
			NpcArchetype role,
			NomadCabinPalette palette,
			@Nullable BoundingBox clipBox
	) {
		// Cozy interior carpet runner
		for (int lx = -1; lx <= 1; lx++) {
			for (int lz = -2; lz <= 0; lz++) {
				setBlock(level, origin, dir, lx, 1, lz, palette.carpet(), clipBox);
			}
		}

		Direction inwardFromLeft = dir.getCounterClockWise();
		Direction inwardFromRight = dir.getClockWise();
		Direction facingFront = dir;

		switch (role) {
			case HUNTER -> {
				setBlock(level, origin, dir, -3, 1, -3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), clipBox);
				setBlock(level, origin, dir, -3, 2, -3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facingFront), clipBox);
				setBlock(level, origin, dir, -3, 1, -1, Blocks.GRINDSTONE.defaultBlockState()
						.setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
						.setValue(GrindstoneBlock.FACING, inwardFromLeft), clipBox);
				setBlock(level, origin, dir, 3, 1, -2, Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING, inwardFromRight), clipBox);
				setBlock(level, origin, dir, 3, 1, 0, Blocks.TARGET.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, -3, 1, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), clipBox);
			}
			case EXPLORER -> {
				setBlock(level, origin, dir, -3, 1, -2, Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, 0, 1, -3, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facingFront), clipBox);
				setBlock(level, origin, dir, 3, 1, -3, Blocks.BOOKSHELF.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, 3, 2, -3, Blocks.BOOKSHELF.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, 3, 1, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), clipBox);
				setBlock(level, origin, dir, 3, 2, -1, palette.lantern(), clipBox);
				setBlock(level, origin, dir, 3, 1, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), clipBox);
				setBlock(level, origin, dir, 3, 2, 2, palette.lantern(), clipBox);
			}
			case GATHERER, VILLAGE_CHIEF -> {
				setBlock(level, origin, dir, -3, 1, -2, Blocks.CRAFTING_TABLE.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, 3, 1, -2, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, inwardFromRight), clipBox);
				setBlock(level, origin, dir, 0, 1, -3, Blocks.CHIPPED_ANVIL.defaultBlockState(), clipBox);
				setBlock(level, origin, dir, -3, 1, -3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), clipBox);
				setBlock(level, origin, dir, -3, 2, -3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facingFront), clipBox);
				setBlock(level, origin, dir, 3, 1, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, inwardFromRight), clipBox);
				setBlock(level, origin, dir, -3, 1, 2, Blocks.HAY_BLOCK.defaultBlockState(), clipBox);
			}
		}
	}

	private static boolean trySpawnSpecialist(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction dir,
			NpcArchetype role,
			BiomeClimate climate,
			@Nullable BoundingBox clipBox,
			boolean fromCommand
	) {
		BlockPos npcPos = toWorldPos(origin, dir, 0, 1, 2);
		if (clipBox != null && !clipBox.isInside(npcPos)) {
			return false;
		}
		// Ensure headroom is clear for imposing-scale NPCs (1.06 - 1.10)
		level.setBlock(npcPos, Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(npcPos.above(), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(npcPos.above(2), Blocks.AIR.defaultBlockState(), 2);

		//? if >=1.21.2 {
		/*GuildNpcEntity npc = ModEntities.GUILD_NPC.create(
				level.getLevel(),
				fromCommand ? EntitySpawnReason.COMMAND : EntitySpawnReason.STRUCTURE
		);*/
		//?} else {
		GuildNpcEntity npc = ModEntities.GUILD_NPC.create(level.getLevel());
		//?}
		if (npc == null) {
			return false;
		}

		float yaw = dir.toYRot();
		//? if >=1.21.5 {
		/*npc.snapTo(npcPos.getX() + 0.5D, npcPos.getY(), npcPos.getZ() + 0.5D, yaw, 0.0F);*/
		//?} else {
		npc.moveTo(npcPos.getX() + 0.5D, npcPos.getY(), npcPos.getZ() + 0.5D, yaw, 0.0F);
		//?}
		npc.setYHeadRot(yaw);
		npc.setYBodyRot(yaw);
		npc.setArchetype(role);
		npc.setBiomeClimate(climate);
		npc.applyAppearanceFromConfig();
		npc.setHomePos(npcPos);
		npc.setPersistenceRequired();
		level.addFreshEntityWithPassengers(npc);
		return true;
	}

	private static void buildFoundationColumn(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction dir,
			int lx,
			int lz,
			int startY,
			boolean useLogPillar,
			NomadCabinPalette palette,
			@Nullable BoundingBox clipBox
	) {
		for (int step = 0; step < MAX_FOUNDATION_DEPTH; step++) {
			int ly = startY - step;
			BlockPos worldPos = toWorldPos(origin, dir, lx, ly, lz);
			if (clipBox != null && !clipBox.isInside(worldPos)) {
				continue;
			}
			//? if >=1.21.2 {
			/*int minY = level.getMinY();*/
			//?} else {
			int minY = level.getMinBuildHeight();
			//?}
			if (worldPos.getY() <= minY) {
				break;
			}
			BlockState existing = level.getBlockState(worldPos);
			if (isSolidFoundationGround(existing)) {
				break;
			}
			BlockState fill = useLogPillar
					? palette.log()
					: (((lx + lz + step) & 1) == 0 ? palette.foundationPrimary() : palette.foundationSecondary());
			level.setBlock(worldPos, fill, 2);
		}
	}

	private static boolean isSolidFoundationGround(BlockState state) {
		if (state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty()) {
			return false;
		}
		if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.FLOWERS)
				|| state.is(BlockTags.SAPLINGS) || state.is(BlockTags.REPLACEABLE)) {
			return false;
		}
		return state.isSolid();
	}

	private static void placeChimneyTrapdoor(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction structureFacing,
			int lx,
			int ly,
			int lz,
			Direction localFacing,
			BlockState baseTrapdoor,
			@Nullable BoundingBox clipBox
	) {
		Direction worldFacing = rotateLocalDirection(structureFacing, localFacing);
		BlockState state = baseTrapdoor
				.setValue(TrapDoorBlock.FACING, worldFacing)
				.setValue(TrapDoorBlock.OPEN, true);
		setBlock(level, origin, structureFacing, lx, ly, lz, state, clipBox);
	}

	private static BlockState axisBlock(BlockState pillarState, Direction.Axis axis) {
		if (pillarState.hasProperty(RotatedPillarBlock.AXIS)) {
			return pillarState.setValue(RotatedPillarBlock.AXIS, axis);
		}
		return pillarState;
	}

	private static void setBlock(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction facing,
			int lx,
			int ly,
			int lz,
			BlockState state,
			@Nullable BoundingBox clipBox
	) {
		BlockPos worldPos = toWorldPos(origin, facing, lx, ly, lz);
		if (clipBox != null && !clipBox.isInside(worldPos)) {
			return;
		}
		level.setBlock(worldPos, state, 2);
	}

	/**
	 * Maps local cabin coordinates (where +Z is the front porch and +X is the cabin's left)
	 * into world coordinates rotated so local +Z points along {@code facing}.
	 */
	public static BlockPos toWorldPos(BlockPos origin, Direction facing, int lx, int ly, int lz) {
		return switch (facing) {
			case NORTH -> origin.offset(-lx, ly, -lz);
			case EAST -> origin.offset(lz, ly, -lx);
			case WEST -> origin.offset(-lz, ly, lx);
			default -> origin.offset(lx, ly, lz); // SOUTH
		};
	}

	private static Direction rotateLocalDirection(Direction structureFacing, Direction localDir) {
		return switch (structureFacing) {
			case NORTH -> localDir.getOpposite();
			case EAST -> localDir.getCounterClockWise();
			case WEST -> localDir.getClockWise();
			default -> localDir;
		};
	}
}
