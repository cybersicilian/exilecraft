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

public class IgnathosChestplateModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "ignathos_chestplate"), "main");

   public IgnathosChestplateModel(ModelPart root) {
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
         CubeListBuilder.create().texOffs(35, 36).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
         PartPose.ZERO
      );
      body_custom.addOrReplaceChild(
         "Body_r1",
         CubeListBuilder.create().texOffs(25, 45).mirror().addBox(-3.0F, 0.0F, 0.0F, 4.0F, 5.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-4.0F, 10.0F, 1.0F, 0.0F, -1.5708F, 0.2618F)
      );
      body_custom.addOrReplaceChild(
         "Body_r2",
         CubeListBuilder.create().texOffs(0, 63).addBox(-1.0F, 0.0F, 0.0F, 8.0F, 5.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 10.0F, 2.0F, 0.3491F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "Body_r3",
         CubeListBuilder.create().texOffs(64, 11).addBox(-1.0F, 0.0F, 0.0F, 8.0F, 5.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 10.0F, -2.0F, -0.3491F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "Body_r4",
         CubeListBuilder.create().texOffs(50, 53).addBox(-2.5F, -4.5F, -3.0F, 5.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.5F, 3.5F, 0.0F, 0.0F, 0.0F, -0.2618F)
      );
      body_custom.addOrReplaceChild(
         "Body_r5",
         CubeListBuilder.create().texOffs(17, 64).addBox(-2.5F, -2.5F, -3.0F, 5.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.5F, 3.5F, 0.0F, 0.0F, 0.0F, -0.2618F)
      );
      body_custom.addOrReplaceChild(
         "Body_r6",
         CubeListBuilder.create().texOffs(0, 37).addBox(-5.75F, -0.75F, -2.5F, 12.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.25F, 0.7416F, 2.8783F, 0.2618F, 0.0F, 0.0F)
      );
      body_custom.addOrReplaceChild(
         "Body_r7",
         CubeListBuilder.create().texOffs(17, 64).mirror().addBox(-2.5F, -2.5F, -3.0F, 5.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(3.5F, 3.5F, 0.0F, 0.0F, 0.0F, 0.2618F)
      );
      body_custom.addOrReplaceChild(
         "Body_r8",
         CubeListBuilder.create().texOffs(25, 45).mirror().addBox(-1.0F, 0.0F, 0.0F, 4.0F, 5.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(4.0F, 10.0F, 1.0F, 0.0F, 1.5708F, -0.2618F)
      );
      body_custom.addOrReplaceChild(
         "Body_r9",
         CubeListBuilder.create().texOffs(50, 53).mirror().addBox(-2.5F, -4.5F, -3.0F, 5.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(3.5F, 3.5F, 0.0F, 0.0F, 0.0F, 0.2618F)
      );
      PartDefinition right_arm_custom = rightArm.addOrReplaceChild(
         "right_arm_custom",
         CubeListBuilder.create()
            .texOffs(62, 0)
            .addBox(-3.0F, 7.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.3F))
            .texOffs(25, 53)
            .addBox(-4.0F, 3.0F, -3.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(-0.25F)),
         PartPose.ZERO
      );
      PartDefinition left_arm_custom = leftArm.addOrReplaceChild(
         "left_arm_custom",
         CubeListBuilder.create()
            .texOffs(25, 53)
            .mirror()
            .addBox(-2.0F, 3.0F, -3.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(-0.25F))
            .mirror(false)
            .texOffs(62, 0)
            .mirror()
            .addBox(-1.0F, 7.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.3F))
            .mirror(false),
         PartPose.ZERO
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
