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

public class SkrytheHelmetModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "skrythe_helmet"), "main");

   public SkrytheHelmetModel(ModelPart root) {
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
            .texOffs(0, 64)
            .addBox(-4.5F, -32.5F, -4.0F, 9.0F, 8.0F, 8.0F, new CubeDeformation(0.5F))
            .texOffs(34, 67)
            .addBox(-1.5F, -33.25F, -5.0F, 3.0F, 7.0F, 10.0F, new CubeDeformation(0.25F))
            .texOffs(26, 57)
            .addBox(-5.5F, -30.5F, -4.75F, 11.0F, 3.0F, 7.0F, new CubeDeformation(0.25F)),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "Head_r1",
         CubeListBuilder.create()
            .texOffs(0, 42)
            .addBox(0.0F, 0.25F, -0.255F, 0.0F, 7.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(50, 55)
            .addBox(-0.5F, -0.25F, -0.255F, 1.0F, 0.5F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.0F, -33.25F, -4.245F, 0.5672F, 0.3491F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "Head_r2",
         CubeListBuilder.create()
            .texOffs(0, 42)
            .addBox(0.0F, 0.25F, -0.255F, 0.0F, 7.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(50, 55)
            .addBox(-0.5F, -0.25F, -0.255F, 1.0F, 0.5F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0F, -33.25F, -4.245F, 0.5672F, -0.3491F, 0.0F)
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
