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

public class RhyzaChestplateModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rhyza_chestplate"), "main");

   public RhyzaChestplateModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = meshdefinition.getRoot();
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.7F, 0.0F));
      PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition body_custom = body.addOrReplaceChild(
         "body_custom",
         CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -11.5F, -2.5F, 9.0F, 12.0F, 5.0F, new CubeDeformation(0.125F)),
         PartPose.offset(0.0F, 12.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "body_r1",
         CubeListBuilder.create()
            .texOffs(0, 30)
            .mirror()
            .addBox(-2.0F, -1.0F, -2.496F, 14.0F, 2.0F, 5.0F, new CubeDeformation(0.251F))
            .mirror(false),
         PartPose.offsetAndRotation(-3.0F, -8.5F, -0.005F, 0.0F, 0.0F, 0.8727F)
      );
      body_custom.addOrReplaceChild(
         "body_r2",
         CubeListBuilder.create().texOffs(41, 11).addBox(-2.5F, -0.95F, -2.495F, 5.0F, 2.0F, 5.0F, new CubeDeformation(0.25F)),
         PartPose.offsetAndRotation(-3.0F, -11.5F, -0.005F, 0.0F, 0.0F, 0.3927F)
      );
      body_custom.addOrReplaceChild(
         "body_r3",
         CubeListBuilder.create().texOffs(0, 30).addBox(-12.0F, -1.0F, -2.495F, 14.0F, 2.0F, 5.0F, new CubeDeformation(0.251F)),
         PartPose.offsetAndRotation(3.0F, -8.5F, -0.005F, 0.0F, 0.0F, -0.8727F)
      );
      body_custom.addOrReplaceChild(
         "body_r4",
         CubeListBuilder.create()
            .texOffs(41, 11)
            .mirror()
            .addBox(-2.5F, -0.95F, -2.495F, 5.0F, 2.0F, 5.0F, new CubeDeformation(0.25F))
            .mirror(false),
         PartPose.offsetAndRotation(3.0F, -11.5F, -0.005F, 0.0F, 0.0F, -0.3927F)
      );
      body_custom.addOrReplaceChild(
         "body_r5",
         CubeListBuilder.create().texOffs(31, 24).addBox(-1.0F, -1.0F, -0.625F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.9F, -2.5F, 0.0F, 0.0F, -0.7854F)
      );
      PartDefinition right_arm_custom = rightArm.addOrReplaceChild(
         "right_arm_custom",
         CubeListBuilder.create()
            .texOffs(31, 16)
            .addBox(-3.75F, -13.0F, -1.5F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.25F))
            .texOffs(29, 0)
            .addBox(-3.25F, -15.5F, -2.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.25F))
            .texOffs(0, 45)
            .mirror()
            .addBox(-2.75F, -9.0F, -2.5F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 38)
            .mirror()
            .addBox(-2.75F, -7.0F, -2.5F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(30, 39)
            .mirror()
            .addBox(-3.75F, -9.5F, -2.5F, 1.0F, 4.0F, 5.0F, new CubeDeformation(0.25F))
            .mirror(false),
         PartPose.offset(0.0F, 14.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "right_arm_r1",
         CubeListBuilder.create()
            .texOffs(38, 32)
            .addBox(-3.0F, -2.5F, -3.0F, 7.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(42, 19)
            .addBox(-2.5F, -3.5F, -2.5F, 6.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -15.0F, 0.0F, 0.0F, 0.0F, 0.7854F)
      );
      PartDefinition left_arm_custom = leftArm.addOrReplaceChild(
         "left_arm_custom",
         CubeListBuilder.create()
            .texOffs(29, 0)
            .mirror()
            .addBox(-0.75F, -15.5F, -2.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.25F))
            .mirror(false)
            .texOffs(17, 39)
            .addBox(2.75F, -9.5F, -2.5F, 1.0F, 4.0F, 5.0F, new CubeDeformation(0.25F))
            .texOffs(0, 45)
            .addBox(-1.25F, -9.0F, -2.5F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(0, 38)
            .addBox(-1.25F, -7.0F, -2.5F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 14.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "body_r6",
         CubeListBuilder.create().texOffs(24, 49).addBox(2.25F, -1.0F, -2.5F, 4.0F, 2.0F, 5.0F, new CubeDeformation(0.25F)),
         PartPose.offsetAndRotation(-2.0F, -12.5F, 0.0F, 0.0F, 0.0F, -0.8727F)
      );
      left_arm_custom.addOrReplaceChild(
         "left_arm_r1",
         CubeListBuilder.create().texOffs(38, 44).addBox(-3.5F, -1.5F, -2.5F, 6.0F, 4.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, -15.0F, 0.0F, 0.0F, 0.0F, -0.7854F)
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
