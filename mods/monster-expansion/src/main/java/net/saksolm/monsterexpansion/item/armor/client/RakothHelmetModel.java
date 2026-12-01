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

public class RakothHelmetModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rakoth_helmet"), "main");

   public RakothHelmetModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = meshdefinition.getRoot();
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition head_custom = head.addOrReplaceChild(
         "head_custom",
         CubeListBuilder.create()
            .texOffs(1, 60)
            .addBox(-4.0F, -32.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F))
            .texOffs(7, 42)
            .addBox(-1.5F, -32.8F, -5.0F, 3.0F, 7.0F, 10.0F, new CubeDeformation(0.25F))
            .texOffs(26, 52)
            .addBox(-5.0F, -31.0F, -5.0F, 10.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "body_r1",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(44, 65)
            .addBox(5.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-3.0F, -26.9825F, 4.6103F, -0.3491F, 0.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "body_r2",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(44, 65)
            .addBox(5.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, -26.9825F, 4.6103F, -0.0436F, 0.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "body_r3",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(44, 65)
            .addBox(-7.2F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.1F, -32.3825F, 2.1103F, 2.0508F, 0.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "body_r4",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(44, 65)
            .addBox(-7.2F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(3.1F, -32.3825F, 2.1103F, 1.7453F, 0.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "body_r5",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(44, 65)
            .addBox(-7.2F, -1.3175F, -1.8103F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(3.1F, -33.8825F, -3.4897F, 1.7453F, 0.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "body_r6",
         CubeListBuilder.create()
            .texOffs(44, 65)
            .mirror()
            .addBox(-1.0F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(44, 65)
            .addBox(-7.2F, -0.7542F, -2.2764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.1F, -33.8825F, -3.4897F, 2.0508F, 0.0F, 0.0F)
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
