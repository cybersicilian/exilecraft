package net.saksolm.monsterexpansion.entity.client.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.client.ArborixModel;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixRoyalCosmeticHeadModel<T extends ArborixEntity> extends ArborixModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "arborixroyalcosmetichead"), "main");

   public ArborixRoyalCosmeticHeadModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, -12.0F, 11.0F));
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 33.2706F, -5.5879F));
      PartDefinition torso = body.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offset(0.0F, -33.0F, -5.0F));
      PartDefinition stomach = torso.addOrReplaceChild("stomach", CubeListBuilder.create(), PartPose.offset(0.0F, 4.7294F, -3.4121F));
      PartDefinition hip = stomach.addOrReplaceChild("hip", CubeListBuilder.create(), PartPose.offset(0.0F, -7.0F, 8.0F));
      PartDefinition tail1 = hip.addOrReplaceChild("tail1", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 13.0F));
      PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 7.0F));
      PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 11.0F));
      PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 12.0F));
      PartDefinition tail5 = tail4.addOrReplaceChild("tail5", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 12.0F));
      PartDefinition tail5_feather_short = tail5.addOrReplaceChild("tail5_feather_short", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 5.0F));
      PartDefinition tail5_feather_long = tail5.addOrReplaceChild("tail5_feather_long", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 5.0F));
      PartDefinition tail6 = tail5.addOrReplaceChild("tail6", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 12.0F));
      PartDefinition tail6_feather_short = tail6.addOrReplaceChild("tail6_feather_short", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 5.0F));
      PartDefinition tail6_feather_long = tail6.addOrReplaceChild("tail6_feather_long", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 5.0F));
      PartDefinition tail7 = tail6.addOrReplaceChild("tail7", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 12.0F));
      PartDefinition tail7_feather_short = tail7.addOrReplaceChild("tail7_feather_short", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 10.0F));
      PartDefinition tail7_feather_long = tail7.addOrReplaceChild("tail7_feather_long", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 10.0F));
      PartDefinition left_leg = hip.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(5.0F, 4.0F, 9.0F));
      PartDefinition left_leg_feathers = left_leg.addOrReplaceChild("left_leg_feathers", CubeListBuilder.create(), PartPose.offset(-1.0F, 9.9772F, -1.5228F));
      PartDefinition left_knee = left_leg.addOrReplaceChild("left_knee", CubeListBuilder.create(), PartPose.offset(-1.0F, 15.5215F, -8.9199F));
      PartDefinition left_knee_feathers = left_knee.addOrReplaceChild("left_knee_feathers", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, 6.0F));
      PartDefinition left_ankle = left_knee.addOrReplaceChild("left_ankle", CubeListBuilder.create(), PartPose.offset(0.0F, 10.0F, 8.0F));
      PartDefinition left_ankle_feathers = left_ankle.addOrReplaceChild(
         "left_ankle_feathers", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 1.0F, 0.5236F, 0.0F, 0.0F)
      );
      PartDefinition left_foot = left_ankle.addOrReplaceChild("left_foot", CubeListBuilder.create(), PartPose.offset(0.0F, 3.3792F, -4.1567F));
      PartDefinition left_toe_1 = left_foot.addOrReplaceChild("left_toe_1", CubeListBuilder.create(), PartPose.offset(0.0F, 3.25F, 0.1F));
      PartDefinition left_toe_2 = left_foot.addOrReplaceChild(
         "left_toe_2", CubeListBuilder.create(), PartPose.offsetAndRotation(1.2346F, 3.75F, 1.8478F, 0.0F, -0.3927F, 0.0F)
      );
      PartDefinition left_toe_3 = left_foot.addOrReplaceChild(
         "left_toe_3", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.094F, 3.5573F, 1.5731F, -0.6109F, 0.3927F, 0.0F)
      );
      PartDefinition right_leg = hip.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-5.0F, 4.0F, 9.0F));
      PartDefinition right_leg_feathers = right_leg.addOrReplaceChild("right_leg_feathers", CubeListBuilder.create(), PartPose.offset(1.0F, 9.9772F, -1.5228F));
      PartDefinition right_knee = right_leg.addOrReplaceChild("right_knee", CubeListBuilder.create(), PartPose.offset(1.0F, 15.5215F, -8.9199F));
      PartDefinition right_knee_feathers = right_knee.addOrReplaceChild("right_knee_feathers", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, 6.0F));
      PartDefinition right_ankle = right_knee.addOrReplaceChild("right_ankle", CubeListBuilder.create(), PartPose.offset(0.0F, 10.0F, 8.0F));
      PartDefinition right_ankle_feathers = right_ankle.addOrReplaceChild(
         "right_ankle_feathers", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 1.0F, 0.5236F, 0.0F, 0.0F)
      );
      PartDefinition right_foot = right_ankle.addOrReplaceChild("right_foot", CubeListBuilder.create(), PartPose.offset(0.0F, 3.3792F, -4.1567F));
      PartDefinition right_toe_1 = right_foot.addOrReplaceChild("right_toe_1", CubeListBuilder.create(), PartPose.offset(0.0F, 3.25F, 0.1F));
      PartDefinition right_toe_2 = right_foot.addOrReplaceChild(
         "right_toe_2", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.2346F, 3.75F, 1.8478F, 0.0F, 0.3927F, 0.0F)
      );
      PartDefinition right_toe_3 = right_foot.addOrReplaceChild(
         "right_toe_3", CubeListBuilder.create(), PartPose.offsetAndRotation(2.094F, 3.5573F, 1.5731F, -0.6109F, -0.3927F, 0.0F)
      );
      PartDefinition chest = torso.addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.offset(0.0F, 4.7294F, -3.4121F));
      PartDefinition left_arm = chest.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(4.6667F, -2.9385F, -5.7178F));
      PartDefinition left_arm_feathers_long = left_arm.addOrReplaceChild(
         "left_arm_feathers_long", CubeListBuilder.create(), PartPose.offset(6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition left_forearm = left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create(), PartPose.offset(13.3333F, -1.378F, -1.1987F));
      PartDefinition left_forearm_feathers_long = left_forearm.addOrReplaceChild(
         "left_forearm_feathers_long", CubeListBuilder.create(), PartPose.offset(4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition left_hand = left_forearm.addOrReplaceChild("left_hand", CubeListBuilder.create(), PartPose.offset(9.0F, 0.0F, 1.0F));
      PartDefinition left_finger_1 = left_hand.addOrReplaceChild("left_finger_1", CubeListBuilder.create(), PartPose.offset(3.05F, -0.4832F, -0.7881F));
      PartDefinition left_finger_2 = left_hand.addOrReplaceChild("left_finger_2", CubeListBuilder.create(), PartPose.offset(3.05F, -0.0727F, 0.3395F));
      PartDefinition left_finger_3 = left_hand.addOrReplaceChild("left_finger_3", CubeListBuilder.create(), PartPose.offset(3.05F, -0.8936F, -1.9157F));
      PartDefinition left_hand_feathers_long = left_hand.addOrReplaceChild(
         "left_hand_feathers_long", CubeListBuilder.create(), PartPose.offset(1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition left_hand_feathers_short = left_hand.addOrReplaceChild(
         "left_hand_feathers_short", CubeListBuilder.create(), PartPose.offset(1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition left_forearm_feathers_short = left_forearm.addOrReplaceChild(
         "left_forearm_feathers_short", CubeListBuilder.create(), PartPose.offset(4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition left_arm_feathers_short = left_arm.addOrReplaceChild(
         "left_arm_feathers_short", CubeListBuilder.create(), PartPose.offset(6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition right_arm = chest.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-4.6667F, -2.9385F, -5.7178F));
      PartDefinition right_arm_feathers_long = right_arm.addOrReplaceChild(
         "right_arm_feathers_long", CubeListBuilder.create(), PartPose.offset(-6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition right_forearm = right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create(), PartPose.offset(-13.3333F, -1.378F, -1.1987F));
      PartDefinition right_forearm_feathers_long = right_forearm.addOrReplaceChild(
         "right_forearm_feathers_long", CubeListBuilder.create(), PartPose.offset(-4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition right_hand = right_forearm.addOrReplaceChild("right_hand", CubeListBuilder.create(), PartPose.offset(-9.0F, 0.0F, 1.0F));
      PartDefinition right_finger_1 = right_hand.addOrReplaceChild("right_finger_1", CubeListBuilder.create(), PartPose.offset(-3.05F, -0.4832F, -0.7881F));
      PartDefinition right_finger_2 = right_hand.addOrReplaceChild("right_finger_2", CubeListBuilder.create(), PartPose.offset(-3.05F, -0.0727F, 0.3395F));
      PartDefinition right_finger_3 = right_hand.addOrReplaceChild("right_finger_3", CubeListBuilder.create(), PartPose.offset(-3.05F, -0.8936F, -1.9157F));
      PartDefinition right_hand_feathers_long = right_hand.addOrReplaceChild(
         "right_hand_feathers_long", CubeListBuilder.create(), PartPose.offset(-1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition right_hand_feathers_short = right_hand.addOrReplaceChild(
         "right_hand_feathers_short", CubeListBuilder.create(), PartPose.offset(-1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition right_forearm_feathers_short = right_forearm.addOrReplaceChild(
         "right_forearm_feathers_short", CubeListBuilder.create(), PartPose.offset(-4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition right_arm_feathers_short = right_arm.addOrReplaceChild(
         "right_arm_feathers_short", CubeListBuilder.create(), PartPose.offset(-6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition neck1 = chest.addOrReplaceChild("neck1", CubeListBuilder.create(), PartPose.offset(0.0F, 3.5412F, -9.1759F));
      PartDefinition cube_r1 = neck1.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(0, 60).addBox(-4.0F, 0.1783F, -3.0153F, 8.0F, 9.0F, 11.0F, new CubeDeformation(0.1F)),
         PartPose.offsetAndRotation(0.0F, -8.0F, 2.0F, -1.1781F, 0.0F, 0.0F)
      );
      PartDefinition neck2 = neck1.addOrReplaceChild("neck2", CubeListBuilder.create(), PartPose.offset(0.0F, -8.0F, -4.0F));
      PartDefinition cube_r2 = neck2.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(82, 57).addBox(-3.0F, 2.1783F, -13.0154F, 6.0F, 7.0F, 11.0F, new CubeDeformation(0.1F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 6.0F, -1.1781F, 0.0F, 0.0F)
      );
      PartDefinition head = neck2.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(72, 102)
            .addBox(-3.0F, -1.1288F, -4.8965F, 6.0F, 3.0F, 6.0F, new CubeDeformation(0.25F))
            .texOffs(82, 76)
            .addBox(-2.0F, -4.0F, -4.6F, 4.0F, 4.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(82, 76)
            .addBox(-2.0F, -4.0F, 0.4F, 4.0F, 4.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(15, 111)
            .addBox(-2.0F, -4.0F, -4.6F, 0.0F, 4.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(15, 111)
            .addBox(2.0F, -4.0F, -4.6F, 0.0F, 4.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -10.8823F, -2.8455F)
      );
      PartDefinition cube_r3 = head.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(60, 23).addBox(-0.9634F, -2.0024F, 0.503F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.1F)),
         PartPose.offsetAndRotation(0.0F, 1.5412F, -7.0F, 0.3854F, 0.6437F, 0.2374F)
      );
      PartDefinition cube_r4 = head.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create()
            .texOffs(60, 23)
            .mirror()
            .addBox(-1.0366F, -2.0024F, 0.503F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.1F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 1.5412F, -7.0F, 0.3854F, -0.6437F, -0.2374F)
      );
      PartDefinition cube_r5 = head.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create()
            .texOffs(71, 23)
            .mirror()
            .addBox(-2.6079F, -5.2586F, 1.6493F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.02F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.3F, 1.9F, -7.0F, -0.0453F, 0.4602F, -0.6779F)
      );
      PartDefinition cube_r6 = head.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create()
            .texOffs(88, 19)
            .mirror()
            .addBox(-2.0376F, -1.3317F, 3.4871F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.16F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.3F, 1.9F, -7.0F, 0.9189F, 0.155F, -0.6641F)
      );
      PartDefinition cube_r7 = head.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create()
            .texOffs(49, 23)
            .mirror()
            .addBox(-0.3462F, -2.1198F, -0.497F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.26F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.3F, 1.9F, -7.0F, 0.71F, -0.2134F, -0.9737F)
      );
      PartDefinition cube_r8 = head.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(71, 23).addBox(1.6079F, -5.2586F, 1.6493F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.02F)),
         PartPose.offsetAndRotation(0.3F, 1.9F, -7.0F, -0.0453F, -0.4602F, 0.6779F)
      );
      PartDefinition cube_r9 = head.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(88, 19).addBox(1.0376F, -1.3317F, 3.4871F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.16F)),
         PartPose.offsetAndRotation(0.3F, 1.9F, -7.0F, 0.9189F, -0.155F, 0.6641F)
      );
      PartDefinition cube_r10 = head.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(49, 23).addBox(-0.6538F, -2.1198F, -0.497F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.26F)),
         PartPose.offsetAndRotation(0.3F, 1.9F, -7.0F, 0.71F, 0.2134F, 0.9737F)
      );
      PartDefinition cube_r11 = head.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(109, 43).addBox(-0.5F, -1.9612F, -3.3858F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.25F)),
         PartPose.offsetAndRotation(-0.5F, 1.5F, -7.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r12 = head.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(86, 43).addBox(-0.5F, -1.0F, -5.0F, 1.0F, 2.0F, 10.0F, new CubeDeformation(0.25F)),
         PartPose.offsetAndRotation(0.8883F, 1.2957F, -9.5485F, 0.3064F, 0.155F, 0.0308F)
      );
      PartDefinition cube_r13 = head.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create()
            .texOffs(86, 43)
            .mirror()
            .addBox(-0.5F, -1.0F, -5.0F, 1.0F, 2.0F, 10.0F, new CubeDeformation(0.25F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.8883F, 1.2957F, -9.5485F, 0.3064F, -0.155F, -0.0308F)
      );
      PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(), PartPose.offset(0.0F, 4.0101F, -3.2713F));
      PartDefinition tongue = jaw.addOrReplaceChild("tongue", CubeListBuilder.create(), PartPose.offset(0.0F, -0.1667F, -1.3252F));
      PartDefinition left_eyeball = head.addOrReplaceChild("left_eyeball", CubeListBuilder.create(), PartPose.offset(1.4242F, 2.1434F, -7.51F));
      PartDefinition left_eyelid = head.addOrReplaceChild("left_eyelid", CubeListBuilder.create(), PartPose.offset(1.8079F, 1.4434F, -7.8114F));
      PartDefinition right_eyelid = head.addOrReplaceChild("right_eyelid", CubeListBuilder.create(), PartPose.offset(-1.8079F, 1.4434F, -7.8114F));
      PartDefinition right_eyeball = head.addOrReplaceChild("right_eyeball", CubeListBuilder.create(), PartPose.offset(-1.4242F, 2.1434F, -7.51F));
      return LayerDefinition.create(meshdefinition, 128, 128);
   }

   @Override
   public void setupAnim(ArborixEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   @Override
   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root().render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}
