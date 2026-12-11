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
 * across the entire lifetime of the world.
 */
public final class VillageChiefSavedData extends SavedData {
	private static final String DATA_NAME = "wanderers_quests_village_chiefs";
	private static final String NBT_EVALUATED_VILLAGES = "evaluated_villages";

	private final Set<Long> evaluatedVillageChunks;

	public VillageChiefSavedData() {
		this.evaluatedVillageChunks = new HashSet<>();
	}

	private VillageChiefSavedData(Set<Long> evaluatedVillageChunks) {
		this.evaluatedVillageChunks = new HashSet<>(evaluatedVillageChunks);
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

	public int getEvaluatedCount() {
		return evaluatedVillageChunks.size();
	}

	private List<Long> getEvaluatedKeysList() {
		return new ArrayList<>(evaluatedVillageChunks);
	}

	private static VillageChiefSavedData fromKeysList(List<Long> keys) {
		return new VillageChiefSavedData(keys == null ? Set.of() : new HashSet<>(keys));
	}

	//? if >=1.21.5 {
	/*private static final Codec<VillageChiefSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.listOf()
					.optionalFieldOf(NBT_EVALUATED_VILLAGES, List.of())
					.forGetter(VillageChiefSavedData::getEvaluatedKeysList)
	).apply(instance, VillageChiefSavedData::fromKeysList));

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
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		long[] packed = new long[evaluatedVillageChunks.size()];
		int i = 0;
		for (long key : evaluatedVillageChunks) {
			packed[i++] = key;
		}
		tag.putLongArray(NBT_EVALUATED_VILLAGES, packed);
		return tag;
	}
	//?}
}
