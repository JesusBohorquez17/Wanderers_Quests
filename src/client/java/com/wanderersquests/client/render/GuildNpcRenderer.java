package com.wanderersquests.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wanderersquests.client.ClientQuestCache;
import com.wanderersquests.entity.BiomeClimate;
import com.wanderersquests.entity.GuildNpcEntity;
import com.wanderersquests.entity.NpcArchetype;
//? if >=1.21.2 {
/*import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.phys.Vec3;*/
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
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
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
	private static final double MAX_NAMETAG_DISTANCE_SQR = 16.0D * 16.0D;
	private static final int COLOR_READY_GOLD = 0xFFFFAA00;
	private static final int COLOR_AVAILABLE_YELLOW = 0xFFFFFF55;
	private static final int COLOR_OUTLINE_DARK = 0xFF221600;
	private static final int COLOR_SUBTITLE_TEXT = 0xFFD0D4DC;

	public GuildNpcRenderer(EntityRendererProvider.Context context) {
		//? if >=1.21.2 {
		/*super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);*/
		//?} else {
		super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		this.model.setAllVisible(true);
		//?}
		// Remove ItemInHandLayer added by HumanoidMobRenderer so held items never render on Guild NPCs
		this.layers.removeIf(layer -> layer instanceof ItemInHandLayer);
		this.addLayer(new GuildNpcRoleOverlayLayer(this));
		this.addLayer(new GuildNpcAccessoriesLayer(this, context.getModelSet()));
	}

	//? if >=1.21.2 {
	/*public static class GuildNpcRenderState extends HumanoidRenderState {
		public NpcArchetype archetype = NpcArchetype.EXPLORER;
		public BiomeClimate biomeClimate = BiomeClimate.TEMPERATE;
		public UUID entityUuid = new UUID(0L, 0L);
		public long levelGameTime = 0L;
		public boolean hasVisibleNameTag = false;
	}

	@Override
	public GuildNpcRenderState createRenderState() {
		return new GuildNpcRenderState();
	}

	@Override
	protected boolean shouldShowName(GuildNpcEntity entity, double distanceToCameraSq) {
		if (entity.isInvisible()) {
			return false;
		}
		return super.shouldShowName(entity, distanceToCameraSq) || distanceToCameraSq <= MAX_NAMETAG_DISTANCE_SQR;
	}

	@Override
	public void extractRenderState(GuildNpcEntity entity, GuildNpcRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.archetype = entity.getArchetype();
		state.biomeClimate = entity.getBiomeClimate();
		state.entityUuid = entity.getUUID();
		state.levelGameTime = entity.level().getGameTime();
		state.hasVisibleNameTag = state.nameTag != null;
	}

	@Override
	public ResourceLocation getTextureLocation(GuildNpcRenderState state) {
		return state.biomeClimate.getBaseTextureLocation();
	}

	@Override
	protected void renderNameTag(
			GuildNpcRenderState state,
			Component displayName,
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight
	) {
		Vec3 attachment = state.nameTagAttachment;
		if (attachment == null) {
			return;
		}
		renderGuildNameTag(
				displayName,
				state.archetype,
				state.biomeClimate,
				state.distanceToCameraSq,
				attachment.x,
				attachment.y + 0.5D,
				attachment.z,
				!state.isDiscrete,
				poseStack,
				buffer,
				packedLight
		);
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
	protected boolean shouldShowName(GuildNpcEntity entity) {
		if (entity.isInvisible()) {
			return false;
		}
		return super.shouldShowName(entity)
				|| this.entityRenderDispatcher.distanceToSqr(entity) <= MAX_NAMETAG_DISTANCE_SQR;
	}

	@Override
	public ResourceLocation getTextureLocation(GuildNpcEntity entity) {
		return entity.getBiomeClimate().getBaseTextureLocation();
	}

	@Override
	protected void renderNameTag(
			GuildNpcEntity entity,
			Component displayName,
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight,
			float partialTick
	) {
		renderGuildNameTag(
				displayName,
				entity.getArchetype(),
				entity.getBiomeClimate(),
				this.entityRenderDispatcher.distanceToSqr(entity),
				0.0D,
				entity.getBbHeight() + 0.5D,
				0.0D,
				!entity.isDiscrete(),
				poseStack,
				buffer,
				packedLight
		);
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

	private void renderGuildNameTag(
			Component displayName,
			NpcArchetype archetype,
			BiomeClimate biomeClimate,
			double distanceToCameraSqr,
			double offsetX,
			double offsetY,
			double offsetZ,
			boolean seeThrough,
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight
	) {
		if (distanceToCameraSqr > 4096.0D) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui) {
			return;
		}

		NpcArchetype safeRole = archetype == null ? NpcArchetype.EXPLORER : archetype;
		BiomeClimate safeClimate = biomeClimate == null ? BiomeClimate.TEMPERATE : biomeClimate;

		Component coloredName = displayName.copy().withStyle(style -> style.withColor(safeRole.getNameColorRgb()));
		Component subtitle = Component.translatable(
				"npc.wanderers_quests.nametag.subtitle",
				safeRole.getTitleDisplayName(),
				safeClimate.getDisplayName()
		);

		Font font = this.getFont();
		float bgOpacity = mc.options.getBackgroundOpacity(0.25F);
		int bgColor = (int) (bgOpacity * 255.0F) << 24;

		poseStack.pushPose();
		poseStack.translate(offsetX, offsetY + 0.14D, offsetZ);
		poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());

		// Main specialty-colored NameTag
		poseStack.pushPose();
		poseStack.scale(0.025F, -0.025F, 0.025F);
		Matrix4f nameMatrix = poseStack.last().pose();
		float nameX = -font.width(coloredName) / 2.0F;
		int mainColor = 0xFF000000 | (safeRole.getNameColorRgb() & 0xFFFFFF);
		font.drawInBatch(
				coloredName,
				nameX,
				0.0F,
				mainColor,
				false,
				nameMatrix,
				buffer,
				seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL,
				bgColor,
				packedLight
		);
		if (seeThrough) {
			font.drawInBatch(
					coloredName,
					nameX,
					0.0F,
					mainColor,
					false,
					nameMatrix,
					buffer,
					Font.DisplayMode.NORMAL,
					0,
					packedLight
			);
		}
		poseStack.popPose();

		// Discreet smaller subtitle below: [Role • Climate]
		poseStack.pushPose();
		poseStack.translate(0.0D, -0.24D, 0.0D);
		poseStack.scale(0.0175F, -0.0175F, 0.0175F);
		Matrix4f subMatrix = poseStack.last().pose();
		float subX = -font.width(subtitle) / 2.0F;
		font.drawInBatch(
				subtitle,
				subX,
				0.0F,
				COLOR_SUBTITLE_TEXT,
				false,
				subMatrix,
				buffer,
				seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL,
				bgColor,
				packedLight
		);
		if (seeThrough) {
			font.drawInBatch(
					subtitle,
					subX,
					0.0F,
					COLOR_SUBTITLE_TEXT,
					false,
					subMatrix,
					buffer,
					Font.DisplayMode.NORMAL,
					0,
					packedLight
			);
		}
		poseStack.popPose();

		poseStack.popPose();
	}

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
		float yOffset = entityHeight + (hasVisibleNameTag ? 1.05F : 0.62F) + bob;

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
