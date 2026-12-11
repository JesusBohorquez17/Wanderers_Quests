package com.wanderersquests.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.wanderersquests.WanderersQuestsMod;
import com.wanderersquests.entity.BiomeClimate;
import com.wanderersquests.entity.NpcArchetype;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Pure vanilla geometric 3D accessories model for GuildNpcEntity.
 * Organized into independent role and climate groups copying pose from the parent HumanoidModel's
 * head, body, and leftArm. Uses a dedicated 64x64 non-overlapping UV atlas (npc_accessories_3d.png).
 */
public class GuildNpcAccessoriesModel {
	public static final ModelLayerLocation LAYER_LOCATION =
			new ModelLayerLocation(WanderersQuestsMod.id("guild_npc_accessories"), "main");
	public static final ResourceLocation TEXTURE_LOCATION =
			WanderersQuestsMod.id("textures/entity/npc_accessories_3d.png");

	private final ModelPart root;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart leftArm;

	// Role groups
	private final ModelPart chiefHeadGroup;
	private final ModelPart chiefBodyGroup;
	private final ModelPart chiefCape;
	private final ModelPart gathererBodyGroup;
	private final ModelPart hunterBodyGroup;
	private final ModelPart hunterPauldronGroup;
	private final ModelPart explorerBodyGroup;

	// Climate groups (head & body separated so Village Chief crown never collides with climate headgear)
	private final ModelPart coldHeadGroup;
	private final ModelPart coldBodyGroup;
	private final ModelPart aridHeadGroup;
	private final ModelPart humidHeadGroup;
	private final ModelPart humidBodyGroup;
	private final ModelPart temperateBodyGroup;
	private final ModelPart darkHeadGroup;
	private final ModelPart darkBodyGroup;

	public GuildNpcAccessoriesModel(ModelPart root) {
		this.root = root;
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.leftArm = root.getChild("left_arm");

		this.chiefHeadGroup = this.head.getChild("chief_crown");
		this.chiefBodyGroup = this.body.getChild("chief_body");
		this.chiefCape = this.chiefBodyGroup.getChild("chief_cape");
		this.gathererBodyGroup = this.body.getChild("gatherer_backpack");
		this.hunterBodyGroup = this.body.getChild("hunter_quiver");
		this.hunterPauldronGroup = this.leftArm.getChild("hunter_pauldron");
		this.explorerBodyGroup = this.body.getChild("explorer_gear");

		this.coldHeadGroup = this.head.getChild("climate_cold_head");
		this.coldBodyGroup = this.body.getChild("climate_cold_body");
		this.aridHeadGroup = this.head.getChild("climate_arid_head");
		this.humidHeadGroup = this.head.getChild("climate_humid_head");
		this.humidBodyGroup = this.body.getChild("climate_humid_body");
		this.temperateBodyGroup = this.body.getChild("climate_temperate_body");
		this.darkHeadGroup = this.head.getChild("climate_dark_head");
		this.darkBodyGroup = this.body.getChild("climate_dark_body");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));

		// ================================================================
		// A. ROLE 3D ACCESSORIES
		// ================================================================

		// 1. Village Chief: Rustic iron/gold 3D crown (clearance >= 0.85F above 8x8x8 head)
		PartDefinition chiefCrown = head.addOrReplaceChild(
				"chief_crown",
				CubeListBuilder.create()
						// Front & back crown bands (exact 8x2x2 UV)
						.texOffs(20, 49).addBox(-4.0F, -8.3F, -5.05F, 8, 2, 2, new CubeDeformation(0.2F))
						.texOffs(20, 49).addBox(-4.0F, -8.3F, 3.05F, 8, 2, 2, new CubeDeformation(0.2F))
						// 3 front royal crests/peaks (exact 2x2x1 UV)
						.texOffs(58, 15).addBox(-1.0F, -10.3F, -5.25F, 2, 2, 1, new CubeDeformation(0.1F))
						.texOffs(58, 15).addBox(-4.0F, -9.8F, -5.15F, 2, 2, 1)
						.texOffs(58, 15).addBox(2.0F, -9.8F, -5.15F, 2, 2, 1),
				PartPose.ZERO
		);
		// Left & right crown bands rotated 90 deg so they share the exact 8x2x2 UV without bleed
		chiefCrown.addOrReplaceChild(
				"chief_crown_sides",
				CubeListBuilder.create()
						.texOffs(20, 49).addBox(-4.0F, -8.3F, -5.05F, 8, 2, 2, new CubeDeformation(0.2F))
						.texOffs(20, 49).addBox(-4.0F, -8.3F, 3.05F, 8, 2, 2, new CubeDeformation(0.2F)),
				PartPose.rotation(0.0F, Mth.HALF_PI, 0.0F)
		);

		// Village Chief body: Ceremonial crimson cape + short pauldrons + golden chest fibula
		PartDefinition chiefBody = body.addOrReplaceChild(
				"chief_body",
				CubeListBuilder.create()
						// Two short ceremonial pauldrons
						.texOffs(10, 23).addBox(-8.3F, -0.7F, -2.0F, 4, 3, 4, new CubeDeformation(0.45F))
						.texOffs(10, 23).addBox(4.3F, -0.7F, -2.0F, 4, 3, 4, new CubeDeformation(0.45F))
						// Heraldic golden brooch/fibula on chest
						.texOffs(0, 26).addBox(-2.0F, 1.0F, -2.95F, 4, 2, 1, new CubeDeformation(0.08F)),
				PartPose.ZERO
		);
		chiefBody.addOrReplaceChild(
				"chief_cape",
				CubeListBuilder.create()
						.texOffs(0, 0).addBox(-5.0F, 0.0F, 0.0F, 10, 17, 1, new CubeDeformation(0.1F)),
				PartPose.offsetAndRotation(0.0F, 0.35F, 2.25F, 0.14F, 0.0F, 0.0F)
		);

		// 2. Gatherer: Voluminous expedition backpack + lid + bedroll + side pouches + front buckled straps
		body.addOrReplaceChild(
				"gatherer_backpack",
				CubeListBuilder.create()
						// Main backpack body (8x10x4)
						.texOffs(22, 0).addBox(-4.0F, 0.8F, 2.25F, 8, 10, 4)
						// Overlapping top flap (8x2x4 + 0.3F -> 8.6x2.6x4.6)
						.texOffs(12, 30).addBox(-4.0F, 0.3F, 2.2F, 8, 2, 4, new CubeDeformation(0.3F))
						// Rolled blanket tied on top (8x2x2 + 0.45F -> 8.9x2.9x2.9)
						.texOffs(40, 49).addBox(-4.0F, -2.2F, 3.0F, 8, 2, 2, new CubeDeformation(0.45F))
						// Two bulging side pouches
						.texOffs(0, 18).addBox(-6.1F, 4.2F, 2.7F, 2, 5, 3)
						.texOffs(0, 18).addBox(4.1F, 4.2F, 2.7F, 2, 5, 3)
						// Front leather chest straps with brass buckles
						.texOffs(58, 0).addBox(-3.5F, 0.4F, -2.95F, 2, 8, 1)
						.texOffs(58, 0).addBox(1.5F, 0.4F, -2.95F, 2, 8, 1),
				PartPose.ZERO
		);

		// 3. Hunter: Angled back quiver with 4 protruding arrows + asymmetric left-shoulder fur/fang pauldron
		PartDefinition hunterQuiver = body.addOrReplaceChild(
				"hunter_quiver",
				CubeListBuilder.create()
						.texOffs(46, 0).addBox(-1.5F, 0.0F, 0.0F, 3, 9, 3, new CubeDeformation(0.25F))
						.texOffs(20, 42).addBox(-2.0F, -0.8F, -0.5F, 4, 2, 4),
				PartPose.offsetAndRotation(0.8F, 1.4F, 2.4F, 0.05F, 0.0F, 0.42F)
		);
		hunterQuiver.addOrReplaceChild(
				"arrow_1",
				CubeListBuilder.create().texOffs(58, 9).addBox(-0.5F, -4.6F, 0.4F, 1, 5, 1),
				PartPose.rotation(-0.08F, 0.0F, -0.14F)
		);
		hunterQuiver.addOrReplaceChild(
				"arrow_2",
				CubeListBuilder.create().texOffs(58, 9).addBox(0.3F, -4.9F, 1.1F, 1, 5, 1),
				PartPose.rotation(0.06F, 0.15F, 0.05F)
		);
		hunterQuiver.addOrReplaceChild(
				"arrow_3",
				CubeListBuilder.create().texOffs(58, 9).addBox(-1.0F, -4.4F, 1.4F, 1, 5, 1),
				PartPose.rotation(0.10F, -0.10F, -0.05F)
		);
		hunterQuiver.addOrReplaceChild(
				"arrow_4",
				CubeListBuilder.create().texOffs(58, 9).addBox(0.1F, -4.2F, 1.8F, 1, 5, 1),
				PartPose.rotation(0.14F, 0.0F, 0.16F)
		);

		PartDefinition hunterPauldron = leftArm.addOrReplaceChild(
				"hunter_pauldron",
				CubeListBuilder.create()
						.texOffs(26, 23).addBox(-0.8F, -2.5F, -2.0F, 4, 3, 4, new CubeDeformation(0.55F)),
				PartPose.ZERO
		);
		hunterPauldron.addOrReplaceChild(
				"hunter_fang",
				CubeListBuilder.create()
						.texOffs(42, 14).addBox(-0.5F, -3.0F, -0.5F, 1, 3, 1, new CubeDeformation(0.08F)),
				PartPose.offsetAndRotation(2.8F, -2.2F, 0.0F, 0.0F, 0.0F, 0.42F)
		);

		// 4. Explorer: Diagonal map tube with parchment scroll + right-hip leather field satchel
		PartDefinition explorerGear = body.addOrReplaceChild("explorer_gear", CubeListBuilder.create(), PartPose.ZERO);
		explorerGear.addOrReplaceChild(
				"explorer_map_tube",
				CubeListBuilder.create()
						.texOffs(46, 12).addBox(-1.5F, 0.0F, 0.0F, 3, 9, 3)
						.texOffs(10, 18).addBox(-1.0F, -1.6F, 0.5F, 2, 2, 2),
				PartPose.offsetAndRotation(-0.6F, 1.6F, 2.4F, 0.04F, 0.0F, -0.52F)
		);
		explorerGear.addOrReplaceChild(
				"explorer_satchel",
				CubeListBuilder.create()
						.texOffs(22, 14).addBox(-1.0F, 0.0F, -2.0F, 2, 5, 4, new CubeDeformation(0.12F)),
				PartPose.offsetAndRotation(-5.3F, 7.0F, 0.0F, 0.0F, 0.0F, 0.08F)
		);

		// ================================================================
		// B. CLIMATE 3D HOODS & COLLARS (all head pieces >= 0.75F clear of 8x8x8 head)
		// ================================================================

		// 1. COLD: Thick wolf-fur collar around shoulders + deep fur-lined thermal hood
		body.addOrReplaceChild(
				"climate_cold_body",
				CubeListBuilder.create()
						.texOffs(36, 31).addBox(-4.0F, -0.5F, -2.0F, 8, 2, 4, new CubeDeformation(0.65F)),
				PartPose.ZERO
		);
		head.addOrReplaceChild(
				"climate_cold_head",
				CubeListBuilder.create()
						// Deep fur hood crown & front fur visor above eyebrows
						.texOffs(0, 53).addBox(-4.0F, -9.2F, -5.0F, 8, 2, 2, new CubeDeformation(0.45F))
						.texOffs(0, 53).addBox(-4.0F, -9.2F, 2.8F, 8, 2, 2, new CubeDeformation(0.45F))
						// Left, right & rear thermal hood panels framing the face without covering eyes
						.texOffs(34, 14).addBox(-5.6F, -8.2F, -4.4F, 2, 7, 2, new CubeDeformation(0.35F))
						.texOffs(34, 14).addBox(3.6F, -8.2F, -4.4F, 2, 7, 2, new CubeDeformation(0.35F))
						.texOffs(34, 14).addBox(-5.3F, -8.2F, 2.8F, 2, 7, 2, new CubeDeformation(0.35F))
						.texOffs(34, 14).addBox(3.3F, -8.2F, 2.8F, 2, 7, 2, new CubeDeformation(0.35F)),
				PartPose.ZERO
		);

		// 2. ARID: Bulky wrapped turban crown + flowing cloth tail behind nape
		PartDefinition aridHead = head.addOrReplaceChild(
				"climate_arid_head",
				CubeListBuilder.create()
						// Layered turban folds atop crown (well above eyes)
						.texOffs(20, 53).addBox(-4.0F, -9.4F, -4.8F, 8, 2, 2, new CubeDeformation(0.48F))
						.texOffs(20, 53).addBox(-4.0F, -9.6F, 2.8F, 8, 2, 2, new CubeDeformation(0.48F))
						.texOffs(20, 53).addBox(-4.0F, -10.3F, -1.0F, 8, 2, 2, new CubeDeformation(0.42F)),
				PartPose.ZERO
		);
		aridHead.addOrReplaceChild(
				"arid_tail",
				CubeListBuilder.create()
						.texOffs(0, 30).addBox(-2.5F, 0.0F, 0.0F, 5, 6, 1, new CubeDeformation(0.08F)),
				PartPose.offsetAndRotation(0.0F, -6.2F, 4.75F, 0.16F, 0.0F, 0.0F)
		);

		// 3. HUMID: Wide-brimmed woven nomadic hat + short draped poncho collar
		PartDefinition humidHead = head.addOrReplaceChild(
				"climate_humid_head",
				CubeListBuilder.create()
						// Woven rustic crown (exact 6x2x4 UV)
						.texOffs(0, 42).addBox(-3.0F, -10.4F, -2.0F, 6, 2, 4, new CubeDeformation(0.55F))
						// Front & back brim strips (exact 8x1x2 UV)
						.texOffs(0, 57).addBox(-4.0F, -8.6F, -6.4F, 8, 1, 2, new CubeDeformation(0.35F))
						.texOffs(0, 57).addBox(-4.0F, -8.6F, 4.4F, 8, 1, 2, new CubeDeformation(0.35F)),
				PartPose.ZERO
		);
		// Left & right brim strips rotated 90 deg to use exact 8x1x2 UV without bleed
		humidHead.addOrReplaceChild(
				"humid_hat_brim_sides",
				CubeListBuilder.create()
						.texOffs(0, 57).addBox(-4.0F, -8.6F, -6.4F, 8, 1, 2, new CubeDeformation(0.35F))
						.texOffs(0, 57).addBox(-4.0F, -8.6F, 4.4F, 8, 1, 2, new CubeDeformation(0.35F)),
				PartPose.rotation(0.0F, Mth.HALF_PI, 0.0F)
		);
		body.addOrReplaceChild(
				"climate_humid_body",
				CubeListBuilder.create()
						.texOffs(12, 36).addBox(-4.0F, -0.3F, -2.0F, 8, 2, 4, new CubeDeformation(0.5F)),
				PartPose.ZERO
		);

		// 4. TEMPERATE: Rolled travel scarf collar around shoulders + short back drape
		PartDefinition tempBody = body.addOrReplaceChild(
				"climate_temperate_body",
				CubeListBuilder.create()
						.texOffs(36, 37).addBox(-4.0F, -0.3F, -2.0F, 8, 2, 4, new CubeDeformation(0.45F)),
				PartPose.ZERO
		);
		tempBody.addOrReplaceChild(
				"temperate_tail",
				CubeListBuilder.create()
						.texOffs(36, 43).addBox(-2.0F, 0.0F, 0.0F, 4, 5, 1),
				PartPose.offsetAndRotation(0.0F, 1.4F, 2.35F, 0.10F, 0.0F, 0.0F)
		);

		// 5. DARK: Pointed deep hood projecting visor over forehead + high rigid coat collar
		PartDefinition darkHead = head.addOrReplaceChild(
				"climate_dark_head",
				CubeListBuilder.create()
						// Deep projecting visor over brow (leaves eyes clearly visible)
						.texOffs(40, 53).addBox(-4.0F, -9.2F, -5.6F, 8, 2, 2, new CubeDeformation(0.45F)),
				PartPose.ZERO
		);
		darkHead.addOrReplaceChild(
				"dark_hood_peak",
				CubeListBuilder.create()
						.texOffs(42, 24).addBox(-2.5F, -4.0F, 0.0F, 5, 4, 3, new CubeDeformation(0.35F)),
				PartPose.offsetAndRotation(0.0F, -5.6F, 4.35F, -0.38F, 0.0F, 0.0F)
		);
		body.addOrReplaceChild(
				"climate_dark_body",
				CubeListBuilder.create()
						// High rigid coat collar around nape & sides of neck
						.texOffs(0, 48).addBox(-4.0F, -2.3F, 1.4F, 8, 3, 2, new CubeDeformation(0.35F)),
				PartPose.ZERO
		);

		return LayerDefinition.create(mesh, 64, 64);
	}

	public void setupPose(
			HumanoidModel<?> parentModel,
			NpcArchetype archetype,
			BiomeClimate climate,
			float walkPos,
			float walkSpeed,
			float ageInTicks
	) {
		this.head.copyFrom(parentModel.head);
		this.body.copyFrom(parentModel.body);
		this.leftArm.copyFrom(parentModel.leftArm);

		NpcArchetype safeRole = archetype == null ? NpcArchetype.EXPLORER : archetype;
		BiomeClimate safeClimate = climate == null ? BiomeClimate.TEMPERATE : climate;

		// Toggle role groups (only the active role is visible)
		boolean isChief = safeRole == NpcArchetype.VILLAGE_CHIEF;
		this.chiefHeadGroup.visible = isChief;
		this.chiefBodyGroup.visible = isChief;
		this.gathererBodyGroup.visible = safeRole == NpcArchetype.GATHERER;
		this.hunterBodyGroup.visible = safeRole == NpcArchetype.HUNTER;
		this.hunterPauldronGroup.visible = safeRole == NpcArchetype.HUNTER;
		this.explorerBodyGroup.visible = safeRole == NpcArchetype.EXPLORER;

		// Dynamic cape physics for Village Chief (walk stride + gentle breeze)
		if (isChief) {
			float strideLift = Mth.clamp(walkSpeed * 0.50F, 0.0F, 0.55F);
			float strideWave = Mth.abs(Mth.sin(walkPos * 0.6662F)) * walkSpeed * 0.14F;
			float breeze = Mth.sin(ageInTicks * 0.08F) * 0.035F;
			this.chiefCape.xRot = 0.14F + strideLift + strideWave + breeze;
		}

		// Toggle climate groups; anti-collision rule: hide climate headgear when Village Chief wears crown
		this.coldHeadGroup.visible = safeClimate == BiomeClimate.COLD && !isChief;
		this.coldBodyGroup.visible = safeClimate == BiomeClimate.COLD;
		this.aridHeadGroup.visible = safeClimate == BiomeClimate.ARID && !isChief;
		this.humidHeadGroup.visible = safeClimate == BiomeClimate.HUMID && !isChief;
		this.humidBodyGroup.visible = safeClimate == BiomeClimate.HUMID;
		this.temperateBodyGroup.visible = safeClimate == BiomeClimate.TEMPERATE;
		this.darkHeadGroup.visible = safeClimate == BiomeClimate.DARK && !isChief;
		this.darkBodyGroup.visible = safeClimate == BiomeClimate.DARK;
	}

	public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay) {
		this.root.render(poseStack, buffer, packedLight, packedOverlay);
	}
}
