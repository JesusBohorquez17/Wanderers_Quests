package com.wanderersquests.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wanderersquests.entity.GuildNpcEntity;
//? if >=1.21.2 {
/*import net.minecraft.client.model.HumanoidModel;*/
//?}
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Layer 2 of the Frontier Nomads 2-layer NPC renderer: draws the role-specific transparent overlay
 * (textures/entity/role_overlay_<role>.png) on a slightly inflated PlayerModel (CubeDeformation 0.18F)
 * using RenderType.entityCutoutNoCull so 3D outer layers (shoulder pauldrons, scarves, bandoliers,
 * aprons, and the Village Chief's crimson mantle & tiara) sit cleanly over the climatic base skin
 * without z-fighting, dark alpha borders, or mismatched ambient/hurt lighting.
 */
//? if >=1.21.2 {
/*public class GuildNpcRoleOverlayLayer
		extends RenderLayer<GuildNpcRenderer.GuildNpcRenderState, HumanoidModel<GuildNpcRenderer.GuildNpcRenderState>> {

	private static final CubeDeformation OVERLAY_DEFORMATION = new CubeDeformation(0.18F);
	private final HumanoidModel<GuildNpcRenderer.GuildNpcRenderState> overlayModel;

	public GuildNpcRoleOverlayLayer(
			RenderLayerParent<GuildNpcRenderer.GuildNpcRenderState, HumanoidModel<GuildNpcRenderer.GuildNpcRenderState>> parent
	) {
		super(parent);
		this.overlayModel = new HumanoidModel<>(
				LayerDefinition.create(PlayerModel.createMesh(OVERLAY_DEFORMATION, false), 64, 64).bakeRoot()
		);
	}

	@Override
	public void render(
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight,
			GuildNpcRenderer.GuildNpcRenderState state,
			float yRot,
			float xRot
	) {
		if (state.isInvisible || state.archetype == null) {
			return;
		}
		ResourceLocation overlayTexture = state.archetype.getRoleOverlayTextureLocation();
		this.overlayModel.setupAnim(state);
		VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(overlayTexture));
		int packedOverlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
		this.overlayModel.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay);
	}
}*/
//?} else {
public class GuildNpcRoleOverlayLayer extends RenderLayer<GuildNpcEntity, PlayerModel<GuildNpcEntity>> {

	private static final CubeDeformation OVERLAY_DEFORMATION = new CubeDeformation(0.18F);
	private final PlayerModel<GuildNpcEntity> overlayModel;

	public GuildNpcRoleOverlayLayer(RenderLayerParent<GuildNpcEntity, PlayerModel<GuildNpcEntity>> parent) {
		super(parent);
		this.overlayModel = new PlayerModel<>(
				LayerDefinition.create(PlayerModel.createMesh(OVERLAY_DEFORMATION, false), 64, 64).bakeRoot(),
				false
		);
		this.overlayModel.setAllVisible(true);
	}

	@Override
	public void render(
			PoseStack poseStack,
			MultiBufferSource buffer,
			int packedLight,
			GuildNpcEntity entity,
			float limbSwing,
			float limbSwingAmount,
			float partialTicks,
			float ageInTicks,
			float netHeadYaw,
			float headPitch
	) {
		if (entity.isInvisible()) {
			return;
		}
		ResourceLocation overlayTexture = entity.getArchetype().getRoleOverlayTextureLocation();
		this.getParentModel().copyPropertiesTo(this.overlayModel);
		this.overlayModel.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTicks);
		this.overlayModel.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
		VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(overlayTexture));
		int packedOverlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
		this.overlayModel.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay);
	}
}
//?}
