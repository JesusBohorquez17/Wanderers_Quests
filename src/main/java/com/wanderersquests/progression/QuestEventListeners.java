package com.wanderersquests.progression;

import com.wanderersquests.config.ModConfig;
import com.wanderersquests.quest.ObjectiveType;
import com.wanderersquests.quest.QuestDefinition;
import com.wanderersquests.quest.QuestManager;
import com.wanderersquests.quest.QuestObjective;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class QuestEventListeners {
	public static final double BOSS_COOP_RADIUS_BLOCKS = 48.0D;
	private static final double BOSS_COOP_RADIUS_SQR = BOSS_COOP_RADIUS_BLOCKS * BOSS_COOP_RADIUS_BLOCKS;
	private static final long RECENT_BOSS_DAMAGE_TICKS = 6000L;
	private static final int INVENTORY_CHECK_INTERVAL_TICKS = 10;
	private static final int DAMAGE_CACHE_CLEANUP_INTERVAL_TICKS = 600;

	private static final Map<UUID, Map<UUID, Long>> RECENT_BOSS_DAMAGE = new HashMap<>();

	private QuestEventListeners() {
	}

	public static void register() {
		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register(QuestEventListeners::onAfterKilledOtherEntity);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(QuestEventListeners::onAfterLivingDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register(QuestEventListeners::onAfterLivingDeath);
		ServerTickEvents.END_SERVER_TICK.register(QuestEventListeners::onEndServerTick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RECENT_BOSS_DAMAGE.clear());
	}

	private static void onAfterKilledOtherEntity(ServerLevel level, Entity killerEntity, LivingEntity killedEntity) {
		ServerPlayer killer = resolveResponsiblePlayer(killerEntity);
		if (killer == null) {
			return;
		}
		advanceKillObjectives(killer, killedEntity, ObjectiveType.KILL_ENTITY);
	}

	private static void onAfterLivingDamage(
			LivingEntity entity,
			DamageSource source,
			float baseDamageTaken,
			float damageTaken,
			boolean blocked
	) {
		if (!(entity.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		if (damageTaken <= 0.0F && (blocked || baseDamageTaken <= 0.0F)) {
			return;
		}

		ServerPlayer attacker = resolveResponsiblePlayer(source.getEntity());
		if (attacker == null) {
			attacker = resolveResponsiblePlayer(source.getDirectEntity());
		}
		if (attacker == null) {
			return;
		}

		if (!isConfiguredBossEntity(entity)) {
			return;
		}

		RECENT_BOSS_DAMAGE
				.computeIfAbsent(entity.getUUID(), id -> new HashMap<>())
				.put(attacker.getUUID(), serverLevel.getGameTime());
	}

	private static void onAfterLivingDeath(LivingEntity diedEntity, DamageSource damageSource) {
		if (!(diedEntity.level() instanceof ServerLevel serverLevel)) {
			return;
		}

		Map<UUID, Long> damagers = RECENT_BOSS_DAMAGE.remove(diedEntity.getUUID());
		if (!isConfiguredBossEntity(diedEntity)) {
			return;
		}

		ServerPlayer directKiller = resolveResponsiblePlayer(damageSource.getEntity());
		if (directKiller == null) {
			directKiller = resolveResponsiblePlayer(damageSource.getDirectEntity());
		}

		long currentGameTime = serverLevel.getGameTime();
		for (ServerPlayer player : serverLevel.getServer().getPlayerList().getPlayers()) {
			boolean isDirectKiller = directKiller != null && directKiller.getUUID().equals(player.getUUID());
			boolean damagedRecently = false;
			if (damagers != null) {
				Long lastHitTick = damagers.get(player.getUUID());
				damagedRecently = lastHitTick != null && (currentGameTime - lastHitTick) <= RECENT_BOSS_DAMAGE_TICKS;
			}
			boolean withinRadius = player.serverLevel() == serverLevel
					&& player.distanceToSqr(diedEntity) <= BOSS_COOP_RADIUS_SQR;

			if (isDirectKiller || damagedRecently || withinRadius) {
				advanceKillObjectives(player, diedEntity, ObjectiveType.KILL_BOSS);
			}
		}
	}

	private static void advanceKillObjectives(
			ServerPlayer player,
			LivingEntity killedEntity,
			ObjectiveType targetType
	) {
		PlayerQuestData currentData = QuestAttachments.get(player);
		if (currentData.getActiveQuests().isEmpty()) {
			return;
		}

		PlayerQuestData data = null;
		boolean changed = false;

		for (int qIdx = 0; qIdx < currentData.getActiveQuests().size(); qIdx++) {
			ActiveQuest probe = currentData.getActiveQuests().get(qIdx);
			Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(probe.getQuestId());
			if (optionalDef.isEmpty()) {
				continue;
			}

			QuestDefinition def = optionalDef.get();
			List<QuestObjective> objectives = def.objectives();
			boolean questMatched = false;

			for (int i = 0; i < objectives.size(); i++) {
				QuestObjective objective = objectives.get(i);
				if (objective.type() == targetType
						&& probe.getProgress(i) < objective.count()
						&& matchesEntityObjective(killedEntity, objective)) {
					questMatched = true;
					break;
				}
			}

			if (!questMatched) {
				continue;
			}

			if (data == null) {
				data = currentData.copy();
			}

			ActiveQuest mutableQuest = data.getActiveQuests().get(qIdx);
			boolean wasReady = mutableQuest.isReadyToTurnIn();
			mutableQuest.ensureObjectiveSize(objectives.size());

			for (int i = 0; i < objectives.size(); i++) {
				QuestObjective objective = objectives.get(i);
				if (objective.type() == targetType
						&& mutableQuest.getProgress(i) < objective.count()
						&& matchesEntityObjective(killedEntity, objective)) {
					mutableQuest.setProgress(i, Math.min(objective.count(), mutableQuest.getProgress(i) + 1));
					changed = true;
				}
			}

			boolean nowReady = mutableQuest.recalculateReady(def);
			if (!wasReady && nowReady) {
				QuestService.notifyReadyToTurnIn(player, def);
			}
		}

		if (changed && data != null) {
			QuestAttachments.save(player, data);
			QuestService.notifyDataChanged(player);
		}
	}

	/**
	 * Server-only crafting progress hook invoked from ResultSlotMixin on both normal click
	 * and Shift+Click (quick-move) crafting batches.
	 */
	public static void onItemCrafted(ServerPlayer player, ItemStack craftedStack, int craftedCount) {
		if (player == null || craftedStack == null || craftedStack.isEmpty() || craftedCount <= 0) {
			return;
		}

		PlayerQuestData currentData = QuestAttachments.get(player);
		if (currentData.getActiveQuests().isEmpty()) {
			return;
		}

		PlayerQuestData data = null;
		boolean changed = false;

		for (int qIdx = 0; qIdx < currentData.getActiveQuests().size(); qIdx++) {
			ActiveQuest probe = currentData.getActiveQuests().get(qIdx);
			Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(probe.getQuestId());
			if (optionalDef.isEmpty()) {
				continue;
			}

			QuestDefinition def = optionalDef.get();
			List<QuestObjective> objectives = def.objectives();
			boolean questMatched = false;

			for (int i = 0; i < objectives.size(); i++) {
				QuestObjective objective = objectives.get(i);
				if (objective.type() == ObjectiveType.CRAFT_ITEM
						&& probe.getProgress(i) < objective.count()
						&& QuestService.matchesItemObjective(craftedStack, objective)) {
					questMatched = true;
					break;
				}
			}

			if (!questMatched) {
				continue;
			}

			if (data == null) {
				data = currentData.copy();
			}

			ActiveQuest mutableQuest = data.getActiveQuests().get(qIdx);
			boolean wasReady = mutableQuest.isReadyToTurnIn();
			mutableQuest.ensureObjectiveSize(objectives.size());

			for (int i = 0; i < objectives.size(); i++) {
				QuestObjective objective = objectives.get(i);
				if (objective.type() == ObjectiveType.CRAFT_ITEM
						&& mutableQuest.getProgress(i) < objective.count()
						&& QuestService.matchesItemObjective(craftedStack, objective)) {
					int updated = Math.min(objective.count(), mutableQuest.getProgress(i) + craftedCount);
					mutableQuest.setProgress(i, updated);
					changed = true;
				}
			}

			boolean nowReady = mutableQuest.recalculateReady(def);
			if (!wasReady && nowReady) {
				QuestService.notifyReadyToTurnIn(player, def);
			}
		}

		if (changed && data != null) {
			QuestAttachments.save(player, data);
			QuestService.notifyDataChanged(player);
		}
	}

	private static void onEndServerTick(MinecraftServer server) {
		int tickCount = server.getTickCount();
		int explorationInterval = Math.max(1, ModConfig.get().explorationCheckIntervalTicks);
		boolean checkInventory = (tickCount % INVENTORY_CHECK_INTERVAL_TICKS) == 0;
		boolean checkExploration = (tickCount % explorationInterval) == 0;

		if ((tickCount % DAMAGE_CACHE_CLEANUP_INTERVAL_TICKS) == 0 && !RECENT_BOSS_DAMAGE.isEmpty()) {
			ServerLevel overworld = server.overworld();
			if (overworld != null) {
				pruneStaleBossDamage(overworld.getGameTime());
			}
		}

		if (!checkInventory && !checkExploration) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isAlive()) {
				continue;
			}

			PlayerQuestData currentData = QuestAttachments.get(player);
			if (currentData.getActiveQuests().isEmpty()) {
				continue;
			}

			if (checkInventory && hasActiveObjective(currentData, ObjectiveType.COLLECT_ITEM)) {
				QuestService.refreshAllCollectObjectives(player);
			}

			if (checkExploration && (hasIncompleteObjective(currentData, ObjectiveType.VISIT_BIOME)
					|| hasIncompleteObjective(currentData, ObjectiveType.VISIT_STRUCTURE))) {
				checkExplorationObjectives(player);
			}
		}
	}

	private static void checkExplorationObjectives(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		BlockPos pos = player.blockPosition();
		PlayerQuestData data = QuestAttachments.get(player).copy();
		boolean changed = false;

		for (ActiveQuest active : data.getActiveQuests()) {
			Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(active.getQuestId());
			if (optionalDef.isEmpty()) {
				continue;
			}

			QuestDefinition def = optionalDef.get();
			List<QuestObjective> objectives = def.objectives();
			boolean wasReady = active.isReadyToTurnIn();
			active.ensureObjectiveSize(objectives.size());

			for (int i = 0; i < objectives.size(); i++) {
				QuestObjective objective = objectives.get(i);
				if (active.getProgress(i) >= objective.count()) {
					continue;
				}

				if (objective.type() == ObjectiveType.VISIT_BIOME && matchesBiomeObjective(level, pos, objective)) {
					active.setProgress(i, objective.count());
					changed = true;
				} else if (objective.type() == ObjectiveType.VISIT_STRUCTURE && matchesStructureObjective(level, pos, objective)) {
					active.setProgress(i, objective.count());
					changed = true;
				}
			}

			boolean nowReady = active.recalculateReady(def);
			if (!wasReady && nowReady) {
				changed = true;
				QuestService.notifyReadyToTurnIn(player, def);
			}
		}

		if (changed) {
			QuestAttachments.save(player, data);
			QuestService.notifyDataChanged(player);
		}
	}

	private static boolean hasActiveObjective(PlayerQuestData data, ObjectiveType type) {
		for (ActiveQuest active : data.getActiveQuests()) {
			Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(active.getQuestId());
			if (optionalDef.isEmpty()) {
				continue;
			}
			for (QuestObjective objective : optionalDef.get().objectives()) {
				if (objective.type() == type) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean hasIncompleteObjective(PlayerQuestData data, ObjectiveType type) {
		for (ActiveQuest active : data.getActiveQuests()) {
			Optional<QuestDefinition> optionalDef = QuestManager.getInstance().getQuest(active.getQuestId());
			if (optionalDef.isEmpty()) {
				continue;
			}
			List<QuestObjective> objectives = optionalDef.get().objectives();
			for (int i = 0; i < objectives.size(); i++) {
				QuestObjective objective = objectives.get(i);
				if (objective.type() == type && active.getProgress(i) < objective.count()) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isConfiguredBossEntity(LivingEntity entity) {
		for (QuestDefinition def : QuestManager.getInstance().getAllQuests()) {
			for (QuestObjective objective : def.objectives()) {
				if (objective.type() == ObjectiveType.KILL_BOSS && matchesEntityObjective(entity, objective)) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean matchesEntityObjective(Entity entity, QuestObjective objective) {
		if (objective.isTag()) {
			TagKey<EntityType<?>> tagKey = TagKey.create(Registries.ENTITY_TYPE, objective.targetLocation());
			return entity.getType().is(tagKey);
		}
		ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		return entityId.equals(objective.targetLocation());
	}

	public static boolean matchesBiomeObjective(ServerLevel level, BlockPos pos, QuestObjective objective) {
		Holder<Biome> biomeHolder = level.getBiome(pos);
		if (objective.isTag()) {
			TagKey<Biome> tagKey = TagKey.create(Registries.BIOME, objective.targetLocation());
			return biomeHolder.is(tagKey);
		}
		return biomeHolder.is(objective.targetLocation());
	}

	public static boolean matchesStructureObjective(ServerLevel level, BlockPos pos, QuestObjective objective) {
		StructureManager structureManager = level.structureManager();
		Map<Structure, LongSet> structuresAtPos = structureManager.getAllStructuresAt(pos);
		if (structuresAtPos.isEmpty()) {
			return false;
		}

		//? if >=1.21.2 {
		/*Registry<Structure> structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);*/
		//?} else {
		Registry<Structure> structureRegistry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		//?}
		ResourceLocation targetLoc = objective.targetLocation();
		TagKey<Structure> targetTag = objective.isTag() ? TagKey.create(Registries.STRUCTURE, targetLoc) : null;

		for (Structure structure : structuresAtPos.keySet()) {
			boolean idMatches;
			if (targetTag != null) {
				idMatches = structureRegistry.wrapAsHolder(structure).is(targetTag);
			} else {
				ResourceLocation key = structureRegistry.getKey(structure);
				idMatches = targetLoc.equals(key)
						|| structureRegistry.wrapAsHolder(structure).is(TagKey.create(Registries.STRUCTURE, targetLoc));
			}

			if (!idMatches) {
				continue;
			}

			StructureStart start = structureManager.getStructureAt(pos, structure);
			if (start != null && start.isValid()) {
				return true;
			}
		}
		return false;
	}

	private static ServerPlayer resolveResponsiblePlayer(Entity entity) {
		if (entity instanceof ServerPlayer serverPlayer) {
			return serverPlayer;
		}
		if (entity instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer ownerPlayer) {
			return ownerPlayer;
		}
		if (entity instanceof OwnableEntity ownable && ownable.getOwner() instanceof ServerPlayer ownerPlayer) {
			return ownerPlayer;
		}
		return null;
	}

	private static void pruneStaleBossDamage(long currentGameTime) {
		Iterator<Map.Entry<UUID, Map<UUID, Long>>> entityIt = RECENT_BOSS_DAMAGE.entrySet().iterator();
		while (entityIt.hasNext()) {
			Map<UUID, Long> damagers = entityIt.next().getValue();
			damagers.entrySet().removeIf(entry -> (currentGameTime - entry.getValue()) > RECENT_BOSS_DAMAGE_TICKS);
			if (damagers.isEmpty()) {
				entityIt.remove();
			}
		}
	}
}
