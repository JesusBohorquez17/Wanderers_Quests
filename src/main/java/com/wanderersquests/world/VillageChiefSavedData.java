package com.wanderersquests.world;

//? if >=1.21.5 {
/*import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.saveddata.SavedDataType;*/
//?} else {
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
//?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Persists the origin ChunkPos (as packed long keys) of every Overworld village (#minecraft:village)
 * already evaluated for the 8% Village Chief spawn roll so each village is rolled strictly once
 * across the entire lifetime of the world, plus any village whose Chief's Hall placement is
 * temporarily deferred while surrounding chunks finish loading.
 */
public final class VillageChiefSavedData extends SavedData {
	private static final String DATA_NAME = "wanderers_quests_village_chiefs";
	private static final String NBT_EVALUATED_VILLAGES = "evaluated_villages";
	private static final String NBT_PENDING_CHIEF_HALLS = "pending_chief_halls";

	private final Set<Long> evaluatedVillageChunks;
	private final Set<Long> pendingChiefHallChunks;

	public VillageChiefSavedData() {
		this.evaluatedVillageChunks = new HashSet<>();
		this.pendingChiefHallChunks = new HashSet<>();
	}

	private VillageChiefSavedData(Set<Long> evaluatedVillageChunks, Set<Long> pendingChiefHallChunks) {
		this.evaluatedVillageChunks = new HashSet<>(evaluatedVillageChunks);
		this.pendingChiefHallChunks = new HashSet<>(pendingChiefHallChunks);
	}

	public boolean isEvaluated(ChunkPos originChunk) {
		return originChunk != null && evaluatedVillageChunks.contains(originChunk.toLong());
	}

	/**
	 * Marks a village origin chunk as evaluated.
	 * @return {@code true} if this village was NOT previously evaluated and is now newly recorded;
	 *         {@code false} if it was already evaluated before.
	 */
	public boolean tryMarkEvaluated(ChunkPos originChunk) {
		if (originChunk == null) {
			return false;
		}
		boolean added = evaluatedVillageChunks.add(originChunk.toLong());
		if (added) {
			this.setDirty();
		}
		return added;
	}

	public boolean isPendingChiefHall(ChunkPos originChunk) {
		return originChunk != null && pendingChiefHallChunks.contains(originChunk.toLong());
	}

	public void markPendingChiefHall(ChunkPos originChunk) {
		if (originChunk == null) {
			return;
		}
		long key = originChunk.toLong();
		boolean changed = evaluatedVillageChunks.add(key);
		if (pendingChiefHallChunks.add(key)) {
			changed = true;
		}
		if (changed) {
			this.setDirty();
		}
	}

	public void clearPendingChiefHall(ChunkPos originChunk) {
		if (originChunk == null) {
			return;
		}
		if (pendingChiefHallChunks.remove(originChunk.toLong())) {
			this.setDirty();
		}
	}

	public int getEvaluatedCount() {
		return evaluatedVillageChunks.size();
	}

	private List<Long> getEvaluatedKeysList() {
		return new ArrayList<>(evaluatedVillageChunks);
	}

	private List<Long> getPendingKeysList() {
		return new ArrayList<>(pendingChiefHallChunks);
	}

	private static VillageChiefSavedData fromKeysLists(List<Long> evaluated, List<Long> pending) {
		return new VillageChiefSavedData(
				evaluated == null ? Set.of() : new HashSet<>(evaluated),
				pending == null ? Set.of() : new HashSet<>(pending)
		);
	}

	//? if >=1.21.5 {
	/*private static final Codec<VillageChiefSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.listOf()
					.optionalFieldOf(NBT_EVALUATED_VILLAGES, List.of())
					.forGetter(VillageChiefSavedData::getEvaluatedKeysList),
			Codec.LONG.listOf()
					.optionalFieldOf(NBT_PENDING_CHIEF_HALLS, List.of())
					.forGetter(VillageChiefSavedData::getPendingKeysList)
	).apply(instance, VillageChiefSavedData::fromKeysLists));

	private static final SavedDataType<VillageChiefSavedData> TYPE =
			new SavedDataType<>(DATA_NAME, VillageChiefSavedData::new, CODEC, null);

	public static VillageChiefSavedData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}*/
	//?} else {
	private static final SavedData.Factory<VillageChiefSavedData> FACTORY =
			new SavedData.Factory<>(VillageChiefSavedData::new, VillageChiefSavedData::load, null);

	public static VillageChiefSavedData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	public static VillageChiefSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
		VillageChiefSavedData data = new VillageChiefSavedData();
		if (tag.contains(NBT_EVALUATED_VILLAGES)) {
			for (long key : tag.getLongArray(NBT_EVALUATED_VILLAGES)) {
				data.evaluatedVillageChunks.add(key);
			}
		}
		if (tag.contains(NBT_PENDING_CHIEF_HALLS)) {
			for (long key : tag.getLongArray(NBT_PENDING_CHIEF_HALLS)) {
				data.pendingChiefHallChunks.add(key);
			}
		}
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLongArray(NBT_EVALUATED_VILLAGES, toLongArray(evaluatedVillageChunks));
		tag.putLongArray(NBT_PENDING_CHIEF_HALLS, toLongArray(pendingChiefHallChunks));
		return tag;
	}

	private static long[] toLongArray(Set<Long> set) {
		long[] packed = new long[set.size()];
		int i = 0;
		for (long key : set) {
			packed[i++] = key;
		}
		return packed;
	}
	//?}
}
