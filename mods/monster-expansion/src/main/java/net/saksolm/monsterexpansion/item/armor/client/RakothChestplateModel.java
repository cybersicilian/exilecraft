package net.saksolm.monsterexpansion.item.armor.client;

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
import net.minecraft.world.entity.LivingEntity;

public class RakothChestplateModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rakoth_chestplate"), "main");

   public RakothChestplateModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = meshdefinition.getRoot();
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition body_custom = body.addOrReplaceChild(
         "body_custom",
         CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -11.5F, -2.5F, 9.0F, 12.0F, 5.0F, new CubeDeformation(0.25F)),
         PartPose.offset(0.0F, 12.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r1",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(44, 65)
            .mirror()
            .addBox(6.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(-3.5F, -8.9825F, 3.3103F, 0.1309F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r2",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(44, 65)
            .mirror()
            .addBox(6.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-3.5F, -8.9825F, 3.3103F, 0.4363F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r3",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(44, 65)
            .mirror()
            .addBox(4.4F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.7F, -5.0825F, 3.3103F, -0.2182F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r4",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(44, 65)
            .mirror()
            .addBox(4.4F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.7F, -5.0825F, 3.3103F, 0.0873F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r5",
         CubeListBuilder.create().texOffs(34, 67).addBox(-0.8F, -1.1811F, -2.1724F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.2F, -2.1189F, 3.5724F, -0.4363F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r6",
         CubeListBuilder.create().texOffs(34, 67).addBox(-0.8F, -0.505F, -2.7317F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.2F, -2.1189F, 3.5724F, -0.1309F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r7",
         CubeListBuilder.create().texOffs(34, 67).addBox(-0.8F, -1.1811F, -2.1724F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.2F, -6.4189F, 3.9724F, -0.0436F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r8",
         CubeListBuilder.create().texOffs(34, 67).addBox(-0.8F, -0.505F, -2.7317F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.2F, -6.4189F, 3.9724F, 0.2618F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r9",
         CubeListBuilder.create().texOffs(34, 67).addBox(-0.8F, -1.1811F, -2.1724F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.2F, -10.4189F, 3.9724F, 0.0873F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r10",
         CubeListBuilder.create().texOffs(34, 67).addBox(-0.8F, -0.505F, -2.7317F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.2F, -10.4189F, 3.9724F, 0.3927F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r11",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(44, 65)
            .addBox(-8.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -1.2825F, 3.0103F, -0.3054F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r12",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(44, 65)
            .addBox(-8.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(3.5F, -1.2825F, 3.0103F, -0.6109F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "Body_r13",
         CubeListBuilder.create().texOffs(53, 46).addBox(-2.0F, 2.0F, -3.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0625F, -9.0F, -1.25F, 0.5299F, -0.7119F, -0.3655F)
      );
      body_custom.addOrReplaceChild(
         "Body_r14",
         CubeListBuilder.create().texOffs(49, 33).addBox(1.5F, -2.5F, -3.0F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0677F, -8.7882F, -3.078F, 0.5299F, -0.7119F, -0.3655F)
      );
      body_custom.addOrReplaceChild(
         "Body_r15",
         CubeListBuilder.create().texOffs(36, 36).addBox(-3.5F, -3.0F, -3.49F, 3.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -9.0F, -1.26F, 0.5299F, -0.7119F, -0.3655F)
      );
      PartDefinition right_arm_custom = rightArm.addOrReplaceChild(
         "right_arm_custom",
         CubeListBuilder.create()
            .texOffs(29, 0)
            .addBox(-4.0F, -17.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(42, 16)
            .addBox(-3.5F, -16.0F, -2.5F, 5.0F, 11.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 14.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r16",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.1F, -15.9825F, -3.4897F, 2.7489F, 0.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r17",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-2.1F, -15.9825F, -3.4897F, 2.4435F, 0.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r18",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-3.8F, -16.4825F, -0.2897F, 1.2217F, 0.0F, -0.7418F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r19",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.8F, -16.4825F, -0.2897F, 1.5272F, 0.0F, -0.7418F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r20",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-4.3F, -13.5825F, 0.3103F, 1.2217F, 0.0F, -1.3526F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r21",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.3F, -13.5825F, 0.3103F, 1.5272F, 0.0F, -1.3526F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r22",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.2F, -17.9825F, 0.3103F, 1.5272F, 0.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r23",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-1.2F, -17.9825F, 0.3103F, 1.2217F, 0.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r24",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.9F, -15.9825F, 3.3103F, 0.7418F, 0.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "body_r25",
         CubeListBuilder.create().texOffs(44, 65).addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-1.9F, -15.9825F, 3.3103F, 0.4363F, 0.0F, 0.0F)
      );
      PartDefinition left_arm_custom = leftArm.addOrReplaceChild(
         "left_arm_custom",
         CubeListBuilder.create()
            .texOffs(42, 16)
            .mirror()
            .addBox(-1.5F, -16.0F, -2.5F, 5.0F, 11.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(29, 0)
            .mirror()
            .addBox(-2.0F, -17.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(0.0F, 14.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r26",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(2.1F, -15.9825F, -3.4897F, 2.4435F, 0.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r27",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.1F, -15.9825F, -3.4897F, 2.7489F, 0.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r28",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(3.8F, -16.4825F, -0.2897F, 1.2217F, 0.0F, 0.7418F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r29",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(3.8F, -16.4825F, -0.2897F, 1.5272F, 0.0F, 0.7418F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r30",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(4.3F, -13.5825F, 0.3103F, 1.2217F, 0.0F, 1.3526F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r31",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.3F, -13.5825F, 0.3103F, 1.5272F, 0.0F, 1.3526F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r32",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.2F, -17.9825F, 0.3103F, 1.5272F, 0.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r33",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(1.2F, -17.9825F, 0.3103F, 1.2217F, 0.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r34",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.9F, -15.9825F, 3.3103F, 0.7418F, 0.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r35",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(1.9F, -15.9825F, 3.3103F, 0.4363F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 128, 128);
   }

   public void copyFromDefault(HumanoidModel<?> defaultModel) {
      this.head.copyFrom(defaultModel.head);
      this.body.copyFrom(defaultModel.body);
      this.rightArm.copyFrom(defaultModel.rightArm);
      this.leftArm.copyFrom(defaultModel.leftArm);
      this.rightLeg.copyFrom(defaultModel.rightLeg);
      this.leftLeg.copyFrom(defaultModel.leftLeg);
   }
}
