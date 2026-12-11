package com.wanderersquests.entity;

import com.wanderersquests.config.ModConfig;
import com.wanderersquests.item.ModItems;
import com.wanderersquests.network.ModNetworking;
import com.wanderersquests.progression.PlayerQuestData;
import com.wanderersquests.progression.QuestAttachments;
import com.wanderersquests.progression.QuestService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
//? if >=1.21.2 {
/*import net.minecraft.world.entity.EntitySpawnReason;*/
//?} else {
import net.minecraft.world.entity.MobSpawnType;
//?}
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class GuildNpcEntity extends PathfinderMob {
	public static final int HOME_WANDER_RADIUS = 8;

	private static final String NBT_ARCHETYPE = "Archetype";
	private static final String NBT_BIOME_VARIANT = "BiomeVariant";
	private static final String NBT_HOME_X = "HomeX";
	private static final String NBT_HOME_Y = "HomeY";
	private static final String NBT_HOME_Z = "HomeZ";

	private static final EntityDataAccessor<String> DATA_ARCHETYPE =
			SynchedEntityData.defineId(GuildNpcEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<String> DATA_BIOME_VARIANT =
			SynchedEntityData.defineId(GuildNpcEntity.class, EntityDataSerializers.STRING);

	@Nullable
	private BlockPos homePos;
	private boolean chiefBatchRegistered = false;
	private boolean needsLegacyClimateInit = false;
	private boolean appearanceApplied = false;

	public GuildNpcEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
		super(entityType, level);
		this.setPersistenceRequired();
		this.setCanPickUpLoot(false);
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			this.setDropChance(slot, 0.0F);
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0D)
				.add(Attributes.MOVEMENT_SPEED, 0.25D)
				.add(Attributes.FOLLOW_RANGE, 16.0D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ARCHETYPE, NpcArchetype.EXPLORER.getId());
		builder.define(DATA_BIOME_VARIANT, BiomeClimate.TEMPERATE.getId());
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new MoveTowardsRestrictionGoal(this, 1.0D));
		this.goalSelector.addGoal(2, new HomeBoundedStrollGoal(this, 0.8D));
		this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
	}

	@Override
	@Nullable
	public SpawnGroupData finalizeSpawn(
			ServerLevelAccessor level,
			DifficultyInstance difficulty,
			//? if >=1.21.2 {
			/*EntitySpawnReason spawnType,*/
			//?} else {
			MobSpawnType spawnType,
			//?}
			@Nullable SpawnGroupData spawnGroupData
	) {
		SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
		//? if >=1.21.2 {
		/*if (spawnType == EntitySpawnReason.STRUCTURE) {*/
		//?} else {
		if (spawnType == MobSpawnType.STRUCTURE) {
		//?}
			this.setArchetype(NpcArchetype.pickBalancedForPosition(this.blockPosition()));
		}
		if (this.homePos == null) {
			this.setHomePos(this.blockPosition());
		}
		if (ModConfig.get().enableBiomeAdaptation) {
			this.setBiomeClimate(BiomeClimate.fromBiome(level.getBiome(this.blockPosition())));
		} else {
			this.setBiomeClimate(BiomeClimate.TEMPERATE);
		}
		this.clearHeldItems();
		this.applyAppearanceFromConfig();
		this.setPersistenceRequired();
		return data;
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide()) {
			if (this.homePos == null) {
				this.setHomePos(this.blockPosition());
			}
			if (this.needsLegacyClimateInit) {
				this.needsLegacyClimateInit = false;
				if (ModConfig.get().enableBiomeAdaptation) {
					this.setBiomeClimate(BiomeClimate.fromBiome(this.level().getBiome(this.blockPosition())));
				} else {
					this.setBiomeClimate(BiomeClimate.TEMPERATE);
				}
			}
			if (!this.appearanceApplied) {
				this.applyAppearanceFromConfig();
			}
			if (!this.chiefBatchRegistered && this.getArchetype().isVillageChief()) {
				QuestService.ensureVillageChiefBatchRegistered(this.level().registryAccess(), this.getUUID());
				this.chiefBatchRegistered = true;
			}
		}
	}

	public NpcArchetype getArchetype() {
		return NpcArchetype.fromIdOrDefault(this.entityData.get(DATA_ARCHETYPE));
	}

	public void setArchetype(NpcArchetype archetype) {
		NpcArchetype resolved = archetype == null ? NpcArchetype.EXPLORER : archetype;
		this.entityData.set(DATA_ARCHETYPE, resolved.getId());
		if (!this.level().isClientSide()) {
			this.applyAppearanceFromConfig();
		}
	}

	public BiomeClimate getBiomeClimate() {
		return BiomeClimate.fromIdOrDefault(this.entityData.get(DATA_BIOME_VARIANT));
	}

	public void setBiomeClimate(BiomeClimate climate) {
		BiomeClimate resolved = climate == null ? BiomeClimate.TEMPERATE : climate;
		this.entityData.set(DATA_BIOME_VARIANT, resolved.getId());
		this.needsLegacyClimateInit = false;
	}

	public void applyAppearanceFromConfig() {
		if (this.level().isClientSide()) {
			return;
		}
		ModConfig config = ModConfig.get();
		NpcArchetype role = getArchetype();

		// 1. Imposing native scale (idempotent via setBaseValue; never stacks across reloads)
		AttributeInstance scaleAttr = this.getAttribute(Attributes.SCALE);
		if (scaleAttr != null) {
			if (config.enableNpcImposingScale) {
				double targetScale = (role == NpcArchetype.HUNTER || role == NpcArchetype.VILLAGE_CHIEF)
						? config.npcImposingScale
						: config.npcSpecialistScale;
				scaleAttr.setBaseValue(targetScale);
			} else {
				scaleAttr.setBaseValue(1.0D);
			}
		}

		// 2. Always keep both hands empty (cosmetic held items removed; 3D accessories render instead)
		this.setCanPickUpLoot(false);
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			this.setDropChance(slot, 0.0F);
		}
		this.clearHeldItems();

		this.appearanceApplied = true;
	}

	private void clearHeldItems() {
		this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
	}

	@Nullable
	public BlockPos getHomePos() {
		return homePos;
	}

	public void setHomePos(BlockPos pos) {
		if (pos != null) {
			this.homePos = pos.immutable();
			this.restrictTo(this.homePos, HOME_WANDER_RADIUS);
		}
	}

	@Override
	protected Component getTypeName() {
		return getArchetype().getStyledDisplayName();
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	//? if >=1.21.2 {
	/*@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (ModConfig.get().npcInvulnerable || getArchetype().isVillageChief()) {
			return true;
		}
		return super.isInvulnerableTo(level, source);
	}*/
	//?} else {
	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (ModConfig.get().npcInvulnerable || getArchetype().isVillageChief()) {
			return true;
		}
		return super.isInvulnerableTo(source);
	}
	//?}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}

		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		if (player instanceof ServerPlayer serverPlayer) {
			if (this.homePos == null) {
				this.setHomePos(this.blockPosition());
			}

			grantStarterJournalIfEligible(serverPlayer);

			this.getLookControl().setLookAt(serverPlayer, 30.0F, 30.0F);
			this.level().playSound(
					null,
					this.getX(),
					this.getY(),
					this.getZ(),
					SoundEvents.BOOK_PAGE_TURN,
					SoundSource.NEUTRAL,
					0.9F,
					1.05F
			);

			List<ResourceLocation> offers = this.getArchetype().isVillageChief()
					? QuestService.getOrGenerateVillageChiefOffers(serverPlayer, this.getUUID())
					: QuestService.generateOffers(
							serverPlayer,
							this.getArchetype().getId(),
							this.getUUID()
					);
			ModNetworking.sendOpenNpcScreen(
					serverPlayer,
					this.getId(),
					this.getUUID(),
					this.getArchetype().getId(),
					this.getDisplayName(),
					offers
			);
		}

		return InteractionResult.CONSUME;
	}

	private static void grantStarterJournalIfEligible(ServerPlayer player) {
		PlayerQuestData data = QuestAttachments.get(player);
		boolean firstTime = data.getActiveQuests().isEmpty()
				&& data.getCompletedCounts().isEmpty()
				&& data.getReputation() == 0;
		if (!firstTime) {
			return;
		}
		if (player.getInventory().contains(stack -> stack.is(ModItems.QUEST_JOURNAL))) {
			return;
		}

		ItemStack journal = new ItemStack(ModItems.QUEST_JOURNAL);
		if (!player.getInventory().add(journal)) {
			player.drop(journal, false);
		}
		player.sendSystemMessage(
				Component.translatable("item.wanderers_quests.quest_journal.received_first_time")
						.withStyle(ChatFormatting.GOLD)
		);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag compound) {
		super.addAdditionalSaveData(compound);
		compound.putString(NBT_ARCHETYPE, getArchetype().getId());
		compound.putString(NBT_BIOME_VARIANT, getBiomeClimate().getId());
		if (this.homePos != null) {
			compound.putInt(NBT_HOME_X, this.homePos.getX());
			compound.putInt(NBT_HOME_Y, this.homePos.getY());
			compound.putInt(NBT_HOME_Z, this.homePos.getZ());
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag compound) {
		super.readAdditionalSaveData(compound);
		//? if >=1.21.5 {
		/*if (compound.contains(NBT_ARCHETYPE)) {
			setArchetype(NpcArchetype.fromIdOrDefault(compound.getStringOr(NBT_ARCHETYPE, NpcArchetype.EXPLORER.getId())));
		}
		if (compound.contains(NBT_BIOME_VARIANT)) {
			setBiomeClimate(BiomeClimate.fromIdOrDefault(compound.getStringOr(NBT_BIOME_VARIANT, BiomeClimate.TEMPERATE.getId())));
		} else {
			this.needsLegacyClimateInit = true;
		}
		if (compound.contains(NBT_HOME_X) && compound.contains(NBT_HOME_Y) && compound.contains(NBT_HOME_Z)) {
			setHomePos(new BlockPos(
					compound.getIntOr(NBT_HOME_X, 0),
					compound.getIntOr(NBT_HOME_Y, 0),
					compound.getIntOr(NBT_HOME_Z, 0)
			));
		}*/
		//?} else {
		if (compound.contains(NBT_ARCHETYPE, Tag.TAG_STRING)) {
			setArchetype(NpcArchetype.fromIdOrDefault(compound.getString(NBT_ARCHETYPE)));
		}
		if (compound.contains(NBT_BIOME_VARIANT, Tag.TAG_STRING)) {
			setBiomeClimate(BiomeClimate.fromIdOrDefault(compound.getString(NBT_BIOME_VARIANT)));
		} else {
			this.needsLegacyClimateInit = true;
		}
		if (compound.contains(NBT_HOME_X, Tag.TAG_INT)
				&& compound.contains(NBT_HOME_Y, Tag.TAG_INT)
				&& compound.contains(NBT_HOME_Z, Tag.TAG_INT)) {
			setHomePos(new BlockPos(
					compound.getInt(NBT_HOME_X),
					compound.getInt(NBT_HOME_Y),
					compound.getInt(NBT_HOME_Z)
			));
		}
		//?}
		this.clearHeldItems();
		this.appearanceApplied = false;
		this.setPersistenceRequired();
	}

	private static final class HomeBoundedStrollGoal extends WaterAvoidingRandomStrollGoal {
		private final GuildNpcEntity npc;

		private HomeBoundedStrollGoal(GuildNpcEntity npc, double speedModifier) {
			super(npc, speedModifier);
			this.npc = npc;
		}

		@Override
		@Nullable
		protected Vec3 getPosition() {
			BlockPos home = npc.getHomePos();
			if (home == null) {
				return super.getPosition();
			}

			Vec3 homeVec = Vec3.atBottomCenterOf(home);
			double maxDistSqr = (double) (HOME_WANDER_RADIUS * HOME_WANDER_RADIUS);

			if (npc.distanceToSqr(homeVec) > maxDistSqr) {
				return DefaultRandomPos.getPosTowards(npc, 6, 4, homeVec, Math.PI / 2.0D);
			}

			Vec3 candidate = super.getPosition();
			if (candidate != null && candidate.distanceToSqr(homeVec) <= maxDistSqr) {
				return candidate;
			}
			return DefaultRandomPos.getPosTowards(npc, 5, 3, homeVec, Math.PI / 2.0D);
		}
	}
}
