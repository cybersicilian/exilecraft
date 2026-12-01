package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.animation.AnimationDefinition;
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
import net.minecraft.world.entity.AnimationState;
import net.saksolm.monsterexpansion.entity.animations.RhyzaAnimationState;
import net.saksolm.monsterexpansion.entity.animations.RhyzaModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.BoneTransform;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class RhyzaModel<T extends RhyzaEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "rhyzamodel"), "main");
   private long frameAnimHash = 0L;
   private int frameAnimBit = 0;
   private final ModelPart Rhyza;
   private final ModelPart torso;
   private final ModelPart lower;
   private final ModelPart hip;
   private final ModelPart left_leg;
   private final ModelPart left_knee;
   private final ModelPart left_upper_foot;
   private final ModelPart left_lower_foot;
   private final ModelPart toe_1;
   private final ModelPart toe_2;
   private final ModelPart toe_3;
   private final ModelPart tails;
   private final ModelPart right_tail;
   private final ModelPart right_tail_1;
   private final ModelPart right_tail_2;
   private final ModelPart right_tail_3;
   private final ModelPart right_tail_4;
   private final ModelPart left_tail;
   private final ModelPart left_tail_1;
   private final ModelPart left_tail_2;
   private final ModelPart left_tail_3;
   private final ModelPart left_tail_4;
   private final ModelPart right_leg;
   private final ModelPart right_knee;
   private final ModelPart right_upper_foot;
   private final ModelPart right_lower_foot;
   private final ModelPart toe_6;
   private final ModelPart toe_5;
   private final ModelPart toe_4;
   private final ModelPart upper;
   private final ModelPart left_arm;
   private final ModelPart left_forearm;
   private final ModelPart left_claw;
   private final ModelPart finger_4;
   private final ModelPart finger_5;
   private final ModelPart finger_6;
   private final ModelPart left_thumb;
   private final ModelPart right_arm;
   private final ModelPart right_forearm;
   private final ModelPart right_claw;
   private final ModelPart finger_1;
   private final ModelPart finger_2;
   private final ModelPart finger_3;
   private final ModelPart right_thumb;
   private final ModelPart lower_neck;
   private final ModelPart upper_neck;
   private final ModelPart head;
   private final ModelPart antennas;
   private final ModelPart left_antenna;
   private final ModelPart la_1;
   private final ModelPart la_2;
   private final ModelPart la_3;
   private final ModelPart la_4;
   private final ModelPart la_5;
   private final ModelPart ra_6;
   private final ModelPart ra_7;
   private final ModelPart ra_8;
   private final ModelPart right_antenna;
   private final ModelPart ra_1;
   private final ModelPart ra_2;
   private final ModelPart ra_3;
   private final ModelPart ra_4;
   private final ModelPart ra_5;
   private final ModelPart jaw;
   private final ModelPart[] spineBones;
   private final Map<String, Optional<ModelPart>> partCache = new HashMap<>();

   public RhyzaModel(ModelPart root) {
      this.Rhyza = root.getChild("Rhyza");
      this.torso = this.Rhyza.getChild("torso");
      this.lower = this.torso.getChild("lower");
      this.hip = this.lower.getChild("hip");
      this.left_leg = this.hip.getChild("left_leg");
      this.left_knee = this.left_leg.getChild("left_knee");
      this.left_upper_foot = this.left_knee.getChild("left_upper_foot");
      this.left_lower_foot = this.left_upper_foot.getChild("left_lower_foot");
      this.toe_1 = this.left_lower_foot.getChild("toe_1");
      this.toe_2 = this.left_lower_foot.getChild("toe_2");
      this.toe_3 = this.left_lower_foot.getChild("toe_3");
      this.tails = this.hip.getChild("tails");
      this.right_tail = this.tails.getChild("right_tail");
      this.right_tail_1 = this.right_tail.getChild("right_tail_1");
      this.right_tail_2 = this.right_tail_1.getChild("right_tail_2");
      this.right_tail_3 = this.right_tail_2.getChild("right_tail_3");
      this.right_tail_4 = this.right_tail_3.getChild("right_tail_4");
      this.left_tail = this.tails.getChild("left_tail");
      this.left_tail_1 = this.left_tail.getChild("left_tail_1");
      this.left_tail_2 = this.left_tail_1.getChild("left_tail_2");
      this.left_tail_3 = this.left_tail_2.getChild("left_tail_3");
      this.left_tail_4 = this.left_tail_3.getChild("left_tail_4");
      this.right_leg = this.hip.getChild("right_leg");
      this.right_knee = this.right_leg.getChild("right_knee");
      this.right_upper_foot = this.right_knee.getChild("right_upper_foot");
      this.right_lower_foot = this.right_upper_foot.getChild("right_lower_foot");
      this.toe_6 = this.right_lower_foot.getChild("toe_6");
      this.toe_5 = this.right_lower_foot.getChild("toe_5");
      this.toe_4 = this.right_lower_foot.getChild("toe_4");
      this.upper = this.torso.getChild("upper");
      this.left_arm = this.upper.getChild("left_arm");
      this.left_forearm = this.left_arm.getChild("left_forearm");
      this.left_claw = this.left_forearm.getChild("left_claw");
      this.finger_4 = this.left_claw.getChild("finger_4");
      this.finger_5 = this.left_claw.getChild("finger_5");
      this.finger_6 = this.left_claw.getChild("finger_6");
      this.left_thumb = this.left_claw.getChild("left_thumb");
      this.right_arm = this.upper.getChild("right_arm");
      this.right_forearm = this.right_arm.getChild("right_forearm");
      this.right_claw = this.right_forearm.getChild("right_claw");
      this.finger_1 = this.right_claw.getChild("finger_1");
      this.finger_2 = this.right_claw.getChild("finger_2");
      this.finger_3 = this.right_claw.getChild("finger_3");
      this.right_thumb = this.right_claw.getChild("right_thumb");
      this.lower_neck = this.upper.getChild("lower_neck");
      this.upper_neck = this.lower_neck.getChild("upper_neck");
      this.head = this.upper_neck.getChild("head");
      this.antennas = this.head.getChild("antennas");
      this.left_antenna = this.antennas.getChild("left_antenna");
      this.la_1 = this.left_antenna.getChild("la_1");
      this.la_2 = this.la_1.getChild("la_2");
      this.la_3 = this.la_2.getChild("la_3");
      this.la_4 = this.la_3.getChild("la_4");
      this.la_5 = this.la_4.getChild("la_5");
      this.ra_6 = this.la_2.getChild("ra_6");
      this.ra_7 = this.ra_6.getChild("ra_7");
      this.ra_8 = this.ra_7.getChild("ra_8");
      this.right_antenna = this.antennas.getChild("right_antenna");
      this.ra_1 = this.right_antenna.getChild("ra_1");
      this.ra_2 = this.ra_1.getChild("ra_2");
      this.ra_3 = this.ra_2.getChild("ra_3");
      this.ra_4 = this.ra_3.getChild("ra_4");
      this.ra_5 = this.ra_4.getChild("ra_5");
      this.jaw = this.head.getChild("jaw");
      this.spineBones = new ModelPart[]{
         this.lower_neck,
         this.upper_neck,
         this.right_tail,
         this.right_tail_1,
         this.right_tail_2,
         this.right_tail_3,
         this.right_tail_4,
         this.left_tail,
         this.left_tail_1,
         this.left_tail_2,
         this.left_tail_3,
         this.left_tail_4
      };
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition Rhyza = partdefinition.addOrReplaceChild("Rhyza", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -11.0F, -13.0F, -0.3491F, 0.0F, 0.0F));
      PartDefinition torso = Rhyza.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offset(0.0F, 2.0F, 11.0F));
      PartDefinition lower = torso.addOrReplaceChild("lower", CubeListBuilder.create(), PartPose.offset(0.0F, -9.0F, -11.0F));
      PartDefinition cube_r1 = lower.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(160, 82).addBox(-6.0F, -9.0F, -15.0F, 12.0F, 13.0F, 25.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 9.0F, 11.0F, -0.1222F, 0.0F, 0.0F)
      );
      PartDefinition hip = lower.addOrReplaceChild("hip", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 5.0F, 20.0F, -0.1309F, 0.0F, 0.0F));
      PartDefinition cube_r2 = hip.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(150, 43).addBox(-7.0F, -9.0F, -9.0F, 14.0F, 15.0F, 16.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 4.0F, 3.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition left_leg = hip.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(7.0F, 4.0F, 3.0F, 0.7109F, -0.0741F, -0.3414F));
      PartDefinition cube_r3 = left_leg.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(103, 83).addBox(3.0F, -5.0F, -7.0F, 7.0F, 25.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 0.0F, 0.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition left_knee = left_leg.addOrReplaceChild(
         "left_knee", CubeListBuilder.create(), PartPose.offsetAndRotation(1.0F, 17.3057F, 5.5106F, 0.4559F, 0.2036F, 0.1644F)
      );
      PartDefinition cube_r4 = left_knee.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(0, 64).addBox(-3.0F, -5.0F, -7.0F, 6.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.0F, -1.0F, 1.5708F, 0.0F, 0.0F)
      );
      PartDefinition cube_r5 = left_knee.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(29, 72).addBox(-1.8282F, -7.3567F, -5.3094F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.0F, -1.0F, 1.5708F, 0.0F, 0.6981F)
      );
      PartDefinition left_upper_foot = left_knee.addOrReplaceChild("left_upper_foot", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 12.0F));
      PartDefinition cube_r6 = left_upper_foot.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create()
            .texOffs(27, 114)
            .addBox(-2.0F, -2.0F, -14.0F, 4.0F, 5.0F, 7.0F, new CubeDeformation(0.0F))
            .texOffs(0, 103)
            .addBox(-3.0F, -2.0F, -7.0F, 6.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .texOffs(0, 91)
            .addBox(-4.0F, -4.0F, 0.0F, 8.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.0908F, 0.0F, 0.0F)
      );
      PartDefinition left_lower_foot = left_upper_foot.addOrReplaceChild(
         "left_lower_foot",
         CubeListBuilder.create().texOffs(43, 110).addBox(-3.0F, -2.0F, -4.0F, 6.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 13.0F, -7.0F, 0.4363F, 0.0F, 0.0F)
      );
      PartDefinition cube_r7 = left_lower_foot.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(61, 86).addBox(-4.0F, 0.0F, -14.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -13.0F, 7.0F, 1.0908F, 0.0F, 0.0F)
      );
      PartDefinition toe_1 = left_lower_foot.addOrReplaceChild(
         "toe_1",
         CubeListBuilder.create()
            .texOffs(49, 91)
            .addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(80, 96)
            .addBox(0.0F, -2.0F, -10.0F, 0.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, 0.0F, -3.0F, -1.0854F, -0.0058F, 0.1266F)
      );
      PartDefinition toe_2 = left_lower_foot.addOrReplaceChild(
         "toe_2",
         CubeListBuilder.create()
            .texOffs(59, 94)
            .addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(80, 92)
            .addBox(0.0F, -2.0F, -10.0F, 0.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, -3.0F, -1.0875F, 0.0347F, 0.0493F)
      );
      PartDefinition toe_3 = left_lower_foot.addOrReplaceChild(
         "toe_3",
         CubeListBuilder.create()
            .texOffs(50, 102)
            .addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(80, 88)
            .addBox(0.0F, -2.0F, -10.0F, 0.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 0.0F, -3.0F, -1.0927F, 0.075F, -0.0283F)
      );
      PartDefinition tails = hip.addOrReplaceChild("tails", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -4.5382F, 6.113F, -0.1745F, 0.0F, 0.0F));
      PartDefinition right_tail = tails.addOrReplaceChild("right_tail", CubeListBuilder.create(), PartPose.offset(-3.0F, -1.4462F, -0.6746F));
      PartDefinition cube_r8 = right_tail.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(156, 28).addBox(-6.0F, -9.0F, 7.0F, 6.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, 10.4462F, -3.3254F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition right_tail_1 = right_tail.addOrReplaceChild("right_tail_1", CubeListBuilder.create(), PartPose.offset(-3.0F, -2.5538F, 5.6746F));
      PartDefinition cube_r9 = right_tail_1.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(135, 33)
            .mirror()
            .addBox(-6.0F, -9.0F, 13.0F, 5.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 13.0F, -9.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition right_tail_2 = right_tail_1.addOrReplaceChild("right_tail_2", CubeListBuilder.create(), PartPose.offset(0.0F, -4.0F, 9.0F));
      PartDefinition cube_r10 = right_tail_2.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(161, 3)
            .mirror()
            .addBox(-6.0F, -9.0F, 23.0F, 4.0F, 5.0F, 15.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 17.0F, -18.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition right_tail_3 = right_tail_2.addOrReplaceChild("right_tail_3", CubeListBuilder.create(), PartPose.offset(0.0F, -6.0F, 14.0F));
      PartDefinition cube_r11 = right_tail_3.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create()
            .texOffs(140, 10)
            .mirror()
            .addBox(-6.0F, -9.0F, 38.0F, 3.0F, 3.0F, 14.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 23.0F, -32.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition right_tail_4 = right_tail_3.addOrReplaceChild("right_tail_4", CubeListBuilder.create(), PartPose.offset(0.0F, -5.0F, 13.0F));
      PartDefinition cube_r12 = right_tail_4.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create()
            .texOffs(117, 10)
            .mirror()
            .addBox(-6.0F, -9.0F, 52.0F, 2.0F, 2.0F, 18.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(118, 19)
            .mirror()
            .addBox(-7.0F, -10.0F, 70.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 28.0F, -45.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition left_tail = tails.addOrReplaceChild("left_tail", CubeListBuilder.create(), PartPose.offset(3.0F, -1.4462F, -0.6746F));
      PartDefinition cube_r13 = left_tail.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(156, 28).mirror().addBox(0.0F, -9.0F, 7.0F, 6.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-3.0F, 10.4462F, -3.3254F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition left_tail_1 = left_tail.addOrReplaceChild("left_tail_1", CubeListBuilder.create(), PartPose.offset(3.0F, -2.5538F, 5.6746F));
      PartDefinition cube_r14 = left_tail_1.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(135, 33).addBox(1.0F, -9.0F, 13.0F, 5.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 13.0F, -9.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition left_tail_2 = left_tail_1.addOrReplaceChild("left_tail_2", CubeListBuilder.create(), PartPose.offset(0.0F, -4.0F, 9.0F));
      PartDefinition cube_r15 = left_tail_2.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(161, 3).addBox(2.0F, -9.0F, 23.0F, 4.0F, 5.0F, 15.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 17.0F, -18.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition left_tail_3 = left_tail_2.addOrReplaceChild("left_tail_3", CubeListBuilder.create(), PartPose.offset(0.0F, -6.0F, 14.0F));
      PartDefinition cube_r16 = left_tail_3.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(140, 10).addBox(3.0F, -9.0F, 38.0F, 3.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 23.0F, -32.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition left_tail_4 = left_tail_3.addOrReplaceChild("left_tail_4", CubeListBuilder.create(), PartPose.offset(0.0F, -5.0F, 13.0F));
      PartDefinition cube_r17 = left_tail_4.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(118, 19)
            .addBox(3.0F, -10.0F, 70.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(117, 10)
            .addBox(4.0F, -9.0F, 52.0F, 2.0F, 2.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 28.0F, -45.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition right_leg = hip.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offsetAndRotation(-8.0F, 4.0F, 3.0F, 0.7109F, 0.0741F, 0.3414F));
      PartDefinition cube_r18 = right_leg.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create()
            .texOffs(103, 83)
            .mirror()
            .addBox(-10.0F, -5.0F, -7.0F, 7.0F, 25.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.0F, 0.0F, 0.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition right_knee = right_leg.addOrReplaceChild(
         "right_knee", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 17.3057F, 5.5106F, 0.4559F, -0.2036F, -0.1644F)
      );
      PartDefinition cube_r19 = right_knee.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create().texOffs(0, 64).mirror().addBox(-3.0F, -5.0F, -7.0F, 6.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0F, -3.0F, -1.0F, 1.5708F, 0.0F, 0.0F)
      );
      PartDefinition cube_r20 = right_knee.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(29, 72)
            .mirror()
            .addBox(-7.1718F, -7.3567F, -5.3094F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -3.0F, -1.0F, 1.5708F, 0.0F, -0.6981F)
      );
      PartDefinition right_upper_foot = right_knee.addOrReplaceChild("right_upper_foot", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 12.0F));
      PartDefinition cube_r21 = right_upper_foot.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(27, 114)
            .mirror()
            .addBox(-2.0F, -2.0F, -14.0F, 4.0F, 5.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 103)
            .mirror()
            .addBox(-3.0F, -2.0F, -7.0F, 6.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 91)
            .mirror()
            .addBox(-4.0F, -4.0F, 0.0F, 8.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.0908F, 0.0F, 0.0F)
      );
      PartDefinition right_lower_foot = right_upper_foot.addOrReplaceChild(
         "right_lower_foot",
         CubeListBuilder.create()
            .texOffs(43, 110)
            .mirror()
            .addBox(-3.0F, -2.0F, -4.0F, 6.0F, 3.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 13.0F, -7.0F, 0.4363F, 0.0F, 0.0F)
      );
      PartDefinition cube_r22 = right_lower_foot.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create().texOffs(61, 86).mirror().addBox(2.0F, 0.0F, -14.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0F, -13.0F, 7.0F, 1.0908F, 0.0F, 0.0F)
      );
      PartDefinition toe_6 = right_lower_foot.addOrReplaceChild(
         "toe_6",
         CubeListBuilder.create()
            .texOffs(49, 91)
            .mirror()
            .addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(80, 96)
            .mirror()
            .addBox(0.0F, -2.0F, -10.0F, 0.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-3.0F, 0.0F, -3.0F, -1.0854F, 0.0058F, -0.1266F)
      );
      PartDefinition toe_5 = right_lower_foot.addOrReplaceChild(
         "toe_5",
         CubeListBuilder.create()
            .texOffs(59, 94)
            .mirror()
            .addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(80, 92)
            .mirror()
            .addBox(0.0F, -2.0F, -10.0F, 0.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, -3.0F, -1.0875F, -0.0347F, -0.0493F)
      );
      PartDefinition toe_4 = right_lower_foot.addOrReplaceChild(
         "toe_4",
         CubeListBuilder.create()
            .texOffs(50, 102)
            .mirror()
            .addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(80, 88)
            .mirror()
            .addBox(0.0F, -2.0F, -10.0F, 0.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(3.0F, 0.0F, -3.0F, -1.0927F, -0.075F, 0.0283F)
      );
      PartDefinition upper = torso.addOrReplaceChild("upper", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -7.0F, -16.0F, 0.829F, 0.0F, 0.0F));
      PartDefinition cube_r23 = upper.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create().texOffs(75, 4).mirror().addBox(-4.0F, -8.5F, 0.0F, 4.0F, 17.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-8.0F, -5.7763F, -5.067F, -1.2898F, 0.4478F, -0.9828F)
      );
      PartDefinition cube_r24 = upper.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(179, 121)
            .addBox(-8.0F, -9.0F, 7.0F, 16.0F, 17.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(66, 13)
            .addBox(-8.0F, -9.0F, -11.0F, 16.0F, 17.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, -1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r25 = upper.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(84, 8).addBox(-8.0F, -4.0F, 0.0F, 16.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -10.0263F, 2.2942F, -2.0944F, 0.0F, 0.0F)
      );
      PartDefinition cube_r26 = upper.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(75, 4).addBox(0.0F, -8.5F, 0.0F, 4.0F, 17.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.0F, -5.7763F, -5.067F, -1.2898F, -0.4478F, 0.9828F)
      );
      PartDefinition left_arm = upper.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offsetAndRotation(7.0F, 4.0F, -2.0F, -0.5865F, -0.3093F, -0.4295F));
      PartDefinition cube_r27 = left_arm.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create()
            .texOffs(90, 121)
            .addBox(4.0F, -3.0F, -3.0F, 8.0F, 11.0F, 13.0F, new CubeDeformation(0.0F))
            .texOffs(134, 124)
            .addBox(4.0F, -3.0F, 10.0F, 8.0F, 11.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(130, 75)
            .addBox(6.0F, -1.0F, 10.0F, 4.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.0F, 0.0F, 2.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition left_forearm = left_arm.addOrReplaceChild(
         "left_forearm", CubeListBuilder.create(), PartPose.offsetAndRotation(1.0F, 20.0F, 13.0F, -0.747F, 0.3424F, 0.4924F)
      );
      PartDefinition cube_r28 = left_forearm.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create().texOffs(2, 135).addBox(-2.0F, -2.0F, -5.0F, 4.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -7.7066F, -8.3193F, -0.5236F, 0.0F, 0.0F)
      );
      PartDefinition cube_r29 = left_forearm.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create().texOffs(3, 144).addBox(-3.0F, -3.0F, -6.0F, 6.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.1103F, -4.4626F, -0.8727F, 0.0F, 0.0F)
      );
      PartDefinition cube_r30 = left_forearm.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create()
            .texOffs(0, 119)
            .addBox(4.0F, -3.0F, 18.0F, 8.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .texOffs(23, 127)
            .addBox(5.0F, -2.0F, 22.0F, 6.0F, 9.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -20.0F, -11.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition left_claw = left_forearm.addOrReplaceChild(
         "left_claw", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 13.0F, 5.0F, 0.0939F, -0.3367F, -0.2778F)
      );
      PartDefinition cube_r31 = left_claw.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create().texOffs(50, 128).addBox(5.0F, 0.0F, 36.0F, 6.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -33.0F, -16.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition finger_4 = left_claw.addOrReplaceChild("finger_4", CubeListBuilder.create(), PartPose.offsetAndRotation(3.0F, 6.0F, 3.0F, -1.177F, -0.0946F, -0.0835F));
      PartDefinition cube_r32 = finger_4.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create()
            .texOffs(70, 105)
            .addBox(11.0F, 0.0F, 44.0F, 0.0F, 5.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(23, 101)
            .addBox(10.0F, 0.0F, 43.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.0F, -39.0F, -19.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition finger_5 = left_claw.addOrReplaceChild("finger_5", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 6.0F, 3.0F, -1.1773F, -0.0101F, 0.0166F));
      PartDefinition cube_r33 = finger_5.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create()
            .texOffs(70, 99)
            .addBox(8.0F, 0.0F, 44.0F, 0.0F, 5.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(38, 97)
            .addBox(7.0F, 0.0F, 43.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -39.0F, -19.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition finger_6 = left_claw.addOrReplaceChild("finger_6", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.0F, 6.0F, 3.0F, -1.1692F, 0.0739F, 0.1169F));
      PartDefinition cube_r34 = finger_6.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create()
            .texOffs(70, 93)
            .addBox(5.0F, 0.0F, 44.0F, 0.0F, 5.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(27, 91)
            .addBox(4.0F, 0.0F, 43.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, -39.0F, -19.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition left_thumb = left_claw.addOrReplaceChild(
         "left_thumb", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.682F, 0.6574F, 0.0478F, -1.3684F, 0.8643F, -0.5805F)
      );
      PartDefinition cube_r35 = left_thumb.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create()
            .texOffs(55, 121)
            .addBox(-2.0F, 0.0F, 38.0F, 7.0F, 5.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(38, 91)
            .addBox(2.0F, 0.0F, 37.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.318F, -33.6574F, -16.0478F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition right_arm = upper.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offsetAndRotation(-7.0F, 4.0F, -2.0F, -0.5865F, 0.3093F, 0.4295F));
      PartDefinition cube_r36 = right_arm.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create()
            .texOffs(134, 124)
            .mirror()
            .addBox(-12.0F, -3.0F, 10.0F, 8.0F, 11.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(90, 121)
            .mirror()
            .addBox(-12.0F, -3.0F, -3.0F, 8.0F, 11.0F, 13.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(130, 75)
            .mirror()
            .addBox(-10.0F, -1.0F, 10.0F, 4.0F, 7.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.0F, 0.0F, 2.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition right_forearm = right_arm.addOrReplaceChild(
         "right_forearm", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.0F, 20.0F, 13.0F, -0.747F, -0.3424F, -0.4924F)
      );
      PartDefinition cube_r37 = right_forearm.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create().texOffs(2, 135).mirror().addBox(-2.0F, -2.0F, -5.0F, 4.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0F, -7.7066F, -8.3193F, -0.5236F, 0.0F, 0.0F)
      );
      PartDefinition cube_r38 = right_forearm.addOrReplaceChild(
         "cube_r38",
         CubeListBuilder.create().texOffs(3, 144).mirror().addBox(-3.0F, -3.0F, -6.0F, 6.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0F, -3.1103F, -4.4626F, -0.8727F, 0.0F, 0.0F)
      );
      PartDefinition cube_r39 = right_forearm.addOrReplaceChild(
         "cube_r39",
         CubeListBuilder.create()
            .texOffs(0, 119)
            .mirror()
            .addBox(-12.0F, -3.0F, 18.0F, 8.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(23, 127)
            .mirror()
            .addBox(-11.0F, -2.0F, 22.0F, 6.0F, 9.0F, 14.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -20.0F, -11.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition right_claw = right_forearm.addOrReplaceChild(
         "right_claw", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 13.0F, 5.0F, 0.0939F, 0.3367F, 0.2778F)
      );
      PartDefinition cube_r40 = right_claw.addOrReplaceChild(
         "cube_r40",
         CubeListBuilder.create()
            .texOffs(50, 128)
            .mirror()
            .addBox(-11.0F, 0.0F, 36.0F, 6.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -33.0F, -16.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition finger_1 = right_claw.addOrReplaceChild(
         "finger_1", CubeListBuilder.create(), PartPose.offsetAndRotation(3.0F, 6.0F, 3.0F, -1.1692F, -0.0739F, -0.1169F)
      );
      PartDefinition cube_r41 = finger_1.addOrReplaceChild(
         "cube_r41",
         CubeListBuilder.create()
            .texOffs(70, 93)
            .mirror()
            .addBox(-5.0F, 0.0F, 44.0F, 0.0F, 5.0F, 16.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(27, 91)
            .mirror()
            .addBox(-6.0F, 0.0F, 43.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, -39.0F, -19.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition finger_2 = right_claw.addOrReplaceChild("finger_2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 6.0F, 3.0F, -1.1773F, 0.0101F, -0.0166F));
      PartDefinition cube_r42 = finger_2.addOrReplaceChild(
         "cube_r42",
         CubeListBuilder.create()
            .texOffs(38, 97)
            .mirror()
            .addBox(-9.0F, 0.0F, 43.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(70, 99)
            .mirror()
            .addBox(-8.0F, 0.0F, 44.0F, 0.0F, 5.0F, 16.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -39.0F, -19.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition finger_3 = right_claw.addOrReplaceChild("finger_3", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.0F, 6.0F, 3.0F, -1.177F, 0.0946F, 0.0835F));
      PartDefinition cube_r43 = finger_3.addOrReplaceChild(
         "cube_r43",
         CubeListBuilder.create()
            .texOffs(23, 101)
            .mirror()
            .addBox(-12.0F, 0.0F, 43.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(70, 105)
            .mirror()
            .addBox(-11.0F, 0.0F, 44.0F, 0.0F, 5.0F, 16.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.0F, -39.0F, -19.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition right_thumb = right_claw.addOrReplaceChild(
         "right_thumb", CubeListBuilder.create(), PartPose.offsetAndRotation(3.682F, 0.6574F, 0.0478F, -1.3684F, -0.8643F, 0.5805F)
      );
      PartDefinition cube_r44 = right_thumb.addOrReplaceChild(
         "cube_r44",
         CubeListBuilder.create()
            .texOffs(38, 91)
            .mirror()
            .addBox(-5.0F, 0.0F, 37.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(55, 121)
            .mirror()
            .addBox(-5.0F, 0.0F, 38.0F, 7.0F, 5.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.318F, -33.6574F, -16.0478F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition lower_neck = upper.addOrReplaceChild("lower_neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 3.0F, -5.0F, -0.2182F, 0.0F, 0.0F));
      PartDefinition cube_r45 = lower_neck.addOrReplaceChild(
         "cube_r45",
         CubeListBuilder.create()
            .texOffs(90, 151)
            .mirror()
            .addBox(-4.0F, -5.0F, 0.0F, 4.0F, 10.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-6.0F, -10.3387F, -5.0975F, -1.0257F, 0.2909F, -0.4418F)
      );
      PartDefinition cube_r46 = lower_neck.addOrReplaceChild(
         "cube_r46",
         CubeListBuilder.create().texOffs(89, 146).addBox(-6.0F, -4.0F, 0.0F, 12.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -13.2066F, -1.0017F, -1.2217F, 0.0F, 0.0F)
      );
      PartDefinition cube_r47 = lower_neck.addOrReplaceChild(
         "cube_r47",
         CubeListBuilder.create().texOffs(90, 151).addBox(0.0F, -5.0F, 0.0F, 4.0F, 10.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(6.0F, -10.3387F, -5.0975F, -1.0257F, -0.2909F, 0.4418F)
      );
      PartDefinition cube_r48 = lower_neck.addOrReplaceChild(
         "cube_r48",
         CubeListBuilder.create().texOffs(66, 49).addBox(-6.0F, -7.0F, -10.0F, 12.0F, 15.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -1.0F, -0.9599F, 0.0F, 0.0F)
      );
      PartDefinition upper_neck = lower_neck.addOrReplaceChild("upper_neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -6.0F, -8.0F, 0.1309F, 0.0F, 0.0F));
      PartDefinition cube_r49 = upper_neck.addOrReplaceChild(
         "cube_r49",
         CubeListBuilder.create()
            .texOffs(0, 53)
            .addBox(-4.0F, -6.0F, -8.0F, 8.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(23, 48)
            .addBox(-4.0F, -6.0F, -5.0F, 8.0F, 12.0F, 11.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7418F, 0.0F, 0.0F)
      );
      PartDefinition head = upper_neck.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -6.0F, -3.0F, -0.2182F, 0.0F, 0.0F));
      PartDefinition cube_r50 = head.addOrReplaceChild(
         "cube_r50",
         CubeListBuilder.create().texOffs(9, 32).mirror().addBox(-3.0F, 2.0F, -3.0F, 5.0F, 2.0F, 9.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(3.0F, 3.0F, -4.0F, 0.2706F, 0.2527F, 0.0689F)
      );
      PartDefinition cube_r51 = head.addOrReplaceChild(
         "cube_r51",
         CubeListBuilder.create().texOffs(9, 32).addBox(-2.0F, 2.0F, -3.0F, 5.0F, 2.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 3.0F, -4.0F, 0.2706F, -0.2527F, -0.0689F)
      );
      PartDefinition cube_r52 = head.addOrReplaceChild(
         "cube_r52",
         CubeListBuilder.create()
            .texOffs(7, 1)
            .mirror()
            .addBox(-3.0F, -5.0F, -2.0F, 5.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(29, 20)
            .mirror()
            .addBox(-1.3F, -5.0F, -5.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(161, 123)
            .mirror()
            .addBox(-3.0F, -5.0F, 6.0F, 5.0F, 9.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(3.0F, 3.0F, -4.0F, 0.2706F, 0.2527F, 0.0692F)
      );
      PartDefinition cube_r53 = head.addOrReplaceChild(
         "cube_r53",
         CubeListBuilder.create().texOffs(7, 15).mirror().addBox(-3.0F, -1.0F, -5.0F, 5.0F, 3.0F, 11.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(3.0F, 3.0F, -4.0F, 0.2706F, 0.2527F, 0.0695F)
      );
      PartDefinition cube_r54 = head.addOrReplaceChild(
         "cube_r54",
         CubeListBuilder.create()
            .texOffs(26, 0)
            .mirror()
            .addBox(-4.1895F, -2.0F, -2.9333F, 5.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(3.1895F, 1.8851F, -6.5667F, 0.3365F, 0.6699F, 0.2139F)
      );
      PartDefinition cube_r55 = head.addOrReplaceChild(
         "cube_r55",
         CubeListBuilder.create()
            .texOffs(20, 49)
            .mirror()
            .addBox(0.0F, 1.0F, -2.0F, 0.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(31, 20)
            .mirror()
            .addBox(-3.0F, -2.0F, -4.0F, 4.0F, 3.0F, 11.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(23, 54)
            .mirror()
            .addBox(-1.0F, 1.0F, -2.99F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.0F, 6.0F, -12.0F, 0.2706F, 0.2527F, 0.0695F)
      );
      PartDefinition cube_r56 = head.addOrReplaceChild(
         "cube_r56",
         CubeListBuilder.create()
            .texOffs(31, 20)
            .addBox(-1.0F, -2.0F, -4.0F, 4.0F, 3.0F, 11.0F, new CubeDeformation(0.0F))
            .texOffs(20, 49)
            .addBox(0.0F, 1.0F, -2.0F, 0.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(23, 54)
            .addBox(0.0F, 1.0F, -2.99F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 6.0F, -12.0F, 0.2706F, -0.2527F, -0.0695F)
      );
      PartDefinition cube_r57 = head.addOrReplaceChild(
         "cube_r57",
         CubeListBuilder.create()
            .texOffs(29, 20)
            .addBox(-1.7F, -5.0F, -5.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(161, 123)
            .addBox(-2.0F, -5.0F, 6.0F, 5.0F, 9.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(7, 1)
            .addBox(-2.0F, -5.0F, -2.0F, 5.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 3.0F, -4.0F, 0.2706F, -0.2527F, -0.0692F)
      );
      PartDefinition cube_r58 = head.addOrReplaceChild(
         "cube_r58",
         CubeListBuilder.create().texOffs(26, 0).addBox(-0.8105F, -2.0F, -2.9333F, 5.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.1895F, 1.8851F, -6.5667F, 0.3365F, -0.6699F, -0.2139F)
      );
      PartDefinition cube_r59 = head.addOrReplaceChild(
         "cube_r59",
         CubeListBuilder.create().texOffs(7, 15).addBox(-2.0F, -1.0F, -5.0F, 5.0F, 3.0F, 11.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 3.0F, -4.0F, 0.2706F, -0.2527F, -0.0695F)
      );
      PartDefinition cube_r60 = head.addOrReplaceChild(
         "cube_r60",
         CubeListBuilder.create().texOffs(29, 8).addBox(-1.5F, -2.0F, -4.0F, 3.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 5.0F, -12.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r61 = head.addOrReplaceChild(
         "cube_r61",
         CubeListBuilder.create()
            .texOffs(120, 130)
            .addBox(-2.0F, -6.0F, 7.0F, 4.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(51, 10)
            .addBox(-2.0F, -6.0F, -5.0F, 4.0F, 8.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, -4.0F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition antennas = head.addOrReplaceChild("antennas", CubeListBuilder.create(), PartPose.offset(0.0F, -2.0F, -1.0F));
      PartDefinition left_antenna = antennas.addOrReplaceChild(
         "left_antenna", CubeListBuilder.create(), PartPose.offsetAndRotation(7.0F, 0.0F, 0.0F, 0.1965F, -0.5721F, -0.2976F)
      );
      PartDefinition cube_r62 = left_antenna.addOrReplaceChild(
         "cube_r62",
         CubeListBuilder.create()
            .texOffs(46, 12)
            .addBox(-1.0F, -2.0F, 0.0F, 7.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 0)
            .addBox(-1.0F, -2.0F, 0.5F, 7.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.829F)
      );
      PartDefinition cube_r63 = left_antenna.addOrReplaceChild(
         "cube_r63",
         CubeListBuilder.create().texOffs(46, 10).addBox(0.0F, 0.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.579F, -5.7748F, 0.0F, 0.0F, 0.0F, -0.6109F)
      );
      PartDefinition la_1 = left_antenna.addOrReplaceChild("la_1", CubeListBuilder.create(), PartPose.offset(5.8556F, -8.0692F, 0.0F));
      PartDefinition la_2 = la_1.addOrReplaceChild("la_2", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition cube_r64 = la_2.addOrReplaceChild(
         "cube_r64",
         CubeListBuilder.create()
            .texOffs(46, 8)
            .addBox(0.0F, 0.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 32)
            .addBox(0.0F, 0.0F, 0.5F, 4.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.1309F)
      );
      PartDefinition cube_r65 = la_2.addOrReplaceChild(
         "cube_r65",
         CubeListBuilder.create().texOffs(0, 17).addBox(0.0F, 0.0F, 0.5F, 4.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.2766F, 2.2943F, 0.0F, 0.0F, 0.0F, -0.6109F)
      );
      PartDefinition la_3 = la_2.addOrReplaceChild("la_3", CubeListBuilder.create(), PartPose.offset(6.8636F, 0.2544F, 0.0F));
      PartDefinition cube_r66 = la_3.addOrReplaceChild(
         "cube_r66",
         CubeListBuilder.create()
            .texOffs(46, 6)
            .addBox(0.0F, 0.0F, 0.0F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(0, 44)
            .addBox(0.0F, 0.0F, 0.5F, 3.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.8978F, -0.7765F, 0.0F, 0.0F, 0.0F, 0.2618F)
      );
      PartDefinition la_4 = la_3.addOrReplaceChild("la_4", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition cube_r67 = la_4.addOrReplaceChild(
         "cube_r67",
         CubeListBuilder.create()
            .texOffs(46, 4)
            .addBox(0.0F, 0.0F, 0.0F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(9, 17)
            .addBox(0.0F, 0.0F, 0.5F, 3.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.7418F)
      );
      PartDefinition la_5 = la_4.addOrReplaceChild("la_5", CubeListBuilder.create(), PartPose.offset(1.5362F, 2.764F, 0.0F));
      PartDefinition cube_r68 = la_5.addOrReplaceChild(
         "cube_r68",
         CubeListBuilder.create()
            .texOffs(46, 2)
            .addBox(0.0F, -1.0F, 0.0F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(9, 32)
            .addBox(0.0F, -1.0F, 0.5F, 3.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.6109F)
      );
      PartDefinition cube_r69 = la_5.addOrReplaceChild(
         "cube_r69",
         CubeListBuilder.create()
            .texOffs(46, 0)
            .addBox(0.0F, -1.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(7, 44)
            .addBox(0.0F, -1.0F, 0.5F, 8.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.4575F, 1.7207F, 0.0F, 0.0F, 0.0F, 0.1745F)
      );
      PartDefinition ra_6 = la_2.addOrReplaceChild("ra_6", CubeListBuilder.create(), PartPose.offset(3.9658F, -0.5221F, 0.0F));
      PartDefinition ra_7 = ra_6.addOrReplaceChild("ra_7", CubeListBuilder.create(), PartPose.offset(2.8978F, 0.7765F, 0.0F));
      PartDefinition ra_8 = ra_7.addOrReplaceChild("ra_8", CubeListBuilder.create(), PartPose.offset(1.5362F, 2.764F, 0.0F));
      PartDefinition right_antenna = antennas.addOrReplaceChild(
         "right_antenna", CubeListBuilder.create(), PartPose.offsetAndRotation(-7.0F, 0.0F, 0.0F, 0.1965F, 0.5721F, 0.2976F)
      );
      PartDefinition cube_r70 = right_antenna.addOrReplaceChild(
         "cube_r70",
         CubeListBuilder.create()
            .texOffs(46, 12)
            .mirror()
            .addBox(-6.0F, -2.0F, 0.0F, 7.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 0)
            .mirror()
            .addBox(-6.0F, -2.0F, 0.5F, 7.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.829F)
      );
      PartDefinition cube_r71 = right_antenna.addOrReplaceChild(
         "cube_r71",
         CubeListBuilder.create().texOffs(46, 10).mirror().addBox(-4.0F, 0.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-2.579F, -5.7748F, 0.0F, 0.0F, 0.0F, 0.6109F)
      );
      PartDefinition ra_1 = right_antenna.addOrReplaceChild("ra_1", CubeListBuilder.create(), PartPose.offset(-5.8556F, -8.0692F, 0.0F));
      PartDefinition ra_2 = ra_1.addOrReplaceChild("ra_2", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition cube_r72 = ra_2.addOrReplaceChild(
         "cube_r72",
         CubeListBuilder.create()
            .texOffs(46, 8)
            .mirror()
            .addBox(-4.0F, 0.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 32)
            .mirror()
            .addBox(-4.0F, 0.0F, 0.5F, 4.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.1309F)
      );
      PartDefinition cube_r73 = ra_2.addOrReplaceChild(
         "cube_r73",
         CubeListBuilder.create().texOffs(0, 17).mirror().addBox(-4.0F, 0.0F, 0.5F, 4.0F, 8.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(3.2766F, 2.2943F, 0.0F, 0.0F, 0.0F, 0.6109F)
      );
      PartDefinition ra_3 = ra_2.addOrReplaceChild("ra_3", CubeListBuilder.create(), PartPose.offset(-3.9658F, -0.5221F, 0.0F));
      PartDefinition cube_r74 = ra_3.addOrReplaceChild(
         "cube_r74",
         CubeListBuilder.create()
            .texOffs(46, 6)
            .mirror()
            .addBox(-3.0F, 0.0F, 0.0F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 44)
            .mirror()
            .addBox(-3.0F, 0.0F, 0.5F, 3.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.2618F)
      );
      PartDefinition ra_4 = ra_3.addOrReplaceChild("ra_4", CubeListBuilder.create(), PartPose.offset(-2.8978F, 0.7765F, 0.0F));
      PartDefinition cube_r75 = ra_4.addOrReplaceChild(
         "cube_r75",
         CubeListBuilder.create()
            .texOffs(46, 4)
            .mirror()
            .addBox(-3.0F, 0.0F, 0.0F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(9, 17)
            .mirror()
            .addBox(-3.0F, 0.0F, 0.5F, 3.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.7418F)
      );
      PartDefinition ra_5 = ra_4.addOrReplaceChild("ra_5", CubeListBuilder.create(), PartPose.offset(-1.5362F, 2.764F, 0.0F));
      PartDefinition cube_r76 = ra_5.addOrReplaceChild(
         "cube_r76",
         CubeListBuilder.create()
            .texOffs(46, 2)
            .mirror()
            .addBox(-3.0F, -1.0F, 0.0F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(9, 32)
            .mirror()
            .addBox(-3.0F, -1.0F, 0.5F, 3.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6109F)
      );
      PartDefinition cube_r77 = ra_5.addOrReplaceChild(
         "cube_r77",
         CubeListBuilder.create()
            .texOffs(46, 0)
            .mirror()
            .addBox(-4.0F, -1.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(7, 44)
            .mirror()
            .addBox(-8.0F, -1.0F, 0.5F, 8.0F, 8.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.4575F, 1.7207F, 0.0F, 0.0F, 0.0F, -0.1745F)
      );
      PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, -5.0F));
      PartDefinition cube_r78 = jaw.addOrReplaceChild(
         "cube_r78",
         CubeListBuilder.create().texOffs(49, 35).addBox(-1.5F, 1.0F, 3.9F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -7.0F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition cube_r79 = jaw.addOrReplaceChild(
         "cube_r79",
         CubeListBuilder.create()
            .texOffs(20, 47)
            .mirror()
            .addBox(0.0F, -1.0F, -2.0F, 0.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(23, 54)
            .mirror()
            .addBox(-1.0F, 0.0F, -2.0F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.0F, 0.0F, -7.0F, 0.2706F, 0.2527F, 0.0691F)
      );
      PartDefinition cube_r80 = jaw.addOrReplaceChild(
         "cube_r80",
         CubeListBuilder.create().texOffs(30, 35).mirror().addBox(-3.0F, 1.0F, -3.0F, 4.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(2.0F, 0.0F, -7.0F, 0.2706F, 0.2527F, 0.0689F)
      );
      PartDefinition cube_r81 = jaw.addOrReplaceChild(
         "cube_r81",
         CubeListBuilder.create()
            .texOffs(20, 47)
            .addBox(0.0F, -1.0F, -2.0F, 0.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(23, 54)
            .addBox(0.0F, 0.0F, -2.0F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 0.0F, -7.0F, 0.2706F, -0.2527F, -0.0691F)
      );
      PartDefinition cube_r82 = jaw.addOrReplaceChild(
         "cube_r82",
         CubeListBuilder.create().texOffs(30, 35).addBox(-1.0F, 1.0F, -3.0F, 4.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 0.0F, -7.0F, 0.2706F, -0.2527F, -0.0689F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.Rhyza.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.Rhyza;
   }

   protected void animate(AnimationState pState, AnimationDefinition pDefinition, float pAgeInTicks, float pSpeed) {
      super.animate(pState, pDefinition, pAgeInTicks, pSpeed);
      if (pState.isStarted() && this.frameAnimBit < 64) {
         this.frameAnimHash = this.frameAnimHash | 1L << this.frameAnimBit;
      }

      this.frameAnimBit++;
   }

   public void setupAnim(RhyzaEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.frameAnimHash = 0L;
      this.frameAnimBit = 0;
      RhyzaAnimationState animState = entity.getAnimationState();
      this.root().getAllParts().forEach(ModelPart::resetPose);
      boolean rightTailCut = entity.isRightTailCut();
      this.right_tail_4.visible = !rightTailCut;
      this.right_tail_3.visible = !rightTailCut;
      boolean leftTailCut = entity.isLeftTailCut();
      this.left_tail_4.visible = !leftTailCut;
      this.left_tail_3.visible = !leftTailCut;
      this.animateWalk(RhyzaModelAnimations.walk, limbSwing, limbSwingAmount, 1.2F, 5.0F);
      if (entity.idleAnimation.isStarted()) {
         this.animate(entity.idleAnimation, RhyzaModelAnimations.idle, ageInTicks, 0.15F);
      }

      if (entity.runAnimation.isStarted()) {
         this.animate(entity.runAnimation, RhyzaModelAnimations.run, ageInTicks, 2.0F);
      }

      if (entity.runStartAnimation.isStarted()) {
         this.animate(entity.runStartAnimation, RhyzaModelAnimations.run_start, ageInTicks, 2.0F);
      }

      if (entity.runEndAnimation.isStarted()) {
         this.animate(entity.runEndAnimation, RhyzaModelAnimations.run_end, ageInTicks, 2.0F);
      }

      if (entity.slashAnimation.isStarted()) {
         this.animate(entity.slashAnimation, RhyzaModelAnimations.slash, ageInTicks, 1.0F);
      }

      if (entity.backslashAnimation.isStarted()) {
         this.animate(entity.backslashAnimation, RhyzaModelAnimations.backslash, ageInTicks, 1.0F);
      }

      if (entity.tailswipeAnimation.isStarted()) {
         this.animate(entity.tailswipeAnimation, RhyzaModelAnimations.tailswipe, ageInTicks, 1.0F);
      }

      if (entity.rushAnimation.isStarted()) {
         this.animate(entity.rushAnimation, RhyzaModelAnimations.rush, ageInTicks, 1.0F);
      }

      if (entity.slamAnimation.isStarted()) {
         this.animate(entity.slamAnimation, RhyzaModelAnimations.slam, ageInTicks, 1.0F);
      }

      if (entity.rightSlashAnimation.isStarted()) {
         this.animate(entity.rightSlashAnimation, RhyzaModelAnimations.right_slash, ageInTicks, 1.0F);
      }

      if (entity.dashAnimation.isStarted()) {
         this.animate(entity.dashAnimation, RhyzaModelAnimations.dash, ageInTicks, 0.8F);
      }

      if (entity.enrageAnimation.isStarted()) {
         this.animate(entity.enrageAnimation, RhyzaModelAnimations.enrage, ageInTicks, 1.0F);
      }

      if (entity.invisibility_start.isStarted()) {
         this.animate(entity.invisibility_start, RhyzaModelAnimations.invisibility_start, ageInTicks, 1.0F);
      }

      if (entity.invisibility_attack.isStarted()) {
         this.animate(entity.invisibility_attack, RhyzaModelAnimations.invisibility_attack, ageInTicks, 1.0F);
      }

      if (entity.staggerAnimation.isStarted()) {
         this.animate(entity.staggerAnimation, RhyzaModelAnimations.stagger, ageInTicks, 0.8F);
      }

      if (entity.toppleAnimation.isStarted()) {
         this.animate(entity.toppleAnimation, RhyzaModelAnimations.topple, ageInTicks, 0.8F);
      }

      if (entity.leapAnimation.isStarted()) {
         this.animate(entity.leapAnimation, RhyzaModelAnimations.leap, ageInTicks, 1.0F);
      }

      if (entity.flashRightAnimation.isStarted()) {
         this.animate(entity.flashRightAnimation, RhyzaModelAnimations.flash_right, ageInTicks, 1.0F);
      }

      if (entity.flashLeftAnimation.isStarted()) {
         this.animate(entity.flashLeftAnimation, RhyzaModelAnimations.flash_left, ageInTicks, 1.0F);
      }

      if (entity.frenzyStartAnimation.isStarted()) {
         this.animate(entity.frenzyStartAnimation, RhyzaModelAnimations.frenzy_start, ageInTicks, 1.0F);
      }

      if (entity.frenzyLeftAnimation.isStarted()) {
         this.animate(entity.frenzyLeftAnimation, RhyzaModelAnimations.frenzy_left, ageInTicks, 1.0F);
      }

      if (entity.frenzyLeftToRightAnimation.isStarted()) {
         this.animate(entity.frenzyLeftToRightAnimation, RhyzaModelAnimations.frenzy_left_to_right, ageInTicks, 1.0F);
      }

      if (entity.frenzyRightAnimation.isStarted()) {
         this.animate(entity.frenzyRightAnimation, RhyzaModelAnimations.frenzy_right, ageInTicks, 1.0F);
      }

      if (entity.frenzyRightToLeftAnimation.isStarted()) {
         this.animate(entity.frenzyRightToLeftAnimation, RhyzaModelAnimations.frenzy_right_to_left, ageInTicks, 1.0F);
      }

      if (entity.frenzyRightFinishAnimation.isStarted()) {
         this.animate(entity.frenzyRightFinishAnimation, RhyzaModelAnimations.frenzy_right_finish, ageInTicks, 1.0F);
      }

      if (entity.frenzyLeftFinishAnimation.isStarted()) {
         this.animate(entity.frenzyLeftFinishAnimation, RhyzaModelAnimations.frenzy_left_finish, ageInTicks, 1.0F);
      }

      if (entity.tailCutAnimation.isStarted()) {
         this.animate(entity.tailCutAnimation, RhyzaModelAnimations.tail_cut, ageInTicks, 0.8F);
      }

      if (entity.dashEndAnimation.isStarted()) {
         this.animate(entity.dashEndAnimation, RhyzaModelAnimations.dash_rework_end, ageInTicks, 1.0F);
      }

      if (entity.leftPunctureAnimation.isStarted()) {
         this.animate(entity.leftPunctureAnimation, RhyzaModelAnimations.left_puncture, ageInTicks, 1.0F);
      }

      if (entity.leftPunctureEndAnimation.isStarted()) {
         this.animate(entity.leftPunctureEndAnimation, RhyzaModelAnimations.left_puncture_end, ageInTicks, 1.0F);
      }

      if (entity.rightPunctureAnimation.isStarted()) {
         this.animate(entity.rightPunctureAnimation, RhyzaModelAnimations.right_puncture, ageInTicks, 1.0F);
      }

      if (entity.rightPunctureEndAnimation.isStarted()) {
         this.animate(entity.rightPunctureEndAnimation, RhyzaModelAnimations.right_puncture_end, ageInTicks, 1.0F);
      }

      if (entity.kickAnimation.isStarted()) {
         this.animate(entity.kickAnimation, RhyzaModelAnimations.kick, ageInTicks, 1.0F);
      }

      if (entity.kickEndAnimation.isStarted()) {
         this.animate(entity.kickEndAnimation, RhyzaModelAnimations.kick_end, ageInTicks, 1.0F);
      }

      if (entity.hugAnimation.isStarted()) {
         this.animate(entity.hugAnimation, RhyzaModelAnimations.hug, ageInTicks, 1.0F);
      }

      if (entity.rightUppercutAnimation.isStarted()) {
         this.animate(entity.rightUppercutAnimation, RhyzaModelAnimations.right_uppercut, ageInTicks, 1.0F);
      }

      if (entity.rightUppercutEndAnimation.isStarted()) {
         this.animate(entity.rightUppercutEndAnimation, RhyzaModelAnimations.right_uppercut_end, ageInTicks, 1.0F);
      }

      if (entity.leftUppercutAnimation.isStarted()) {
         this.animate(entity.leftUppercutAnimation, RhyzaModelAnimations.left_uppercut, ageInTicks, 1.0F);
      }

      if (entity.leftUppercutEndAnimation.isStarted()) {
         this.animate(entity.leftUppercutEndAnimation, RhyzaModelAnimations.left_uppercut_end, ageInTicks, 1.0F);
      }

      if (entity.leftClawBreakAnimation.isStarted()) {
         this.animate(entity.leftClawBreakAnimation, RhyzaModelAnimations.left_claw_break, ageInTicks, 1.0F);
      }

      if (entity.rightClawBreakAnimation.isStarted()) {
         this.animate(entity.rightClawBreakAnimation, RhyzaModelAnimations.right_claw_break, ageInTicks, 1.0F);
      }

      this.animate(entity.rightFlinchAnimation, RhyzaModelAnimations.left_flinch, ageInTicks, 1.0F);
      this.animate(entity.leftFlinchAnimation, RhyzaModelAnimations.right_flinch, ageInTicks, 1.0F);
      this.animate(entity.frontFlinchAnimation, RhyzaModelAnimations.front_flinch, ageInTicks, 1.0F);
      this.animate(entity.bodyFlinchAnimation, RhyzaModelAnimations.body_flinch, ageInTicks, 1.0F);
      Map<ModelPart, BoneTransform> currentState = new HashMap<>();
      this.root().getAllParts().forEach(part -> currentState.put(part, BoneTransform.from(part)));
      AnimationBlender blender = animState.getGlobalBlender();
      blender.detectTransition(currentState, 5.0F, ageInTicks, this.frameAnimHash);
      blender.applyBlending(currentState, ageInTicks);
      this.applyHeadRotation(entity, netHeadYaw, headPitch, ageInTicks);
      this.applyProceduralTurning(entity, ageInTicks, animState.getYawRotators());
   }

   private void applyHeadRotation(RhyzaEntity entity, float pNetHeadYaw, float pHeadPitch, float pAgeInTicks) {
      pNetHeadYaw = Mth.clamp(pNetHeadYaw, -30.0F, 30.0F);
      this.upper_neck.yRot = pNetHeadYaw * (float) (Math.PI / 180.0);
   }

   private void applyProceduralTurning(RhyzaEntity entity, float ageInTicks, SmoothRotator[] yawRotators) {
      float stiffness = 0.05F;
      float damping = 0.65F;
      float bendFactor = 2.0F;
      float MAX_TURN_VELOCITY = 15.0F;
      float[] bendDistribution = new float[]{1.0F, 1.0F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F};
      float partialTicks = ageInTicks - (float)entity.tickCount;
      float interpolatedBodyYaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
      float turnVelocity = Mth.wrapDegrees(interpolatedBodyYaw - entity.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -15.0F, 15.0F);
      float targetBendAngle = clampedTurnVelocity * 2.0F;

      for (int i = 0; i < this.spineBones.length; i++) {
         float boneTargetBend = targetBendAngle * bendDistribution[i];
         if (entity.isAttacking()) {
            boneTargetBend = 0.0F;
         }

         yawRotators[i].update(boneTargetBend, 0.05F, 0.65F);
      }

      for (int i = 0; i < this.spineBones.length; i++) {
         ModelPart bone = this.spineBones[i];
         bone.yRot = bone.yRot + yawRotators[i].getValue() * (float) (Math.PI / 180.0);
      }
   }

   public Optional<ModelPart> getAnyDescendantWithName(String name) {
      return this.partCache.computeIfAbsent(name, x$0 -> super.getAnyDescendantWithName(x$0));
   }
}
