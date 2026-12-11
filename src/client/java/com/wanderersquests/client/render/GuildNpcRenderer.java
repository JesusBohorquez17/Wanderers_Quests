package com.wanderersquests.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wanderersquests.client.ClientQuestCache;
import com.wanderersquests.entity.GuildNpcEntity;
//? if >=1.21.2 {
/*import com.wanderersquests.entity.NpcArchetype;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;*/
//?} else {
import net.minecraft.client.model.PlayerModel;
//?}
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.UUID;

//? if >=1.21.2 {
/*public class GuildNpcRenderer extends HumanoidMobRenderer<GuildNpcEntity, GuildNpcRenderer.GuildNpcRenderState, HumanoidModel<GuildNpcRenderer.GuildNpcRenderState>> {*/
//?} else {
public class GuildNpcRenderer extends HumanoidMobRenderer<GuildNpcEntity, PlayerModel<GuildNpcEntity>> {
//?}
	private static final double MAX_MARKER_DISTANCE_SQR = 32.0D * 32.0D;
	private static final int COLOR_READY_GOLD = 0xFFFFAA00;
	private static final int COLOR_AVAILABLE_YELLOW = 0xFFFFFF55;
	private static final int COLOR_OUTLINE_DARK = 0xFF221600;

	public GuildNpcRenderer(EntityRendererProvider.Context context) {
		//? if >=1.21.2 {
		/*super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);*/
		//?} else {
		super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		//?}
	}

	//? if >=1.21.2 {
	/*public static class GuildNpcRenderState extends HumanoidRenderState {
		public NpcArchetype archetype = NpcArchetype.EXPLORER;
		public UUID entityUuid = new UUID(0L, 0L);
		public long levelGameTime = 0L;
		public boolean hasVisibleNameTag = false;
	}

	@Override
	public GuildNpcRenderState createRenderState() {
		return new GuildNpcRenderState();
	}

	@Override
	public void extractRenderState(GuildNpcEntity entity, GuildNpcRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.archetype = entity.getArchetype();
		state.entityUuid = entity.getUUID();
		state.levelGameTime = entity.level().getGameTime();
		state.hasVisibleNameTag = entity.isCustomNameVisible() || state.nameTag != null;
	}

	@Override
	public ResourceLocation getTextureLocation(GuildNpcRenderState state) {
		return state.archetype.getTextureLocation();
	}

	@Override
	public void render(
			GuildNpcRenderState state,
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight
	) {
		super.render(state, poseStack, buffer, packedLight);
		drawQuestStatusMarker(
				state.archetype.getId(),
				state.entityUuid,
				state.levelGameTime,
				state.distanceToCameraSq,
				state.ageInTicks,
				state.boundingBoxHeight,
				state.hasVisibleNameTag,
				poseStack,
				buffer
		);
	}*/
	//?} else {
	@Override
	public ResourceLocation getTextureLocation(GuildNpcEntity entity) {
		return entity.getArchetype().getTextureLocation();
	}

	@Override
	public void render(
			GuildNpcEntity entity,
			float entityYaw,
			float partialTicks,
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight
	) {
		super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
		drawQuestStatusMarker(
				entity.getArchetype().getId(),
				entity.getUUID(),
				entity.level().getGameTime(),
				this.entityRenderDispatcher.distanceToSqr(entity),
				entity.tickCount + partialTicks,
				entity.getBbHeight(),
				entity.isCustomNameVisible() || this.shouldShowName(entity),
				poseStack,
				buffer
		);
	}
	//?}

	private void drawQuestStatusMarker(
			String archetypeId,
			UUID entityUuid,
			long gameTime,
			double distanceToCameraSqr,
			float ageInTicks,
			float entityHeight,
			boolean hasVisibleNameTag,
			PoseStack poseStack,
			MultiBufferSource buffer
	) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) {
			return;
		}
		if (distanceToCameraSqr > MAX_MARKER_DISTANCE_SQR) {
			return;
		}

		String symbol;
		int color;
		if (ClientQuestCache.hasReadyToTurnInQuest(archetypeId, entityUuid)) {
			symbol = "?";
			color = COLOR_READY_GOLD;
		} else if (ClientQuestCache.hasAcceptableQuest(archetypeId, entityUuid, gameTime)) {
			symbol = "!";
			color = COLOR_AVAILABLE_YELLOW;
		} else {
			return;
		}

		Component markerText = Component.literal(symbol).withStyle(ChatFormatting.BOLD);
		Font font = this.getFont();
		float bob = Mth.sin(ageInTicks * 0.12F) * 0.06F;
		float yOffset = entityHeight + (hasVisibleNameTag ? 0.85F : 0.62F) + bob;

		poseStack.pushPose();
		poseStack.translate(0.0F, yOffset, 0.0F);
		poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
		poseStack.scale(0.055F, -0.055F, 0.055F);

		Matrix4f matrix = poseStack.last().pose();
		float x = -font.width(markerText) / 2.0F;

		font.drawInBatch8xOutline(
				markerText.getVisualOrderText(),
				x,
				0.0F,
				color,
				COLOR_OUTLINE_DARK,
				matrix,
				buffer,
				LightTexture.FULL_BRIGHT
		);

		poseStack.popPose();
	}
}
