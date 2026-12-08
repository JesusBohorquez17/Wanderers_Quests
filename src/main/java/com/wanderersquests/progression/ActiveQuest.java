package com.wanderersquests.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestObjective;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;

public final class ActiveQuest {
	public static final Codec<ActiveQuest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("quest_id").forGetter(ActiveQuest::getQuestId),
			Codec.INT.listOf().fieldOf("objective_progress").forGetter(ActiveQuest::getObjectiveProgressAsList),
			Codec.LONG.fieldOf("accepted_game_time").forGetter(ActiveQuest::getAcceptedGameTime),
			Codec.BOOL.optionalFieldOf("ready_to_turn_in", false).forGetter(ActiveQuest::isReadyToTurnIn)
	).apply(instance, ActiveQuest::fromCodec));

	private final ResourceLocation questId;
	private int[] objectiveProgress;
	private final long acceptedGameTime;
	private boolean readyToTurnIn;

	public ActiveQuest(ResourceLocation questId, int[] objectiveProgress, long acceptedGameTime, boolean readyToTurnIn) {
		this.questId = questId;
		this.objectiveProgress = objectiveProgress == null ? new int[0] : objectiveProgress.clone();
		this.acceptedGameTime = acceptedGameTime;
		this.readyToTurnIn = readyToTurnIn;
	}

	private static ActiveQuest fromCodec(
			ResourceLocation questId,
			List<Integer> progressList,
			long acceptedGameTime,
			boolean readyToTurnIn
	) {
		int[] arr = new int[progressList.size()];
		for (int i = 0; i < progressList.size(); i++) {
			arr[i] = Math.max(0, progressList.get(i));
		}
		return new ActiveQuest(questId, arr, acceptedGameTime, readyToTurnIn);
	}

	public ResourceLocation getQuestId() {
		return questId;
	}

	public int[] getObjectiveProgress() {
		return objectiveProgress.clone();
	}

	public List<Integer> getObjectiveProgressAsList() {
		return Arrays.stream(objectiveProgress).boxed().toList();
	}

	public int getProgress(int objectiveIndex) {
		if (objectiveIndex < 0 || objectiveIndex >= objectiveProgress.length) {
			return 0;
		}
		return objectiveProgress[objectiveIndex];
	}

	public void setProgress(int objectiveIndex, int value) {
		ensureObjectiveSize(objectiveIndex + 1);
		objectiveProgress[objectiveIndex] = Math.max(0, value);
	}

	public void ensureObjectiveSize(int requiredSize) {
		if (objectiveProgress.length < requiredSize) {
			objectiveProgress = Arrays.copyOf(objectiveProgress, requiredSize);
		}
	}

	public long getAcceptedGameTime() {
		return acceptedGameTime;
	}

	public boolean isReadyToTurnIn() {
		return readyToTurnIn;
	}

	public void setReadyToTurnIn(boolean readyToTurnIn) {
		this.readyToTurnIn = readyToTurnIn;
	}

	public boolean recalculateReady(QuestDefinition definition) {
		List<QuestObjective> objectives = definition.objectives();
		ensureObjectiveSize(objectives.size());
		boolean allComplete = true;
		for (int i = 0; i < objectives.size(); i++) {
			int targetCount = objectives.get(i).count();
			if (objectiveProgress[i] > targetCount) {
				objectiveProgress[i] = targetCount;
			}
			if (objectiveProgress[i] < targetCount) {
				allComplete = false;
			}
		}
		this.readyToTurnIn = allComplete;
		return allComplete;
	}

	public ActiveQuest copy() {
		return new ActiveQuest(questId, objectiveProgress, acceptedGameTime, readyToTurnIn);
	}
}
