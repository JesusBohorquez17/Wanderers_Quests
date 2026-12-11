package com.wanderersquests.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wanderersquests.config.ModConfig;
import com.wanderersquests.entity.GuildNpcEntity;
//? if >=1.21.2 {
/*import net.minecraft.client.model.HumanoidModel;*/
//?} else {
import net.minecraft.client.model.PlayerModel;
//?}
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * Layer 3 of the Frontier Nomads NPC renderer: renders real 3D geometric role and climate
 * accessories (cape, crown, backpack, quiver + arrows, pauldron, map tube, satchel, hoods,
 * collars) using RenderType.entityCutoutNoCull with full ambient lighting and hurt overlay parity.
 */
//? if >=1.21.2 {
/*public class GuildNpcAccessoriesLayer
		extends RenderLayer<GuildNpcRenderer.GuildNpcRenderState, HumanoidModel<GuildNpcRenderer.GuildNpcRenderState>> {

	private final GuildNpcAccessoriesModel accessoriesModel;

	public GuildNpcAccessoriesLayer(
			RenderLayerParent<GuildNpcRenderer.GuildNpcRenderState, HumanoidModel<GuildNpcRenderer.GuildNpcRenderState>> parent,
			EntityModelSet modelSet
	) {
		super(parent);
		this.accessoriesModel = new GuildNpcAccessoriesModel(modelSet.bakeLayer(GuildNpcAccessoriesModel.LAYER_LOCATION));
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
		if (state.isInvisible || !ModConfig.get().enableNpc3dAccessories) {
			return;
		}
		this.accessoriesModel.setupPose(
				this.getParentModel(),
				state.archetype,
				state.biomeClimate,
				state.walkAnimationPos,
				state.walkAnimationSpeed,
				state.ageInTicks
		);
		VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(GuildNpcAccessoriesModel.TEXTURE_LOCATION));
		int packedOverlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
		this.accessoriesModel.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay);
	}
}*/
//?} else {
public class GuildNpcAccessoriesLayer extends RenderLayer<GuildNpcEntity, PlayerModel<GuildNpcEntity>> {

	private final GuildNpcAccessoriesModel accessoriesModel;

	public GuildNpcAccessoriesLayer(
			RenderLayerParent<GuildNpcEntity, PlayerModel<GuildNpcEntity>> parent,
			EntityModelSet modelSet
	) {
		super(parent);
		this.accessoriesModel = new GuildNpcAccessoriesModel(modelSet.bakeLayer(GuildNpcAccessoriesModel.LAYER_LOCATION));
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
		if (entity.isInvisible() || !ModConfig.get().enableNpc3dAccessories) {
			return;
		}
		this.accessoriesModel.setupPose(
				this.getParentModel(),
				entity.getArchetype(),
				entity.getBiomeClimate(),
				limbSwing,
				limbSwingAmount,
				ageInTicks
		);
		VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(GuildNpcAccessoriesModel.TEXTURE_LOCATION));
		int packedOverlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
		this.accessoriesModel.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay);
	}
}
//?}
