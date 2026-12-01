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

public class SkrytheChestplateModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "skrythe_chestplate"), "main");

   public SkrytheChestplateModel(ModelPart root) {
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
         CubeListBuilder.create()
            .texOffs(48, 22)
            .addBox(-3.5F, 0.0F, 2.75F, 7.0F, 2.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(20, 38)
            .addBox(-1.5F, 2.0F, 2.75F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(20, 44)
            .addBox(-1.5F, 2.25F, -2.75F, 3.0F, 3.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(48, 24)
            .addBox(-3.5F, 0.25F, -2.75F, 7.0F, 2.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(0, 49)
            .addBox(-1.0F, 0.0F, 3.75F, 2.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(39, 48)
            .addBox(-2.5F, -8.0F, 3.75F, 5.0F, 9.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(48, 17)
            .addBox(-4.5F, -12.0F, 2.75F, 9.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 0)
            .addBox(-4.5F, -12.0F, -2.5F, 9.0F, 12.0F, 5.0F, new CubeDeformation(0.25F)),
         PartPose.offset(0.0F, 12.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "Body_r1",
         CubeListBuilder.create().texOffs(4, 53).addBox(-1.5F, -0.5F, -0.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.5F, 3.5F, 3.1416F, 0.0F, 0.7854F)
      );
      body_custom.addOrReplaceChild(
         "Body_r2",
         CubeListBuilder.create().texOffs(4, 49).addBox(-1.5F, -1.5F, -0.5F, 3.0F, 3.0F, 0.5F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -7.5F, 3.5F, 3.1416F, 0.0F, 0.7854F)
      );
      body_custom.addOrReplaceChild(
         "Body_r3",
         CubeListBuilder.create().texOffs(46, 37).addBox(-3.5F, -3.0F, -3.49F, 3.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -9.0F, -1.26F, 0.5299F, -0.7119F, -0.3655F)
      );
      body_custom.addOrReplaceChild(
         "Body_r4",
         CubeListBuilder.create().texOffs(23, 49).addBox(-2.0F, 2.0F, -3.5F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -9.0F, -1.25F, 0.5299F, -0.7119F, -0.3655F)
      );
      body_custom.addOrReplaceChild(
         "Body_r5",
         CubeListBuilder.create().texOffs(17, 47).addBox(-0.5F, -3.0F, -3.5F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -9.0F, -1.25F, 0.5299F, -0.7119F, -0.3655F)
      );
      PartDefinition right_arm_custom = rightArm.addOrReplaceChild(
         "right_arm_custom",
         CubeListBuilder.create()
            .texOffs(0, 17)
            .addBox(-14.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(26, 37)
            .addBox(-13.5F, 3.0F, -2.5F, 5.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offset(10.0F, 0.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "RightArm_r1",
         CubeListBuilder.create().texOffs(28, 0).addBox(-3.0F, -1.0F, -3.5F, 6.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.3491F)
      );
      right_arm_custom.addOrReplaceChild(
         "LeftArm_r1",
         CubeListBuilder.create().texOffs(26, 29).addBox(-2.5F, -1.0F, -3.5F, 5.0F, 1.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.5F, -2.5F, 0.0F, 0.0F, 0.0F, -0.3491F)
      );
      PartDefinition left_arm_custom = leftArm.addOrReplaceChild(
         "left_arm_custom",
         CubeListBuilder.create()
            .texOffs(0, 38)
            .addBox(8.5F, 3.0F, -2.5F, 5.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(24, 17)
            .addBox(8.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-10.0F, 0.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "LeftArm_r2",
         CubeListBuilder.create().texOffs(0, 29).addBox(-3.0F, -1.0F, -3.5F, 6.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(11.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3491F)
      );
      left_arm_custom.addOrReplaceChild(
         "LeftArm_r3",
         CubeListBuilder.create().texOffs(28, 9).addBox(-2.5F, -1.0F, -3.5F, 5.0F, 1.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(10.5F, -2.5F, 0.0F, 0.0F, 0.0F, 0.3491F)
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
