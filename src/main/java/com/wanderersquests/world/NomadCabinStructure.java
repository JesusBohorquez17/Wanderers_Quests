package com.wanderersquests.world;

import com.mojang.serialization.MapCodec;
import com.wanderersquests.entity.NpcArchetype;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Custom Structure for wanderers_quests:explorer_camp that places a climate-adaptive
 * Frontier Nomads cabin with balanced specialist selection and smart terrain foundations.
 */
public class NomadCabinStructure extends Structure {
	public static final MapCodec<NomadCabinStructure> CODEC = simpleCodec(NomadCabinStructure::new);

	public NomadCabinStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		int surfaceY = context.chunkGenerator().getFirstOccupiedHeight(
				x,
				z,
				Heightmap.Types.WORLD_SURFACE_WG,
				context.heightAccessor(),
				context.randomState()
		);

		// Avoid placing cabins submerged below sea level
		if (surfaceY < context.chunkGenerator().getSeaLevel()) {
			return Optional.empty();
		}

		BlockPos origin = new BlockPos(x, surfaceY, z);
		Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
		NpcArchetype role = NpcArchetype.pickBalancedForPosition(origin);

		return Optional.of(new GenerationStub(origin, builder ->
				builder.addPiece(new NomadCabinStructurePiece(origin, facing, role))
		));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.NOMAD_CABIN;
	}
}
