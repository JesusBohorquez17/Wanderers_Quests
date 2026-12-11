package com.wanderersquests.world;

import com.wanderersquests.entity.BiomeClimate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Architectural block palette factory mapping each BiomeClimate to a cohesive set of
 * native Minecraft BlockStates for the Frontier Nomads adaptive cabin structure.
 */
public record NomadCabinPalette(
		BlockState log,
		BlockState strippedLog,
		BlockState planks,
		BlockState wallAccent,
		BlockState roofStairs,
		BlockState roofSlab,
		BlockState fence,
		BlockState windowBlock,
		BlockState trapdoor,
		BlockState foundationPrimary,
		BlockState foundationSecondary,
		BlockState chimneyBlock,
		BlockState lantern,
		BlockState banner,
		BlockState wallBanner,
		BlockState carpet,
		boolean snowOnRoof,
		boolean mossOnRoof
) {
	private static final NomadCabinPalette COLD = new NomadCabinPalette(
			Blocks.SPRUCE_LOG.defaultBlockState(),
			Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(),
			Blocks.SPRUCE_PLANKS.defaultBlockState(),
			Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState(),
			Blocks.SPRUCE_STAIRS.defaultBlockState(),
			Blocks.SPRUCE_SLAB.defaultBlockState(),
			Blocks.SPRUCE_FENCE.defaultBlockState(),
			Blocks.SPRUCE_FENCE.defaultBlockState(),
			Blocks.SPRUCE_TRAPDOOR.defaultBlockState(),
			Blocks.COBBLESTONE.defaultBlockState(),
			Blocks.STONE_BRICKS.defaultBlockState(),
			Blocks.STONE_BRICKS.defaultBlockState(),
			Blocks.LANTERN.defaultBlockState(),
			Blocks.LIGHT_BLUE_BANNER.defaultBlockState(),
			Blocks.LIGHT_BLUE_WALL_BANNER.defaultBlockState(),
			Blocks.LIGHT_BLUE_CARPET.defaultBlockState(),
			true,
			false
	);

	private static final NomadCabinPalette ARID = new NomadCabinPalette(
			Blocks.ACACIA_LOG.defaultBlockState(),
			Blocks.STRIPPED_OAK_LOG.defaultBlockState(),
			Blocks.SMOOTH_SANDSTONE.defaultBlockState(),
			Blocks.MUD_BRICKS.defaultBlockState(),
			Blocks.SANDSTONE_STAIRS.defaultBlockState(),
			Blocks.SANDSTONE_SLAB.defaultBlockState(),
			Blocks.ACACIA_FENCE.defaultBlockState(),
			Blocks.ACACIA_FENCE.defaultBlockState(),
			Blocks.ACACIA_TRAPDOOR.defaultBlockState(),
			Blocks.SANDSTONE.defaultBlockState(),
			Blocks.TERRACOTTA.defaultBlockState(),
			Blocks.MUD_BRICKS.defaultBlockState(),
			Blocks.LANTERN.defaultBlockState(),
			Blocks.ORANGE_BANNER.defaultBlockState(),
			Blocks.ORANGE_WALL_BANNER.defaultBlockState(),
			Blocks.ORANGE_CARPET.defaultBlockState(),
			false,
			false
	);

	private static final NomadCabinPalette HUMID = new NomadCabinPalette(
			Blocks.MANGROVE_LOG.defaultBlockState(),
			Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState(),
			Blocks.MANGROVE_PLANKS.defaultBlockState(),
			Blocks.MUD_BRICKS.defaultBlockState(),
			Blocks.MANGROVE_STAIRS.defaultBlockState(),
			Blocks.MANGROVE_SLAB.defaultBlockState(),
			Blocks.MANGROVE_FENCE.defaultBlockState(),
			Blocks.MANGROVE_FENCE.defaultBlockState(),
			Blocks.MANGROVE_TRAPDOOR.defaultBlockState(),
			Blocks.MOSSY_COBBLESTONE.defaultBlockState(),
			Blocks.PACKED_MUD.defaultBlockState(),
			Blocks.MUD_BRICKS.defaultBlockState(),
			Blocks.LANTERN.defaultBlockState(),
			Blocks.LIME_BANNER.defaultBlockState(),
			Blocks.LIME_WALL_BANNER.defaultBlockState(),
			Blocks.MOSS_CARPET.defaultBlockState(),
			false,
			true
	);

	private static final NomadCabinPalette TEMPERATE = new NomadCabinPalette(
			Blocks.OAK_LOG.defaultBlockState(),
			Blocks.STRIPPED_OAK_LOG.defaultBlockState(),
			Blocks.OAK_PLANKS.defaultBlockState(),
			Blocks.OAK_PLANKS.defaultBlockState(),
			Blocks.DARK_OAK_STAIRS.defaultBlockState(),
			Blocks.DARK_OAK_SLAB.defaultBlockState(),
			Blocks.OAK_FENCE.defaultBlockState(),
			Blocks.OAK_FENCE.defaultBlockState(),
			Blocks.SPRUCE_TRAPDOOR.defaultBlockState(),
			Blocks.COBBLESTONE.defaultBlockState(),
			Blocks.MOSSY_COBBLESTONE.defaultBlockState(),
			Blocks.STONE_BRICKS.defaultBlockState(),
			Blocks.LANTERN.defaultBlockState(),
			Blocks.GREEN_BANNER.defaultBlockState(),
			Blocks.GREEN_WALL_BANNER.defaultBlockState(),
			Blocks.GREEN_CARPET.defaultBlockState(),
			false,
			false
	);

	private static final NomadCabinPalette DARK = new NomadCabinPalette(
			Blocks.DARK_OAK_LOG.defaultBlockState(),
			Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(),
			Blocks.DARK_OAK_PLANKS.defaultBlockState(),
			Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
			Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState(),
			Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(),
			Blocks.DARK_OAK_FENCE.defaultBlockState(),
			Blocks.IRON_BARS.defaultBlockState(),
			Blocks.DARK_OAK_TRAPDOOR.defaultBlockState(),
			Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
			Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
			Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
			Blocks.SOUL_LANTERN.defaultBlockState(),
			Blocks.RED_BANNER.defaultBlockState(),
			Blocks.RED_WALL_BANNER.defaultBlockState(),
			Blocks.RED_CARPET.defaultBlockState(),
			false,
			false
	);

	public static NomadCabinPalette forClimate(BiomeClimate climate) {
		if (climate == null) {
			return TEMPERATE;
		}
		return switch (climate) {
			case COLD -> COLD;
			case ARID -> ARID;
			case HUMID -> HUMID;
			case TEMPERATE -> TEMPERATE;
			case DARK -> DARK;
		};
	}
}
