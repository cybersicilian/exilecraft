package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.entity.animations.KobekoModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoModel<T extends KobekoEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "kobekomodel"), "main");
   public final ModelPart Kobeko;
   public final ModelPart torso;
   public final ModelPart upper;
   public final ModelPart head;
   public final ModelPart jaw;
   public final ModelPart left_arm;
   public final ModelPart right_arm;
   public final ModelPart weapon;
   public final ModelPart lower;
   public final ModelPart right_leg;
   public final ModelPart right_knee;
   public final ModelPart right_foot;
   public final ModelPart left_leg;
   public final ModelPart left_knee;
   public final ModelPart left_foot;
   public final ModelPart tail;

   public KobekoModel(ModelPart root) {
      this.Kobeko = root.getChild("Kobeko");
      this.torso = this.Kobeko.getChild("torso");
      this.upper = this.torso.getChild("upper");
      this.head = this.upper.getChild("head");
      this.jaw = this.head.getChild("jaw");
      this.left_arm = this.upper.getChild("left_arm");
      this.right_arm = this.upper.getChild("right_arm");
      this.weapon = this.right_arm.getChild("weapon");
      this.lower = this.torso.getChild("lower");
      this.right_leg = this.lower.getChild("right_leg");
      this.right_knee = this.right_leg.getChild("right_knee");
      this.right_foot = this.right_knee.getChild("right_foot");
      this.left_leg = this.lower.getChild("left_leg");
      this.left_knee = this.left_leg.getChild("left_knee");
      this.left_foot = this.left_knee.getChild("left_foot");
      this.tail = this.lower.getChild("tail");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition Kobeko = partdefinition.addOrReplaceChild("Kobeko", CubeListBuilder.create(), PartPose.offset(0.0F, 16.9407F, 3.3704F));
      PartDefinition torso = Kobeko.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offset(0.0F, 1.8F, 0.0F));
      PartDefinition upper = torso.addOrReplaceChild("upper", CubeListBuilder.create(), PartPose.offset(0.0F, -3.9407F, -0.3704F));
      PartDefinition cube_r1 = upper.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(25, 25).addBox(-2.5F, -1.0F, -2.0F, 5.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -2.0F, -4.0F, 0.6545F, 0.0F, 0.0F)
      );
      PartDefinition head = upper.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 15)
            .addBox(-3.0F, -4.0F, -5.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(8, 33)
            .addBox(-2.0F, -3.0F, -6.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 33)
            .addBox(-4.0F, -5.001F, -4.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(0, 33)
            .mirror()
            .addBox(2.0F, -5.001F, -4.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(0.0F, -2.0F, -5.0F)
      );
      PartDefinition jaw = head.addOrReplaceChild(
         "jaw",
         CubeListBuilder.create()
            .texOffs(0, 24)
            .addBox(-3.0F, 0.0F, -4.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(12, 36)
            .addBox(-2.0F, 0.0F, -5.0F, 4.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -2.0F, -1.0F)
      );
      PartDefinition cube_r2 = jaw.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(20, 34).addBox(-1.0F, 0.0F, -5.0F, 2.0F, 0.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1745F, 0.0F, 0.0F)
      );
      PartDefinition left_arm = upper.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offsetAndRotation(2.5F, -1.2F, -3.5F, 0.205F, -0.1866F, -0.1616F));
      PartDefinition cube_r3 = left_arm.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(40, 17).addBox(2.5F, -0.5F, -7.5F, 0.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.5F, -0.8F, -0.5F, 0.6545F, 0.0F, 0.0F)
      );
      PartDefinition right_arm = upper.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.5F, -1.2F, -3.5F, 0.205F, 0.1866F, 0.1616F));
      PartDefinition cube_r4 = right_arm.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(40, 17).mirror().addBox(-2.5F, -0.5F, -7.5F, 0.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(2.5F, -0.8F, -0.5F, 0.6545F, 0.0F, 0.0F)
      );
      PartDefinition weapon = right_arm.addOrReplaceChild("weapon", CubeListBuilder.create(), PartPose.offsetAndRotation(0.4319F, 4.1944F, -4.2127F, -0.9163F, 0.0F, 0.0F));
      PartDefinition lower = torso.addOrReplaceChild("lower", CubeListBuilder.create(), PartPose.offset(0.0F, -3.9848F, -0.3486F));
      PartDefinition cube_r5 = lower.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(25, 16).addBox(-2.5F, 0.0F, -4.0F, 5.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition right_leg = lower.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create().texOffs(32, 0).addBox(-1.6F, -1.0F, -1.5F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.5F, 3.9848F, -2.1514F, -0.6109F, 0.0F, 0.0F)
      );
      PartDefinition right_knee = right_leg.addOrReplaceChild(
         "right_knee",
         CubeListBuilder.create().texOffs(45, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, -0.5F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition right_foot = right_knee.addOrReplaceChild(
         "right_foot",
         CubeListBuilder.create().texOffs(50, 5).addBox(-2.0F, 0.2593F, -3.0F, 3.0F, 0.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, -0.4363F, 0.0F, 0.0F)
      );
      PartDefinition left_leg = lower.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create().texOffs(31, 8).addBox(-1.4F, -1.0F, -1.5F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.5F, 3.9848F, -2.1514F, -0.6109F, 0.0F, 0.0F)
      );
      PartDefinition left_knee = left_leg.addOrReplaceChild(
         "left_knee",
         CubeListBuilder.create().texOffs(45, 6).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, -0.5F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition left_foot = left_knee.addOrReplaceChild(
         "left_foot",
         CubeListBuilder.create().texOffs(50, 0).addBox(-1.0F, 0.2593F, -3.0F, 3.0F, 0.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, -0.4363F, 0.0F, 0.0F)
      );
      PartDefinition tail = lower.addOrReplaceChild(
         "tail",
         CubeListBuilder.create()
            .texOffs(21, 4)
            .addBox(-1.5F, -2.9621F, -0.6537F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 0)
            .addBox(-2.5F, -2.9621F, 1.3463F, 5.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.7895F, 0.3053F, 0.3491F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 64, 64);
   }

   public void setupAnim(KobekoEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.applyHeadRotation(entity, netHeadYaw, headPitch, ageInTicks);
      this.animateWalk(KobekoModelAnimations.walk, limbSwing, limbSwingAmount, 1.0F, 5.0F);
      this.animate(entity.idleAnimation, KobekoModelAnimations.idle, ageInTicks, 1.0F);
      this.animate(entity.attackFastAnimation, KobekoModelAnimations.attack_fast, ageInTicks, 1.0F);
      this.animate(entity.attackSlowAnimation, KobekoModelAnimations.attack_slow, ageInTicks, 1.0F);
      this.animate(entity.heavyIdleAnimation, KobekoModelAnimations.heavy_idle, ageInTicks, 1.0F);
      this.animate(entity.heavyIdleStartAnimation, KobekoModelAnimations.heavy_idle_start, ageInTicks, 1.0F);
      this.animate(entity.heavyIdleEndAnimation, KobekoModelAnimations.heavy_idle_end, ageInTicks, 1.0F);
      this.animate(entity.guardAnimation, KobekoModelAnimations.guard, ageInTicks, 1.0F);
      this.animate(entity.guardHitAnimation, KobekoModelAnimations.guard_hit, ageInTicks, 1.0F);
      this.animate(entity.staggerAnimation, KobekoModelAnimations.stagger, ageInTicks, 1.0F);
      this.animate(entity.heavyAttackChargeAnimation, KobekoModelAnimations.heavy_attack_charge, ageInTicks, 1.0F);
      this.animate(entity.heavyAttackStartAnimation, KobekoModelAnimations.heavy_attack_start, ageInTicks, 1.0F);
      this.animate(entity.heavyAttackHitAnimation, KobekoModelAnimations.heavy_attack_hit, ageInTicks, 1.0F);
      this.animate(entity.healStartAnimation, KobekoModelAnimations.heal_start, ageInTicks, 1.0F);
      this.animate(entity.healChargeAnimation, KobekoModelAnimations.heal_charge, ageInTicks, 1.0F);
      this.animate(entity.healThrowAnimation, KobekoModelAnimations.heal_throw, ageInTicks, 1.0F);
      this.animate(entity.faintFallAnimation, KobekoModelAnimations.faint_fall, ageInTicks, 1.0F);
      this.animate(entity.faintRecoverAnimation, KobekoModelAnimations.faint_recover, ageInTicks, 1.0F);
      this.animate(entity.selfHealAnimation, KobekoModelAnimations.self_heal, ageInTicks, 1.0F);
      this.animate(entity.flashAnimation, KobekoModelAnimations.flash, ageInTicks, 1.0F);
      this.animate(entity.gesture1Animation, KobekoModelAnimations.inspect_1, ageInTicks, 0.5F);
      this.animate(entity.gesture2Animation, KobekoModelAnimations.inspect_2, ageInTicks, 1.0F);
      this.animate(entity.gesture3Animation, KobekoModelAnimations.gesture, ageInTicks, 1.0F);
      this.animate(entity.gesture4Animation, KobekoModelAnimations.look_around, ageInTicks, 1.0F);
      this.animate(entity.gesture5Animation, KobekoModelAnimations.gesture_5, ageInTicks, 1.0F);
      this.animate(entity.tauntHitAnimation, KobekoModelAnimations.taunt_hit, ageInTicks, 1.0F);
      this.animate(entity.tauntHoldAnimation, KobekoModelAnimations.taunt_hold, ageInTicks, 1.0F);
      this.animate(entity.hornAnimation, KobekoModelAnimations.horn, ageInTicks, 0.5F);
      this.animate(entity.sitStartAnimation, KobekoModelAnimations.sit_start, ageInTicks, 1.0F);
      this.animate(entity.sitEndAnimation, KobekoModelAnimations.sit_end, ageInTicks, 1.0F);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.Kobeko.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.Kobeko;
   }

   private void applyHeadRotation(KobekoEntity entity, float pNetHeadYaw, float pHeadPitch, float pAgeInTicks) {
      pNetHeadYaw = Mth.clamp(pNetHeadYaw, -30.0F, 30.0F);
      this.head.yRot = pNetHeadYaw * (float) (Math.PI / 180.0);
      this.head.xRot = pHeadPitch * (float) (Math.PI / 180.0);
   }
}
