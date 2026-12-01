package net.saksolm.monsterexpansion.item.armor.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.client.KobekoModel;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class SkrytheKobekoHelmetModel<T extends KobekoEntity> extends KobekoModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "skrythekobekohelmetmodel"), "main");

   public SkrytheKobekoHelmetModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition Kobeko = partdefinition.addOrReplaceChild("Kobeko", CubeListBuilder.create(), PartPose.offset(0.0F, 16.9407F, 3.3704F));
      PartDefinition torso = Kobeko.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offset(0.0F, 1.8F, 0.0F));
      PartDefinition upper = torso.addOrReplaceChild("upper", CubeListBuilder.create(), PartPose.offset(0.0F, -3.9407F, -0.3704F));
      PartDefinition head = upper.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(15, 0)
            .addBox(-3.0F, -4.0F, -5.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(0.1F))
            .texOffs(0, 18)
            .addBox(-1.5F, -4.6F, -5.5F, 3.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -2.0F, -5.0F)
      );
      PartDefinition cube_r1 = head.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(14, 16)
            .mirror()
            .addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 7.0F, new CubeDeformation(-0.125F))
            .mirror(false)
            .texOffs(0, -10)
            .mirror()
            .addBox(0.0F, -0.2F, -1.0F, 0.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.7F, -3.7929F, 0.4929F, 0.7854F, 0.5236F, 0.0F)
      );
      PartDefinition cube_r2 = head.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(14, 16)
            .addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 7.0F, new CubeDeformation(-0.125F))
            .texOffs(0, -10)
            .addBox(0.0F, -0.2F, -1.0F, 0.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.7F, -3.7929F, 0.4929F, 0.7854F, -0.5236F, 0.0F)
      );
      PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(), PartPose.offset(0.0F, -2.0F, -1.0F));
      PartDefinition left_arm = upper.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offsetAndRotation(2.5F, -1.2F, -3.5F, 0.205F, -0.1866F, -0.1616F));
      PartDefinition right_arm = upper.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.5F, -1.2F, -3.5F, 0.205F, 0.1866F, 0.1616F));
      PartDefinition weapon = right_arm.addOrReplaceChild("weapon", CubeListBuilder.create(), PartPose.offsetAndRotation(0.4319F, 4.1944F, -4.2127F, -0.9163F, 0.0F, 0.0F));
      PartDefinition lower = torso.addOrReplaceChild("lower", CubeListBuilder.create(), PartPose.offset(0.0F, -3.9848F, -0.3486F));
      PartDefinition right_leg = lower.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.5F, 3.9848F, -2.1514F, -0.6109F, 0.0F, 0.0F));
      PartDefinition right_knee = right_leg.addOrReplaceChild("right_knee", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 3.0F, -0.5F, 1.0472F, 0.0F, 0.0F));
      PartDefinition right_foot = right_knee.addOrReplaceChild("right_foot", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, -0.4363F, 0.0F, 0.0F));
      PartDefinition left_leg = lower.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(1.5F, 3.9848F, -2.1514F, -0.6109F, 0.0F, 0.0F));
      PartDefinition left_knee = left_leg.addOrReplaceChild("left_knee", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 3.0F, -0.5F, 1.0472F, 0.0F, 0.0F));
      PartDefinition left_foot = left_knee.addOrReplaceChild("left_foot", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, -0.4363F, 0.0F, 0.0F));
      PartDefinition tail = lower.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 3.7895F, 0.3053F, 0.3491F, 0.0F, 0.0F));
      return LayerDefinition.create(meshdefinition, 64, 64);
   }
}
