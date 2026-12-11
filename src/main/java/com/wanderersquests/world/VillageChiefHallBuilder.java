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
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
//? if >=1.21.2 {
/*import net.minecraft.world.entity.EntitySpawnReason;*/
//?}

/**
 * Architectural builder for the exclusive Village Chief's Hall (13x15 footprint, ~15 blocks tall).
 * Adapts to BiomeClimate via NomadCabinPalette while layering the Village Chief's royal signature:
 * crimson banners & carpets, chiseled masonry, subtle gold accents, entrance braziers, central bell
 * spire, monumental smoking chimney, council table, and royal throne dais.
 */
public final class VillageChiefHallBuilder {
	private static final int MAX_FOUNDATION_DEPTH = 24;

	private VillageChiefHallBuilder() {
	}

	public static boolean buildHall(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction facing,
			BiomeClimate climate,
			boolean spawnChief,
			boolean fromCommand
	) {
		Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
		BiomeClimate safeClimate = climate == null ? BiomeClimate.TEMPERATE : climate;
		NomadCabinPalette palette = NomadCabinPalette.forClimate(safeClimate);

		BlockState chiseledStone = chiseledForClimate(safeClimate);
		BlockState goldTrim = safeClimate == BiomeClimate.DARK
				? Blocks.GILDED_BLACKSTONE.defaultBlockState()
				: Blocks.GOLD_BLOCK.defaultBlockState();
		BlockState crimsonBanner = Blocks.RED_BANNER.defaultBlockState();
		BlockState crimsonWallBanner = Blocks.RED_WALL_BANNER.defaultBlockState();
		BlockState crimsonCarpet = Blocks.RED_CARPET.defaultBlockState();
		BlockState goldCarpet = Blocks.YELLOW_CARPET.defaultBlockState();
		BlockState hangingLantern = palette.lantern().setValue(LanternBlock.HANGING, true);
		BlockState litCampfire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);

		// 1. Clear interior & approach volume of trees, leaves, tall grass, and snow
		for (int lx = -7; lx <= 7; lx++) {
			for (int lz = -7; lz <= 8; lz++) {
				for (int ly = 1; ly <= 15; ly++) {
					setBlock(level, origin, dir, lx, ly, lz, Blocks.AIR.defaultBlockState());
				}
			}
		}

		// 2. Deep smart automatic foundation under the entire hall, portico, and ceremonial staircase
		for (int lx = -6; lx <= 6; lx++) {
			for (int lz = -6; lz <= 5; lz++) {
				boolean isCorner = (lx == -6 || lx == 6) && (lz == -6 || lz == -2 || lz == 2 || lz == 5);
				buildFoundationColumn(level, origin, dir, lx, lz, -1, isCorner, palette, chiseledStone);
			}
		}
		for (int lx = -4; lx <= 4; lx++) {
			for (int lz = 6; lz <= 7; lz++) {
				boolean isBrazierPillar = Math.abs(lx) == 4 && lz == 6;
				buildFoundationColumn(level, origin, dir, lx, lz, -1, isBrazierPillar, palette, chiseledStone);
			}
		}
		buildFoundationColumn(level, origin, dir, -5, 6, -1, true, palette, chiseledStone);

		// 3. Elevated 2-block podium (ly = 0 plinth, ly = 1 main floor)
		for (int lx = -6; lx <= 6; lx++) {
			for (int lz = -6; lz <= 5; lz++) {
				boolean perimeter = (lx == -6 || lx == 6 || lz == -6 || lz == 5);
				BlockState plinth = perimeter ? chiseledStone : palette.foundationPrimary();
				setBlock(level, origin, dir, lx, 0, lz, plinth);

				BlockState floor;
				if (perimeter) {
					floor = palette.foundationPrimary();
				} else if (Math.abs(lx) == 5 || lz == -5 || lz == 4) {
					floor = chiseledStone;
				} else {
					floor = palette.planks();
				}
				setBlock(level, origin, dir, lx, 1, lz, floor);
			}
		}

		// 4. Grand ceremonial staircase (5 wide, lx in [-2..2], lz = 6..7) + monumental brazier pillars
		BlockState frontStair = palette.roofStairs().setValue(StairBlock.FACING, dir.getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM);
		for (int lx = -2; lx <= 2; lx++) {
			setBlock(level, origin, dir, lx, 0, 7, frontStair);
			setBlock(level, origin, dir, lx, 0, 6, palette.foundationPrimary());
			setBlock(level, origin, dir, lx, 1, 6, frontStair);
		}
		// Staircase balustrades
		for (int lx : new int[]{-3, 3}) {
			setBlock(level, origin, dir, lx, 0, 7, chiseledStone);
			setBlock(level, origin, dir, lx, 1, 7, palette.roofSlab().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
			setBlock(level, origin, dir, lx, 0, 6, chiseledStone);
			setBlock(level, origin, dir, lx, 1, 6, chiseledStone);
			setBlock(level, origin, dir, lx, 2, 6, palette.fence());
		}
		// Two monumental entrance pillars crowned with lit braziers + crimson banners
		for (int lx : new int[]{-4, 4}) {
			setBlock(level, origin, dir, lx, 0, 6, chiseledStone);
			setBlock(level, origin, dir, lx, 1, 6, chiseledStone);
			setBlock(level, origin, dir, lx, 2, 6, palette.foundationPrimary());
			setBlock(level, origin, dir, lx, 3, 6, goldTrim);
			setBlock(level, origin, dir, lx, 4, 6, litCampfire);
			setBlock(level, origin, dir, lx, 2, 7, crimsonWallBanner.setValue(WallBannerBlock.FACING, dir));
		}

		// 5. Structural corner pillars, buttresses, walls & grand 3x4 archway (ly = 2..6)
		int[][] buttresses = {
				{-6, -6}, {6, -6}, {-6, -2}, {6, -2},
				{-6, 2}, {6, 2}, {-6, 5}, {6, 5},
				{-2, 3}, {2, 3}
		};
		for (int[] b : buttresses) {
			for (int ly = 1; ly <= 6; ly++) {
				setBlock(level, origin, dir, b[0], ly, b[1], palette.log());
			}
		}
		// Tie beams at ly = 6
		BlockState beamAlongX = axisBlock(palette.strippedLog(), dir.getClockWise().getAxis());
		BlockState beamAlongZ = axisBlock(palette.strippedLog(), dir.getAxis());
		for (int lx = -5; lx <= 5; lx++) {
			setBlock(level, origin, dir, lx, 6, -6, beamAlongX);
			setBlock(level, origin, dir, lx, 6, 3, beamAlongX);
			setBlock(level, origin, dir, lx, 6, 5, beamAlongX);
		}
		for (int lz = -5; lz <= 4; lz++) {
			setBlock(level, origin, dir, -6, 6, lz, beamAlongZ);
			setBlock(level, origin, dir, 6, 6, lz, beamAlongZ);
		}

		// Back wall (lz = -6)
		for (int lx = -5; lx <= 5; lx++) {
			for (int ly = 2; ly <= 5; ly++) {
				BlockState st;
				if (ly == 2) {
					st = chiseledStone;
				} else if ((ly == 3 || ly == 4) && (Math.abs(lx) == 3)) {
					st = palette.windowBlock();
				} else {
					st = palette.planks();
				}
				setBlock(level, origin, dir, lx, ly, -6, st);
			}
		}
		// Side walls (lx = ±6, lz = -5..2)
		for (int lz = -5; lz <= 2; lz++) {
			if (lz == -2 || lz == 2) {
				continue; // Buttresses already placed
			}
			for (int ly = 2; ly <= 5; ly++) {
				boolean isWindow = (ly == 3 || ly == 4) && (lz == -4 || lz == 0);
				BlockState leftSt = ly == 2 ? chiseledStone : (isWindow ? palette.windowBlock() : palette.planks());
				setBlock(level, origin, dir, -6, ly, lz, leftSt);

				if (lz != -3) { // Leave space for monumental chimney on right wall at lz = -3
					BlockState rightSt = ly == 2 ? chiseledStone : (isWindow ? palette.windowBlock() : palette.planks());
					setBlock(level, origin, dir, 6, ly, lz, rightSt);
				}
			}
		}
		// Front hall wall (lz = 3): grand 3x4 open archway at lx in [-1..1], ly in [2..5]
		for (int lx : new int[]{-5, -4, -3, 3, 4, 5}) {
			for (int ly = 2; ly <= 5; ly++) {
				boolean isWindow = (ly == 3 || ly == 4) && Math.abs(lx) == 4;
				BlockState frontSt = ly == 2 ? chiseledStone : (isWindow ? palette.windowBlock() : palette.planks());
				setBlock(level, origin, dir, lx, ly, 3, frontSt);
			}
		}
		// Gilded keystone & flanking crimson banners over grand doorway
		setBlock(level, origin, dir, 0, 6, 3, goldTrim);
		setBlock(level, origin, dir, -2, 4, 4, crimsonWallBanner.setValue(WallBannerBlock.FACING, dir));
		setBlock(level, origin, dir, 2, 4, 4, crimsonWallBanner.setValue(WallBannerBlock.FACING, dir));

		// Portico railings (ly = 2)
		setBlock(level, origin, dir, -6, 2, 3, palette.fence());
		setBlock(level, origin, dir, -6, 2, 4, palette.fence());
		setBlock(level, origin, dir, 6, 2, 3, palette.fence());
		setBlock(level, origin, dir, 6, 2, 4, palette.fence());
		for (int lx : new int[]{-5, -4, -3, 3, 4, 5}) {
			setBlock(level, origin, dir, lx, 2, 5, palette.fence());
		}

		// 6. High stepped gabled roof (lz = -7..6, lx = -7..7, ly = 6..12)
		Direction leftSlopeFacing = dir.getCounterClockWise();
		Direction rightSlopeFacing = dir.getClockWise();
		BlockState leftStair = palette.roofStairs().setValue(StairBlock.FACING, leftSlopeFacing).setValue(StairBlock.HALF, Half.BOTTOM);
		BlockState rightStair = palette.roofStairs().setValue(StairBlock.FACING, rightSlopeFacing).setValue(StairBlock.HALF, Half.BOTTOM);
		BlockState leftInverted = palette.roofStairs().setValue(StairBlock.FACING, rightSlopeFacing).setValue(StairBlock.HALF, Half.TOP);
		BlockState rightInverted = palette.roofStairs().setValue(StairBlock.FACING, leftSlopeFacing).setValue(StairBlock.HALF, Half.TOP);
		BlockState topSlab = palette.roofSlab().setValue(SlabBlock.TYPE, SlabType.BOTTOM);

		for (int lz = -7; lz <= 6; lz++) {
			for (int step = 0; step <= 6; step++) {
				int ly = 6 + step;
				int lxLeft = -7 + step;
				int lxRight = 7 - step;
				if (lxLeft < 0) {
					setBlock(level, origin, dir, lxLeft, ly, lz, leftStair);
					setBlock(level, origin, dir, lxRight, ly, lz, rightStair);
				}
			}
			// Ridge beam & cap at lx = 0, ly = 12
			setBlock(level, origin, dir, 0, 12, lz, beamAlongZ);
			setBlock(level, origin, dir, 0, 13, lz, topSlab);

			// Artisan inverted stairs under front & back gable overhangs
			if (lz == -7 || lz == 6) {
				for (int step = 1; step <= 5; step++) {
					setBlock(level, origin, dir, -7 + step, 5 + step, lz, leftInverted);
					setBlock(level, origin, dir, 7 - step, 5 + step, lz, rightInverted);
				}
			}
			// Climate roof flourishes
			if (palette.snowOnRoof() && (Math.abs(lz) % 2 == 0)) {
				BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);
				setBlock(level, origin, dir, -7, 7, lz, snow);
				setBlock(level, origin, dir, 7, 7, lz, snow);
			} else if (palette.mossOnRoof() && (Math.abs(lz) % 2 == 1)) {
				setBlock(level, origin, dir, -6, 8, lz, Blocks.MOSS_CARPET.defaultBlockState());
				setBlock(level, origin, dir, 5, 9, lz, Blocks.MOSS_CARPET.defaultBlockState());
			}
		}

		// Gable triangle infill at back (lz = -6) and front hall wall (lz = 3)
		for (int lz : new int[]{-6, 3}) {
			for (int step = 0; step < 5; step++) {
				int halfW = 5 - step;
				int ly = 7 + step;
				for (int lx = -halfW; lx <= halfW; lx++) {
					BlockState fill = (lx == 0 && ly == 8) ? goldTrim : palette.planks();
					setBlock(level, origin, dir, lx, ly, lz, fill);
				}
			}
		}

		// 7. Central Bell Spire / Belfry rising above the front ridge (lz = 1..3, ly = 11..15)
		for (int lx : new int[]{-1, 1}) {
			for (int lz : new int[]{1, 3}) {
				setBlock(level, origin, dir, lx, 11, lz, palette.log());
				setBlock(level, origin, dir, lx, 12, lz, palette.fence());
				setBlock(level, origin, dir, lx, 13, lz, palette.fence());
				setBlock(level, origin, dir, lx, 14, lz, topSlab);
			}
		}
		setBlock(level, origin, dir, 0, 14, 2, goldTrim);
		setBlock(level, origin, dir, 0, 15, 2, palette.lantern());
		setBlock(level, origin, dir, 0, 13, 2, Blocks.BELL.defaultBlockState()
				.setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
				.setValue(BellBlock.FACING, dir));

		// Tall Heraldic Mast at (-5, 6) rising to ly = 11 with crimson banner + hanging lantern
		setBlock(level, origin, dir, -5, 0, 6, chiseledStone);
		setBlock(level, origin, dir, -5, 1, 6, palette.log());
		for (int ly = 2; ly <= 10; ly++) {
			setBlock(level, origin, dir, -5, ly, 6, palette.fence());
		}
		setBlock(level, origin, dir, -4, 10, 6, palette.fence());
		setBlock(level, origin, dir, -4, 9, 6, hangingLantern);
		int bannerRotation = switch (dir) {
			case SOUTH -> 0;
			case WEST -> 4;
			case NORTH -> 8;
			case EAST -> 12;
			default -> 0;
		};
		setBlock(level, origin, dir, -5, 11, 6, crimsonBanner.setValue(BannerBlock.ROTATION, bannerRotation));

		// 8. Monumental smoking chimney (lx = 6, lz = -3, ly = 0..13) + safe interior hearth
		for (int ly = 0; ly <= 11; ly++) {
			setBlock(level, origin, dir, 6, ly, -3, palette.chimneyBlock());
		}
		setBlock(level, origin, dir, 6, 12, -3, Blocks.HAY_BLOCK.defaultBlockState());
		BlockState signalCampfire = Blocks.CAMPFIRE.defaultBlockState()
				.setValue(CampfireBlock.LIT, true)
				.setValue(CampfireBlock.SIGNAL_FIRE, true);
		setBlock(level, origin, dir, 6, 13, -3, signalCampfire);
		placeChimneyTrapdoor(level, origin, dir, 5, 13, -3, Direction.WEST, palette.trapdoor());
		placeChimneyTrapdoor(level, origin, dir, 7, 13, -3, Direction.EAST, palette.trapdoor());
		placeChimneyTrapdoor(level, origin, dir, 6, 13, -4, Direction.NORTH, palette.trapdoor());
		placeChimneyTrapdoor(level, origin, dir, 6, 13, -2, Direction.SOUTH, palette.trapdoor());

		// Safe enclosed interior hearth at (5, 2, -3)
		setBlock(level, origin, dir, 5, 2, -4, chiseledStone);
		setBlock(level, origin, dir, 5, 2, -2, chiseledStone);
		setBlock(level, origin, dir, 5, 3, -4, chiseledStone);
		setBlock(level, origin, dir, 5, 3, -3, chiseledStone);
		setBlock(level, origin, dir, 5, 3, -2, chiseledStone);
		setBlock(level, origin, dir, 5, 2, -3, litCampfire);
		setBlock(level, origin, dir, 4, 2, -3, Blocks.IRON_BARS.defaultBlockState());

		// 9. Council Hall Interior: crimson carpet aisle, raised royal dais, throne, council table & chandeliers
		for (int lz = -1; lz <= 4; lz++) {
			setBlock(level, origin, dir, 0, 2, lz, crimsonCarpet);
			setBlock(level, origin, dir, -1, 2, lz, goldCarpet);
			setBlock(level, origin, dir, 1, 2, lz, goldCarpet);
		}

		// Raised 1-block Royal Dais at the back (lx in [-3..3], lz in [-5..-3], ly = 2)
		for (int lx = -3; lx <= 3; lx++) {
			for (int lz = -5; lz <= -3; lz++) {
				setBlock(level, origin, dir, lx, 2, lz, (Math.abs(lx) == 3 || lz == -3) ? chiseledStone : palette.planks());
			}
			setBlock(level, origin, dir, lx, 2, -2, topSlab);
		}
		// Royal Crimson Carpet on dais
		setBlock(level, origin, dir, 0, 3, -4, crimsonCarpet);
		setBlock(level, origin, dir, 0, 3, -3, crimsonCarpet);

		// Lordly Rustic Throne at (0, 3, -5) facing the grand entrance
		BlockState throneSeat = palette.roofStairs().setValue(StairBlock.FACING, dir.getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM);
		setBlock(level, origin, dir, 0, 3, -5, throneSeat);
		setBlock(level, origin, dir, -1, 3, -5, palette.trapdoor().setValue(TrapDoorBlock.FACING, dir.getClockWise()).setValue(TrapDoorBlock.OPEN, true));
		setBlock(level, origin, dir, 1, 3, -5, palette.trapdoor().setValue(TrapDoorBlock.FACING, dir.getCounterClockWise()).setValue(TrapDoorBlock.OPEN, true));
		setBlock(level, origin, dir, 0, 4, -5, crimsonWallBanner.setValue(WallBannerBlock.FACING, dir));
		setBlock(level, origin, dir, -2, 3, -5, chiseledStone);
		setBlock(level, origin, dir, -2, 4, -5, palette.lantern());
		setBlock(level, origin, dir, 2, 3, -5, chiseledStone);
		setBlock(level, origin, dir, 2, 4, -5, palette.lantern());

		// War / Council Table on left side (lx = -4..-3, lz = -1..1)
		setBlock(level, origin, dir, -4, 2, -1, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
		setBlock(level, origin, dir, -4, 2, 0, palette.planks());
		setBlock(level, origin, dir, -4, 3, 0, crimsonCarpet);
		setBlock(level, origin, dir, -4, 2, 1, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, dir.getCounterClockWise()));
		setBlock(level, origin, dir, -4, 3, -1, palette.lantern());

		// Bookshelves & supply barrels along walls
		setBlock(level, origin, dir, -5, 2, -5, Blocks.BOOKSHELF.defaultBlockState());
		setBlock(level, origin, dir, -5, 3, -5, Blocks.BOOKSHELF.defaultBlockState());
		setBlock(level, origin, dir, 5, 2, -5, Blocks.BOOKSHELF.defaultBlockState());
		setBlock(level, origin, dir, 5, 3, -5, Blocks.BOOKSHELF.defaultBlockState());
		setBlock(level, origin, dir, 4, 2, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		setBlock(level, origin, dir, 5, 2, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		setBlock(level, origin, dir, 5, 3, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, dir.getClockWise()));

		// Hanging chandeliers from high roof beams + portico lanterns
		for (int lz : new int[]{-2, 1}) {
			setBlock(level, origin, dir, 0, 11, lz, Blocks.CHAIN.defaultBlockState());
			setBlock(level, origin, dir, 0, 10, lz, Blocks.CHAIN.defaultBlockState());
			setBlock(level, origin, dir, 0, 9, lz, hangingLantern);
		}
		setBlock(level, origin, dir, -3, 5, 5, hangingLantern);
		setBlock(level, origin, dir, 3, 5, 5, hangingLantern);

		// 10. Spawn the Village Chief safely on the dais facing the entrance
		if (spawnChief) {
			return spawnVillageChiefInHall(level, origin, dir, safeClimate, fromCommand);
		}
		return false;
	}

	private static boolean spawnVillageChiefInHall(
			ServerLevelAccessor level,
			BlockPos origin,
			Direction dir,
			BiomeClimate climate,
			boolean fromCommand
	) {
		BlockPos chiefPos = toWorldPos(origin, dir, 0, 3, -3);
		// Ensure ample vertical clearance for 1.10-scaled Village Chief
		level.setBlock(chiefPos, Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(chiefPos.above(), Blocks.AIR.defaultBlockState(), 2);
		level.setBlock(chiefPos.above(2), Blocks.AIR.defaultBlockState(), 2);

		//? if >=1.21.2 {
		/*GuildNpcEntity chief = ModEntities.GUILD_NPC.create(
				level.getLevel(),
				fromCommand ? EntitySpawnReason.COMMAND : EntitySpawnReason.STRUCTURE
		);*/
		//?} else {
		GuildNpcEntity chief = ModEntities.GUILD_NPC.create(level.getLevel());
		//?}
		if (chief == null) {
			return false;
		}

		float yaw = dir.toYRot();
		//? if >=1.21.5 {
		/*chief.snapTo(chiefPos.getX() + 0.5D, chiefPos.getY(), chiefPos.getZ() + 0.5D, yaw, 0.0F);*/
		//?} else {
		chief.moveTo(chiefPos.getX() + 0.5D, chiefPos.getY(), chiefPos.getZ() + 0.5D, yaw, 0.0F);
		//?}
		chief.setYHeadRot(yaw);
		chief.setYBodyRot(yaw);
		chief.setArchetype(NpcArchetype.VILLAGE_CHIEF);
		chief.setBiomeClimate(climate);
		chief.applyAppearanceFromConfig();
		chief.setHomePos(toWorldPos(origin, dir, 0, 2, 0));
		chief.setPersistenceRequired();
		level.addFreshEntityWithPassengers(chief);
		return true;
	}

	private static BlockState chiseledForClimate(BiomeClimate climate) {
		return switch (climate) {
			case ARID -> Blocks.CHISELED_SANDSTONE.defaultBlockState();
			case DARK -> Blocks.CHISELED_DEEPSLATE.defaultBlockState();
			default -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
		};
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
			BlockState chiseledStone
	) {
		//? if >=1.21.2 {
		/*int minY = level.getMinY();*/
		//?} else {
		int minY = level.getMinBuildHeight();
		//?}
		for (int step = 0; step < MAX_FOUNDATION_DEPTH; step++) {
			int ly = startY - step;
			BlockPos worldPos = toWorldPos(origin, dir, lx, ly, lz);
			if (worldPos.getY() <= minY) {
				break;
			}
			BlockState existing = level.getBlockState(worldPos);
			if (isSolidGround(existing)) {
				break;
			}
			BlockState fill;
			if (useLogPillar) {
				fill = palette.log();
			} else if (step == 0) {
				fill = chiseledStone;
			} else {
				fill = ((lx + lz + step) & 1) == 0 ? palette.foundationPrimary() : palette.foundationSecondary();
			}
			level.setBlock(worldPos, fill, 2);
		}
	}

	private static boolean isSolidGround(BlockState state) {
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
			BlockState baseTrapdoor
	) {
		Direction worldFacing = rotateLocalDirection(structureFacing, localFacing);
		BlockState state = baseTrapdoor
				.setValue(TrapDoorBlock.FACING, worldFacing)
				.setValue(TrapDoorBlock.OPEN, true);
		setBlock(level, origin, structureFacing, lx, ly, lz, state);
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
			BlockState state
	) {
		level.setBlock(toWorldPos(origin, facing, lx, ly, lz), state, 2);
	}

	private static BlockPos toWorldPos(BlockPos origin, Direction facing, int lx, int ly, int lz) {
		return NomadCabinBuilder.toWorldPos(origin, facing, lx, ly, lz);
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
