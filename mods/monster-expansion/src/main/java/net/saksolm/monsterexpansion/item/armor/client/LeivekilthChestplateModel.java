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

public class LeivekilthChestplateModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "leivekilth_chestplate"), "main");

   public LeivekilthChestplateModel(ModelPart root) {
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
            .texOffs(33, 14)
            .addBox(-4.0F, -8.5F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.75F))
            .texOffs(0, 31)
            .addBox(-5.0F, -8.5F, -3.5F, 10.0F, 6.0F, 7.0F, new CubeDeformation(0.0F))
            .texOffs(58, 23)
            .addBox(-2.5F, -2.5F, -3.25F, 5.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(58, 19)
            .addBox(-4.0F, -2.5F, 2.25F, 8.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 10.0F, 0.0F)
      );
      PartDefinition left_arm_custom = leftArm.addOrReplaceChild(
         "left_arm_custom",
         CubeListBuilder.create()
            .texOffs(41, 0)
            .mirror()
            .addBox(-2.0F, -12.5F, -3.0F, 6.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 49)
            .mirror()
            .addBox(-1.0F, -10.5F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F))
            .mirror(false),
         PartPose.offset(0.0F, 10.0F, 0.0F)
      );
      left_arm_custom.addOrReplaceChild(
         "left_arm_r1",
         CubeListBuilder.create().texOffs(58, 12).mirror().addBox(0.0F, -2.0F, -2.0F, 7.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(4.0F, -7.5F, 0.0F, 0.0F, 0.0F, -1.2217F)
      );
      left_arm_custom.addOrReplaceChild(
         "left_arm_r2",
         CubeListBuilder.create()
            .texOffs(17, 49)
            .mirror()
            .addBox(0.0F, -6.9F, -2.0F, 2.0F, 6.0F, 4.0F, new CubeDeformation(0.001F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.0F, -12.4F, 0.0F, 0.0F, 0.0F, 1.2217F)
      );
      PartDefinition right_arm_custom = rightArm.addOrReplaceChild(
         "right_arm_custom",
         CubeListBuilder.create()
            .texOffs(41, 0)
            .addBox(-4.0F, -12.5F, -3.0F, 6.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(0, 49)
            .addBox(-3.0F, -10.5F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.5F)),
         PartPose.offset(0.0F, 10.0F, 0.0F)
      );
      right_arm_custom.addOrReplaceChild(
         "right_arm_r1",
         CubeListBuilder.create().texOffs(58, 12).addBox(-7.0F, -2.0F, -2.0F, 7.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0F, -7.5F, 0.0F, 0.0F, 0.0F, 1.2217F)
      );
      right_arm_custom.addOrReplaceChild(
         "right_arm_r2",
         CubeListBuilder.create().texOffs(17, 49).addBox(-2.0F, -6.9F, -2.0F, 2.0F, 6.0F, 4.0F, new CubeDeformation(0.001F)),
         PartPose.offsetAndRotation(2.0F, -12.4F, 0.0F, 0.0F, 0.0F, -1.2217F)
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
