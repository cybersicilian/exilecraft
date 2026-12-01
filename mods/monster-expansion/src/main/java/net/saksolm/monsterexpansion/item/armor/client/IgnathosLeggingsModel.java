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

public class IgnathosLeggingsModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "ignathos_leggings"), "main");

   public IgnathosLeggingsModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = meshdefinition.getRoot();
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      PartDefinition right_leg_custom = rightLeg.addOrReplaceChild(
         "right_leg_custom",
         CubeListBuilder.create()
            .texOffs(0, 71)
            .mirror()
            .addBox(-3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(-0.3F))
            .mirror(false)
            .texOffs(50, 88)
            .mirror()
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.3F))
            .mirror(false),
         PartPose.ZERO
      );
      PartDefinition left_leg_custom = leftLeg.addOrReplaceChild(
         "left_leg_custom",
         CubeListBuilder.create()
            .texOffs(0, 71)
            .addBox(-3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(-0.3F))
            .texOffs(50, 88)
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.3F)),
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
