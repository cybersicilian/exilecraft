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

public class RakothKobekoHelmetModel<T extends KobekoEntity> extends KobekoModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rakothkobekohelmetmodel"), "main");

   public RakothKobekoHelmetModel(ModelPart root) {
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
            .texOffs(0, 0)
            .addBox(-3.0F, -4.0F, -5.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(0.1F))
            .texOffs(24, 12)
            .addBox(2.0F, -5.0F, -4.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.11F))
            .texOffs(0, 10)
            .addBox(-2.0F, -4.8F, -5.5F, 4.0F, 3.0F, 7.0F, new CubeDeformation(0.1F))
            .texOffs(24, 12)
            .mirror()
            .addBox(-4.0F, -5.0F, -4.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.11F))
            .mirror(false),
         PartPose.offset(0.0F, -2.0F, -5.0F)
      );
      PartDefinition cube_r1 = head.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(12, 29).addBox(-0.5F, -0.9212F, -0.2489F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.8984F, 1.8292F, -0.8727F, 0.0F, 0.0F)
      );
      PartDefinition cube_r2 = head.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(8, 29).addBox(-0.5F, -1.4539F, -0.7591F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0025F)),
         PartPose.offsetAndRotation(0.0F, -3.8984F, 1.8292F, -1.3526F, 0.0F, 0.0F)
      );
      PartDefinition cube_r3 = head.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(12, 29).addBox(-0.5F, -2.1F, -1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.8F, 1.5F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r4 = head.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(8, 29).addBox(-0.5F, -2.5F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0025F)),
         PartPose.offsetAndRotation(0.0F, -4.8F, -0.5F, -0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r5 = head.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(12, 29).addBox(-0.5F, -2.1F, -1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.8F, -1.5F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r6 = head.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(8, 29).addBox(-0.5F, -2.5F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0025F)),
         PartPose.offsetAndRotation(0.0F, -4.8F, -3.5F, -0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r7 = head.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create()
            .texOffs(0, 29)
            .addBox(-0.5025F, -3.9212F, -0.2489F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 29)
            .addBox(-3.6975F, -3.9212F, -0.2489F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.6F, -4.4984F, -4.3958F, 0.3491F, 0.0F, 0.0F)
      );
      PartDefinition cube_r8 = head.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create()
            .texOffs(4, 29)
            .addBox(-0.5025F, -3.4539F, -0.7591F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.01F))
            .texOffs(4, 29)
            .addBox(-3.6975F, -3.4539F, -0.7591F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(1.6F, -4.5984F, -4.6958F, 0.1309F, 0.0F, 0.0F)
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
