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

public class LeivekilthHelmetModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "leivekilth_helmet"), "main");

   public LeivekilthHelmetModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = meshdefinition.getRoot();
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition hat = root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition head_custom = head.addOrReplaceChild(
         "head_custom",
         CubeListBuilder.create()
            .texOffs(0, 14)
            .addBox(-4.0F, -31.5F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F))
            .texOffs(0, 45)
            .addBox(-7.0F, -29.5F, -5.0F, 14.0F, 1.0F, 2.0F, new CubeDeformation(0.001F))
            .texOffs(0, 0)
            .addBox(-5.0F, -30.5F, -5.0F, 10.0F, 3.0F, 10.0F, new CubeDeformation(0.0F))
            .texOffs(17, 60)
            .addBox(-5.0F, -27.5F, -5.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(60, 30)
            .addBox(-1.5F, -33.5F, -5.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(42, 65)
            .addBox(-0.5F, -35.5F, -5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.001F))
            .texOffs(60, 44)
            .addBox(-1.0F, -27.5F, -5.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(17, 60)
            .mirror()
            .addBox(3.0F, -27.5F, -5.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "head_r1",
         CubeListBuilder.create().texOffs(35, 65).addBox(-1.0F, -3.0F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(-0.001F)),
         PartPose.offsetAndRotation(1.5F, -33.5F, -4.0F, 0.0F, 0.0F, -0.3054F)
      );
      head_custom.addOrReplaceChild(
         "head_r2",
         CubeListBuilder.create().texOffs(60, 36).addBox(-0.1F, 0.0F, -1.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(-0.001F)),
         PartPose.offsetAndRotation(5.1F, -30.5F, -4.0F, 0.0F, 0.0F, 0.3927F)
      );
      head_custom.addOrReplaceChild(
         "head_r3",
         CubeListBuilder.create().texOffs(60, 40).addBox(-0.1F, -1.0F, -1.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(-0.001F)),
         PartPose.offsetAndRotation(5.1F, -27.5F, -4.0F, 0.0F, 0.0F, -0.3927F)
      );
      head_custom.addOrReplaceChild(
         "head_r4",
         CubeListBuilder.create().texOffs(28, 65).addBox(0.0F, -3.0F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(-0.001F)),
         PartPose.offsetAndRotation(-1.5F, -33.5F, -4.0F, 0.0F, 0.0F, 0.3054F)
      );
      head_custom.addOrReplaceChild(
         "head_r5",
         CubeListBuilder.create().texOffs(60, 40).addBox(-2.9F, -1.0F, -1.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(-0.001F)),
         PartPose.offsetAndRotation(-5.1F, -27.5F, -4.0F, 0.0F, 0.0F, 0.3927F)
      );
      head_custom.addOrReplaceChild(
         "head_r6",
         CubeListBuilder.create().texOffs(60, 36).addBox(-2.9F, 0.0F, -1.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(-0.001F)),
         PartPose.offsetAndRotation(-5.1F, -30.5F, -4.0F, 0.0F, 0.0F, -0.3927F)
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
