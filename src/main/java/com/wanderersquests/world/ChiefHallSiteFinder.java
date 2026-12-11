package com.wanderersquests.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Optional;

/**
 * 2-pass radial site finder for the Village Chief's Hall.
 * Evaluates 7 radial rings (16..60 blocks, 16 angles each) and picks the highest-scoring
 * (closest + flattest) site that never overlaps real inhabited village buildings.
 * Distinguishes unloaded-chunk rejections (>40% unloaded) so VillageChiefSpawner can defer
 * and retry when the player moves closer instead of falling back prematurely.
 */
public final class ChiefHallSiteFinder {
	private static final int[] SEARCH_RADII = {16, 22, 28, 36, 44, 52, 60};
	private static final int ANGLES_PER_RING = 16;

	// Pass 1 (Ideal): flatter terrain + 2-block safety margin
	private static final int PASS1_MAX_SLOPE = 5;
	private static final int PASS1_HALF_FOOTPRINT = 8;

	// Pass 2 (Permissive): up to 9-block slope (covered by 24-block foundations) + 1-block margin
	private static final int PASS2_MAX_SLOPE = 9;
	private static final int PASS2_HALF_FOOTPRINT = 7;

	public record HallSite(BlockPos origin, Direction facing, double score, boolean permissivePass) {
	}

	public record SiteSearchResult(Optional<HallSite> site, int totalCandidates, int unloadedCandidates) {
		public boolean mostlyUnloaded() {
			return totalCandidates > 0 && ((double) unloadedCandidates / (double) totalCandidates) > 0.40D;
		}
	}

	private ChiefHallSiteFinder() {
	}

	public static SiteSearchResult findSite(ServerLevel level, BlockPos villageCenter) {
		int totalCandidates = SEARCH_RADII.length * ANGLES_PER_RING;

		// Pass 1: Ideal site (slope <= 5, 2-block margin)
		PassOutcome pass1 = runPass(level, villageCenter, PASS1_HALF_FOOTPRINT, PASS1_MAX_SLOPE, false);
		if (pass1.bestSite != null) {
			return new SiteSearchResult(Optional.of(pass1.bestSite), totalCandidates, pass1.unloadedCount);
		}

		// Pass 2: Permissive site (slope <= 9, 1-block margin; still strictly protects inhabited buildings)
		PassOutcome pass2 = runPass(level, villageCenter, PASS2_HALF_FOOTPRINT, PASS2_MAX_SLOPE, true);
		if (pass2.bestSite != null) {
			return new SiteSearchResult(Optional.of(pass2.bestSite), totalCandidates, pass2.unloadedCount);
		}

		int unloaded = Math.max(pass1.unloadedCount, pass2.unloadedCount);
		return new SiteSearchResult(Optional.empty(), totalCandidates, unloaded);
	}

	private record PassOutcome(HallSite bestSite, int unloadedCount) {
	}

	private static PassOutcome runPass(
			ServerLevel level,
			BlockPos villageCenter,
			int halfFootprint,
			int maxSlope,
			boolean permissivePass
	) {
		HallSite best = null;
		int unloadedCount = 0;

		for (int radius : SEARCH_RADII) {
			for (int i = 0; i < ANGLES_PER_RING; i++) {
				double angle = (2.0D * Math.PI * i) / ANGLES_PER_RING;
				int cx = villageCenter.getX() + (int) Math.round(Math.cos(angle) * radius);
				int cz = villageCenter.getZ() + (int) Math.round(Math.sin(angle) * radius);

				if (!areFootprintChunksLoaded(level, cx, cz, halfFootprint)) {
					unloadedCount++;
					continue;
				}

				CandidateEval eval = evaluateCandidate(level, cx, cz, halfFootprint, maxSlope);
				if (eval == null) {
					continue;
				}

				double score = radius + (eval.slope * 4.5D);
				if (best == null || score < best.score()) {
					Direction facingVillage = computeFacingToward(cx, cz, villageCenter.getX(), villageCenter.getZ());
					best = new HallSite(eval.origin, facingVillage, score, permissivePass);
				}
			}
		}

		return new PassOutcome(best, unloadedCount);
	}

	private record CandidateEval(BlockPos origin, int slope) {
	}

	private static CandidateEval evaluateCandidate(
			ServerLevel level,
			int cx,
			int cz,
			int halfFootprint,
			int maxSlope
	) {
		int[][] samplePoints = {
				{cx, cz},
				{cx - 6, cz - 7},
				{cx + 6, cz - 7},
				{cx - 6, cz + 7},
				{cx + 6, cz + 7}
		};

		int minY = Integer.MAX_VALUE;
		int maxY = Integer.MIN_VALUE;
		//? if >=1.21.2 {
		/*int minBuildY = level.getMinY();*/
		//?} else {
		int minBuildY = level.getMinBuildHeight();
		//?}

		for (int[] pt : samplePoints) {
			int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pt[0], pt[1]) - 1;
			if (surfaceY <= minBuildY + 4) {
				return null;
			}
			BlockPos groundPos = new BlockPos(pt[0], surfaceY, pt[1]);
			BlockState groundState = level.getBlockState(groundPos);
			if (!isValidDryGround(groundState)) {
				return null;
			}
			BlockState aboveState = level.getBlockState(groundPos.above());
			if (!aboveState.getFluidState().isEmpty()) {
				return null;
			}
			minY = Math.min(minY, surfaceY);
			maxY = Math.max(maxY, surfaceY);
		}

		int slope = maxY - minY;
		if (slope > maxSlope) {
			return null;
		}

		// Strict protection ONLY for real inhabited village buildings (never rejects grass, trees, paths, crops, or isolated fences)
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		int scanMinY = minY - 2;
		int scanMaxY = maxY + 9;

		for (int x = cx - halfFootprint; x <= cx + halfFootprint; x++) {
			for (int z = cz - halfFootprint; z <= cz + halfFootprint; z++) {
				int wallRun = 0;
				for (int y = scanMinY; y <= scanMaxY; y++) {
					cursor.set(x, y, z);
					BlockState state = level.getBlockState(cursor);
					if (state.isAir()) {
						wallRun = 0;
						continue;
					}
					if (isProtectedBuildingBlock(state)) {
						return null;
					}
					if (isConstructedWallMaterial(state)) {
						wallRun++;
					} else {
						// Tall constructed wall (>=3 blocks) capped by a roof block indicates a real house
						if (wallRun >= 3 && isRoofCapMaterial(state)) {
							return null;
						}
						wallRun = 0;
					}
				}
			}
		}

		int originY = Math.max(minY, (minY + maxY) / 2);
		return new CandidateEval(new BlockPos(cx, originY, cz), slope);
	}

	private static boolean areFootprintChunksLoaded(ServerLevel level, int cx, int cz, int halfFootprint) {
		int minX = cx - halfFootprint;
		int maxX = cx + halfFootprint;
		int minZ = cz - halfFootprint;
		int maxZ = cz + halfFootprint;
		BlockPos.MutableBlockPos check = new BlockPos.MutableBlockPos();
		for (int x = minX; x <= maxX; x += 8) {
			for (int z = minZ; z <= maxZ; z += 8) {
				if (!level.hasChunkAt(check.set(x, 64, z))) {
					return false;
				}
			}
		}
		return level.hasChunkAt(check.set(maxX, 64, maxZ));
	}

	private static boolean isValidDryGround(BlockState state) {
		if (state.isAir() || !state.getFluidState().isEmpty()) {
			return false;
		}
		if (state.is(Blocks.LAVA) || state.is(Blocks.WATER) || state.is(Blocks.MAGMA_BLOCK)
				|| state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)
				|| state.is(Blocks.CACTUS)) {
			return false;
		}
		return state.isSolid() || state.is(BlockTags.SNOW) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND);
	}

	private static boolean isProtectedBuildingBlock(BlockState state) {
		if (state.is(BlockTags.BEDS) || state.is(BlockTags.DOORS)) {
			return true;
		}
		return state.is(Blocks.BELL)
				|| state.is(Blocks.CHEST)
				|| state.is(Blocks.TRAPPED_CHEST)
				|| state.is(Blocks.BARREL)
				|| state.is(Blocks.CRAFTING_TABLE)
				|| state.is(Blocks.FURNACE)
				|| state.is(Blocks.BLAST_FURNACE)
				|| state.is(Blocks.SMOKER)
				|| state.is(Blocks.BREWING_STAND)
				|| state.is(Blocks.GLASS_PANE)
				|| state.is(Blocks.GLASS)
				|| state.is(Blocks.LECTERN)
				|| state.is(Blocks.BOOKSHELF)
				|| state.is(Blocks.LOOM)
				|| state.is(Blocks.CARTOGRAPHY_TABLE)
				|| state.is(Blocks.SMITHING_TABLE)
				|| state.is(Blocks.STONECUTTER)
				|| state.is(Blocks.GRINDSTONE)
				|| state.is(Blocks.CAULDRON);
	}

	private static boolean isConstructedWallMaterial(BlockState state) {
		return state.is(BlockTags.PLANKS)
				|| state.is(Blocks.COBBLESTONE)
				|| state.is(Blocks.MOSSY_COBBLESTONE)
				|| state.is(Blocks.STONE_BRICKS)
				|| state.is(Blocks.SMOOTH_SANDSTONE)
				|| state.is(Blocks.CUT_SANDSTONE);
	}

	private static boolean isRoofCapMaterial(BlockState state) {
		return state.is(BlockTags.STAIRS)
				|| state.is(BlockTags.SLABS)
				|| state.is(BlockTags.PLANKS);
	}

	private static Direction computeFacingToward(int fromX, int fromZ, int targetX, int targetZ) {
		int dx = targetX - fromX;
		int dz = targetZ - fromZ;
		if (Math.abs(dx) >= Math.abs(dz)) {
			return dx >= 0 ? Direction.EAST : Direction.WEST;
		}
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}
}
