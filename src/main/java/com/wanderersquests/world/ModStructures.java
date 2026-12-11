package com.wanderersquests.world;

import com.wanderersquests.WanderersQuestsMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class ModStructures {
	public static StructureType<NomadCabinStructure> NOMAD_CABIN;
	public static StructurePieceType NOMAD_CABIN_PIECE;

	private ModStructures() {
	}

	public static void register() {
		NOMAD_CABIN_PIECE = Registry.register(
				BuiltInRegistries.STRUCTURE_PIECE,
				WanderersQuestsMod.id("nomad_cabin_piece"),
				NomadCabinStructurePiece::new
		);
		NOMAD_CABIN = Registry.register(
				BuiltInRegistries.STRUCTURE_TYPE,
				WanderersQuestsMod.id("nomad_cabin"),
				() -> NomadCabinStructure.CODEC
		);
	}
}
