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
import net.saksolm.monsterexpansion.entity.animations.RakothAnimationState;
import net.saksolm.monsterexpansion.entity.animations.RakothModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.BoneTransform;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class RakothModel<T extends RakothEntity> extends HierarchicalModel<T> {
   private long frameAnimHash = 0L;
   private int frameAnimBit = 0;
   private final ModelPart[] spineBones;
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "rakothmodel"), "main");
   private final ModelPart Rakoth;
   private final ModelPart torso;
   private final ModelPart upper;
   private final ModelPart left_arm;
   private final ModelPart left_forearm;
   private final ModelPart left_hand;
   private final ModelPart left_finger1;
   private final ModelPart left_finger2;
   private final ModelPart left_finger3;
   private final ModelPart neck1;
   private final ModelPart neck2;
   private final ModelPart neck3;
   private final ModelPart head;
   private final ModelPart jaw;
   private final ModelPart right_arm;
   private final ModelPart right_forearm;
   private final ModelPart right_hand;
   private final ModelPart right_finger1;
   private final ModelPart right_finger2;
   private final ModelPart right_finger3;
   private final ModelPart lower;
   private final ModelPart hip;
   private final ModelPart tail1;
   private final ModelPart tail2;
   private final ModelPart tail3;
   private final ModelPart tail4;
   private final ModelPart tail5;
   private final ModelPart tail6;
   private final ModelPart tail7;
   private final ModelPart tail8;
   private final ModelPart left_leg;
   private final ModelPart left_knee;
   private final ModelPart left_foot;
   private final ModelPart left_toe1;
   private final ModelPart left_toe2;
   private final ModelPart left_toe3;
   private final ModelPart right_leg;
   private final ModelPart right_knee;
   private final ModelPart right_foot;
   private final ModelPart right_toe1;
   private final ModelPart right_toe2;
   private final ModelPart right_toe3;
   private final Map<String, Optional<ModelPart>> partCache = new HashMap<>();

   public RakothModel(ModelPart root) {
      this.Rakoth = root.getChild("Rakoth");
      this.torso = this.Rakoth.getChild("torso");
      this.upper = this.torso.getChild("upper");
      this.left_arm = this.upper.getChild("left_arm");
      this.left_forearm = this.left_arm.getChild("left_forearm");
      this.left_hand = this.left_forearm.getChild("left_hand");
      this.left_finger1 = this.left_hand.getChild("left_finger1");
      this.left_finger2 = this.left_hand.getChild("left_finger2");
      this.left_finger3 = this.left_hand.getChild("left_finger3");
      this.neck1 = this.upper.getChild("neck1");
      this.neck2 = this.neck1.getChild("neck2");
      this.neck3 = this.neck2.getChild("neck3");
      this.head = this.neck3.getChild("head");
      this.jaw = this.head.getChild("jaw");
      this.right_arm = this.upper.getChild("right_arm");
      this.right_forearm = this.right_arm.getChild("right_forearm");
      this.right_hand = this.right_forearm.getChild("right_hand");
      this.right_finger1 = this.right_hand.getChild("right_finger1");
      this.right_finger2 = this.right_hand.getChild("right_finger2");
      this.right_finger3 = this.right_hand.getChild("right_finger3");
      this.lower = this.torso.getChild("lower");
      this.hip = this.lower.getChild("hip");
      this.tail1 = this.hip.getChild("tail1");
      this.tail2 = this.tail1.getChild("tail2");
      this.tail3 = this.tail2.getChild("tail3");
      this.tail4 = this.tail3.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
      this.tail7 = this.tail6.getChild("tail7");
      this.tail8 = this.tail7.getChild("tail8");
      this.left_leg = this.hip.getChild("left_leg");
      this.left_knee = this.left_leg.getChild("left_knee");
      this.left_foot = this.left_knee.getChild("left_foot");
      this.left_toe1 = this.left_foot.getChild("left_toe1");
      this.left_toe2 = this.left_foot.getChild("left_toe2");
      this.left_toe3 = this.left_foot.getChild("left_toe3");
      this.right_leg = this.hip.getChild("right_leg");
      this.right_knee = this.right_leg.getChild("right_knee");
      this.right_foot = this.right_knee.getChild("right_foot");
      this.right_toe1 = this.right_foot.getChild("right_toe1");
      this.right_toe2 = this.right_foot.getChild("right_toe2");
      this.right_toe3 = this.right_foot.getChild("right_toe3");
      this.spineBones = new ModelPart[]{
         this.neck1, this.neck2, this.neck3, this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6, this.tail7, this.tail8
      };
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition Rakoth = partdefinition.addOrReplaceChild("Rakoth", CubeListBuilder.create(), PartPose.offset(0.0F, -29.0F, -23.0F));
      PartDefinition torso = Rakoth.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition upper = torso.addOrReplaceChild(
         "upper",
         CubeListBuilder.create().texOffs(0, 58).addBox(-13.0F, -1.0F, -22.0F, 26.0F, 40.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -6.0F, 13.0F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition cube_r1 = upper.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(303, 319)
            .mirror()
            .addBox(-7.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 17.5F, -21.0F, 0.0F, 0.3491F, 0.5672F)
      );
      PartDefinition cube_r2 = upper.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(164, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 1.683F, -11.5298F, 0.5354F, -0.0309F, 1.0297F)
      );
      PartDefinition cube_r3 = upper.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(280, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -4.317F, -7.5298F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r4 = upper.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create()
            .texOffs(395, 316)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.0F, -4.317F, -7.5298F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r5 = upper.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(303, 319).addBox(0.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 17.5F, -21.0F, 0.0F, -0.3491F, -0.5672F)
      );
      PartDefinition cube_r6 = upper.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(164, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 1.683F, -11.5298F, 0.5354F, 0.0309F, -1.0297F)
      );
      PartDefinition cube_r7 = upper.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(280, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -4.317F, -7.5298F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r8 = upper.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(395, 316).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -4.317F, -7.5298F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r9 = upper.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(255, 92)
            .addBox(-3.0F, -4.9147F, 1.8785F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .texOffs(174, 246)
            .addBox(-5.0F, -4.9147F, -27.1215F, 10.0F, 10.0F, 29.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -13.9036F, -9.1536F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r10 = upper.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(244, 371)
            .addBox(-3.0F, -7.9147F, 3.0785F, 6.0F, 10.0F, 11.0F, new CubeDeformation(0.05F))
            .texOffs(0, 226)
            .addBox(-5.0F, -7.9147F, -25.9216F, 10.0F, 10.0F, 29.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -13.9036F, -9.1536F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition neck1 = upper.addOrReplaceChild(
         "neck1",
         CubeListBuilder.create().texOffs(0, 0).addBox(-16.0F, -2.0F, -22.0F, 32.0F, 35.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, -22.0F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r11 = neck1.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create()
            .texOffs(303, 319)
            .mirror()
            .addBox(-7.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, 30.5F, -22.0F, 0.0F, 0.3491F, 0.5672F)
      );
      PartDefinition cube_r12 = neck1.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create()
            .texOffs(303, 319)
            .mirror()
            .addBox(-7.0F, -11.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, 11.5F, -22.0F, 0.0F, 0.3491F, -0.48F)
      );
      PartDefinition cube_r13 = neck1.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create()
            .texOffs(57, 330)
            .mirror()
            .addBox(-7.0F, -8.5F, 0.0F, 7.0F, 6.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, 20.5F, -22.0F, 0.0F, 0.3491F, 0.0F)
      );
      PartDefinition cube_r14 = neck1.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(303, 319).addBox(0.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, 30.5F, -22.0F, 0.0F, -0.3491F, -0.5672F)
      );
      PartDefinition cube_r15 = neck1.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(303, 319).addBox(0.0F, -11.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-16.0F, 11.5F, -22.0F, 0.0F, -0.3491F, 0.48F)
      );
      PartDefinition cube_r16 = neck1.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(57, 330).addBox(0.0F, -8.5F, 0.0F, 7.0F, 6.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-16.0F, 20.5F, -22.0F, 0.0F, -0.3491F, 0.0F)
      );
      PartDefinition cube_r17 = neck1.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create().texOffs(393, 49).addBox(-3.0F, -7.6686F, 5.7817F, 6.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -13.9036F, -9.1536F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r18 = neck1.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(158, 286).addBox(-5.0F, -5.9147F, -22.9216F, 10.0F, 10.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -13.9036F, -9.1536F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition cube_r19 = neck1.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create().texOffs(371, 337).addBox(-4.0F, -5.5751F, -2.1799F, 8.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -13.9036F, -9.1536F, 0.48F, 0.0F, 0.0F)
      );
      PartDefinition neck2 = neck1.addOrReplaceChild(
         "neck2",
         CubeListBuilder.create().texOffs(97, 121).addBox(-14.0F, -2.0F, -19.0F, 28.0F, 30.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, -22.0F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r20 = neck2.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(371, 356)
            .mirror()
            .addBox(-5.25F, -3.25F, -11.0F, 7.0F, 6.0F, 11.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(16.1178F, 2.25F, -8.0648F, 0.1309F, 0.3491F, 0.0F)
      );
      PartDefinition cube_r21 = neck2.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(92, 374)
            .mirror()
            .addBox(-7.0F, -1.5F, 0.0F, 7.0F, 6.0F, 11.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 9.1F, -19.0F, 0.0F, 0.3491F, 0.0F)
      );
      PartDefinition cube_r22 = neck2.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create()
            .texOffs(378, 299)
            .mirror()
            .addBox(-4.25F, -4.0F, -11.25F, 7.0F, 6.0F, 10.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(16.2621F, 20.0F, -7.6418F, -0.1309F, 0.4363F, 0.0F)
      );
      PartDefinition cube_r23 = neck2.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create()
            .texOffs(393, 65)
            .mirror()
            .addBox(-3.0F, -7.6686F, 5.7817F, 6.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0F, -8.9036F, 14.8464F, 0.0535F, -0.2443F, 0.8165F)
      );
      PartDefinition cube_r24 = neck2.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(371, 337)
            .mirror()
            .addBox(-4.0F, -5.5751F, -2.1799F, 8.0F, 8.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0F, -8.9036F, 14.8464F, 0.359F, -0.2443F, 0.8165F)
      );
      PartDefinition cube_r25 = neck2.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(231, 41).mirror().addBox(-7.0F, -1.5F, 0.0F, 7.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(17.7622F, 9.1F, -8.6634F, 0.0F, -0.4363F, 0.0F)
      );
      PartDefinition cube_r26 = neck2.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create()
            .texOffs(255, 110)
            .mirror()
            .addBox(-7.0F, -3.0F, 0.0F, 7.0F, 6.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(18.2859F, 18.8454F, -9.8089F, -0.1203F, -0.17F, 0.076F)
      );
      PartDefinition cube_r27 = neck2.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create()
            .texOffs(221, 157)
            .mirror()
            .addBox(-7.05F, -3.25F, 0.0F, 7.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(17.8092F, 2.25F, -8.6805F, 0.1306F, -0.3436F, -0.0892F)
      );
      PartDefinition cube_r28 = neck2.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create()
            .texOffs(158, 286)
            .mirror()
            .addBox(-5.0F, -5.9147F, -22.9216F, 10.0F, 10.0F, 22.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0F, -8.9036F, 14.8464F, 0.5771F, -0.2443F, 0.8165F)
      );
      PartDefinition cube_r29 = neck2.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create()
            .texOffs(346, 130)
            .mirror()
            .addBox(2.5F, -6.5F, -6.5F, 10.0F, 7.0F, 15.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0293F, -6.5F, -14.5815F, 0.5507F, -0.4369F, 1.3847F)
      );
      PartDefinition cube_r30 = neck2.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create().texOffs(371, 356).addBox(-1.75F, -3.25F, -11.0F, 7.0F, 6.0F, 11.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-16.1178F, 2.25F, -8.0648F, 0.1309F, -0.3491F, 0.0F)
      );
      PartDefinition cube_r31 = neck2.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create().texOffs(92, 374).addBox(0.0F, -1.5F, 0.0F, 7.0F, 6.0F, 11.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-14.0F, 9.1F, -19.0F, 0.0F, -0.3491F, 0.0F)
      );
      PartDefinition cube_r32 = neck2.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create().texOffs(378, 299).addBox(-2.75F, -4.0F, -11.25F, 7.0F, 6.0F, 10.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-16.2621F, 20.0F, -7.6418F, -0.1309F, -0.4363F, 0.0F)
      );
      PartDefinition cube_r33 = neck2.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create().texOffs(393, 65).addBox(-3.0F, -7.6686F, 5.7817F, 6.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0F, -8.9036F, 14.8464F, 0.0535F, 0.2443F, -0.8165F)
      );
      PartDefinition cube_r34 = neck2.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create().texOffs(371, 337).addBox(-4.0F, -5.5751F, -2.1799F, 8.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0F, -8.9036F, 14.8464F, 0.359F, 0.2443F, -0.8165F)
      );
      PartDefinition cube_r35 = neck2.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create().texOffs(231, 41).addBox(0.0F, -1.5F, 0.0F, 7.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-17.7622F, 9.1F, -8.6634F, 0.0F, 0.4363F, 0.0F)
      );
      PartDefinition cube_r36 = neck2.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create().texOffs(255, 110).addBox(0.0F, -3.0F, 0.0F, 7.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-18.2859F, 18.8454F, -9.8089F, -0.1203F, 0.17F, -0.076F)
      );
      PartDefinition cube_r37 = neck2.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create().texOffs(221, 157).addBox(0.05F, -3.25F, 0.0F, 7.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-17.8092F, 2.25F, -8.6805F, 0.1306F, 0.3436F, 0.0892F)
      );
      PartDefinition cube_r38 = neck2.addOrReplaceChild(
         "cube_r38",
         CubeListBuilder.create().texOffs(158, 286).addBox(-5.0F, -5.9147F, -22.9216F, 10.0F, 10.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0F, -8.9036F, 14.8464F, 0.5771F, 0.2443F, -0.8165F)
      );
      PartDefinition cube_r39 = neck2.addOrReplaceChild(
         "cube_r39",
         CubeListBuilder.create().texOffs(346, 130).addBox(-12.5F, -6.5F, -6.5F, 10.0F, 7.0F, 15.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0293F, -6.5F, -14.5815F, 0.5507F, 0.4369F, -1.3847F)
      );
      PartDefinition neck3 = neck2.addOrReplaceChild(
         "neck3",
         CubeListBuilder.create().texOffs(283, 41).addBox(-10.0F, -3.0F, -14.0F, 20.0F, 25.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.0F, -19.0F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r40 = neck3.addOrReplaceChild(
         "cube_r40",
         CubeListBuilder.create()
            .texOffs(261, 393)
            .mirror()
            .addBox(-3.0F, -5.491F, 7.1228F, 6.0F, 4.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, -13.1899F, 20.4664F, 0.2527F, -0.1571F, 0.6191F)
      );
      PartDefinition cube_r41 = neck3.addOrReplaceChild(
         "cube_r41",
         CubeListBuilder.create()
            .texOffs(287, 190)
            .mirror()
            .addBox(-4.0F, -4.5143F, -2.2215F, 8.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, -13.1899F, 20.4664F, 0.3836F, -0.1571F, 0.6191F)
      );
      PartDefinition cube_r42 = neck3.addOrReplaceChild(
         "cube_r42",
         CubeListBuilder.create()
            .texOffs(158, 286)
            .mirror()
            .addBox(-5.0F, -4.7656F, -23.6132F, 10.0F, 10.0F, 22.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, -13.1899F, 20.4664F, 0.5145F, -0.1571F, 0.6191F)
      );
      PartDefinition cube_r43 = neck3.addOrReplaceChild(
         "cube_r43",
         CubeListBuilder.create()
            .texOffs(158, 267)
            .mirror()
            .addBox(-1.0F, -0.5F, -5.0F, 1.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.0032F, 17.355F, -23.8109F, 0.0959F, 0.4349F, 0.0329F)
      );
      PartDefinition cube_r44 = neck3.addOrReplaceChild(
         "cube_r44",
         CubeListBuilder.create()
            .texOffs(174, 220)
            .mirror()
            .addBox(-2.0F, -1.5F, -5.0F, 2.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.8698F, 16.9209F, -18.9057F, 0.0883F, 0.1742F, 0.0077F)
      );
      PartDefinition cube_r45 = neck3.addOrReplaceChild(
         "cube_r45",
         CubeListBuilder.create()
            .texOffs(57, 306)
            .mirror()
            .addBox(-3.0F, -2.5F, -5.0F, 3.0F, 4.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.0F, 16.5F, -14.0F, 0.0883F, -0.1735F, -0.0229F)
      );
      PartDefinition cube_r46 = neck3.addOrReplaceChild(
         "cube_r46",
         CubeListBuilder.create().texOffs(261, 393).addBox(-3.0F, -5.491F, 7.1228F, 6.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, -13.1899F, 20.4664F, 0.2527F, 0.1571F, -0.6191F)
      );
      PartDefinition cube_r47 = neck3.addOrReplaceChild(
         "cube_r47",
         CubeListBuilder.create().texOffs(287, 190).addBox(-4.0F, -4.5143F, -2.2215F, 8.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, -13.1899F, 20.4664F, 0.3836F, 0.1571F, -0.6191F)
      );
      PartDefinition cube_r48 = neck3.addOrReplaceChild(
         "cube_r48",
         CubeListBuilder.create().texOffs(158, 286).addBox(-5.0F, -4.7656F, -23.6132F, 10.0F, 10.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, -13.1899F, 20.4664F, 0.5145F, 0.1571F, -0.6191F)
      );
      PartDefinition cube_r49 = neck3.addOrReplaceChild(
         "cube_r49",
         CubeListBuilder.create().texOffs(158, 267).addBox(0.0F, -0.5F, -5.0F, 1.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.0032F, 17.355F, -23.8109F, 0.0959F, -0.4349F, -0.0329F)
      );
      PartDefinition cube_r50 = neck3.addOrReplaceChild(
         "cube_r50",
         CubeListBuilder.create().texOffs(174, 220).addBox(0.0F, -1.5F, -5.0F, 2.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.8698F, 16.9209F, -18.9057F, 0.0883F, -0.1742F, -0.0077F)
      );
      PartDefinition cube_r51 = neck3.addOrReplaceChild(
         "cube_r51",
         CubeListBuilder.create().texOffs(57, 306).addBox(0.0F, -2.5F, -5.0F, 3.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.0F, 16.5F, -14.0F, 0.0883F, 0.1735F, 0.0229F)
      );
      PartDefinition head = neck3.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(337, 276)
            .addBox(-5.0F, -5.0F, -18.0F, 10.0F, 5.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(344, 176)
            .addBox(-5.0F, 4.0F, -18.0F, 10.0F, 4.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(344, 222)
            .addBox(-4.0F, 0.0F, -18.0F, 8.0F, 4.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(291, 33)
            .addBox(-5.0F, 8.0F, -18.0F, 10.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 2.0F, -13.0F, 0.0436F, 0.0F, 0.0F)
      );
      PartDefinition cube_r52 = head.addOrReplaceChild(
         "cube_r52",
         CubeListBuilder.create()
            .texOffs(136, 297)
            .mirror()
            .addBox(17.4594F, -7.1597F, 2.6731F, 1.0F, 5.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.473F, 3.5501F, 6.4081F, 0.711F, 0.7414F, -0.9718F)
      );
      PartDefinition cube_r53 = head.addOrReplaceChild(
         "cube_r53",
         CubeListBuilder.create()
            .texOffs(399, 148)
            .mirror()
            .addBox(14.2221F, -11.3545F, -1.5707F, 5.0F, 6.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.473F, 3.5501F, 6.4081F, 0.5336F, 0.9478F, -0.6288F)
      );
      PartDefinition cube_r54 = head.addOrReplaceChild(
         "cube_r54",
         CubeListBuilder.create()
            .texOffs(230, 393)
            .mirror()
            .addBox(13.0623F, -12.2364F, -13.0856F, 6.0F, 7.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.8559F, 3.7558F, 6.9968F, 0.0F, 1.0908F, -0.4363F)
      );
      PartDefinition cube_r55 = head.addOrReplaceChild(
         "cube_r55",
         CubeListBuilder.create()
            .texOffs(344, 81)
            .mirror()
            .addBox(-7.0F, 0.0F, 0.0F, 7.0F, 5.0F, 19.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, -5.0F, -18.0F, 0.1309F, 0.3054F, 0.0F)
      );
      PartDefinition cube_r56 = head.addOrReplaceChild(
         "cube_r56",
         CubeListBuilder.create()
            .texOffs(0, 339)
            .mirror()
            .addBox(-7.0F, -9.0F, 0.0F, 7.0F, 5.0F, 19.0F, new CubeDeformation(0.001F))
            .mirror(false)
            .texOffs(192, 157)
            .mirror()
            .addBox(-7.0F, -4.0F, 12.0F, 7.0F, 4.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, 4.0F, -18.0F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition cube_r57 = head.addOrReplaceChild(
         "cube_r57",
         CubeListBuilder.create()
            .texOffs(53, 357)
            .mirror()
            .addBox(0.0F, 0.005F, 1.0F, 0.0F, 3.0F, 19.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(346, 106)
            .mirror()
            .addBox(-7.0F, -3.995F, 1.0F, 7.0F, 4.0F, 19.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.6993F, 8.0F, -18.9537F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition cube_r58 = head.addOrReplaceChild(
         "cube_r58",
         CubeListBuilder.create()
            .texOffs(337, 299)
            .mirror()
            .addBox(-7.0F, -4.0F, 0.0F, 7.0F, 4.0F, 13.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.0038F, 4.0F, -17.9128F, 0.0F, 0.2618F, 0.0F)
      );
      PartDefinition cube_r59 = head.addOrReplaceChild(
         "cube_r59",
         CubeListBuilder.create()
            .texOffs(246, 157)
            .mirror()
            .addBox(-6.5F, -6.5F, 8.5F, 10.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(193, 349)
            .mirror()
            .addBox(-6.5F, -6.5F, -6.5F, 10.0F, 7.0F, 15.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0293F, -3.5F, 6.4185F, 0.5728F, -0.517F, 0.998F)
      );
      PartDefinition cube_r60 = head.addOrReplaceChild(
         "cube_r60",
         CubeListBuilder.create()
            .texOffs(192, 372)
            .mirror()
            .addBox(-1.3141F, -2.25F, -12.061F, 3.0F, 5.0F, 14.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0502F, 0.25F, 5.7564F, 0.2009F, 0.5148F, 0.0999F)
      );
      PartDefinition cube_r61 = head.addOrReplaceChild(
         "cube_r61",
         CubeListBuilder.create()
            .texOffs(164, 375)
            .mirror()
            .addBox(-1.12F, -2.75F, -12.7854F, 3.0F, 5.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.2444F, 7.75F, 8.4808F, -0.0302F, 0.5214F, 0.0503F)
      );
      PartDefinition cube_r62 = head.addOrReplaceChild(
         "cube_r62",
         CubeListBuilder.create()
            .texOffs(312, 33)
            .mirror()
            .addBox(-3.5F, -2.0F, -2.5F, 7.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.5187F, 2.0F, -7.8872F, 0.0F, -1.0472F, 0.0F)
      );
      PartDefinition cube_r63 = head.addOrReplaceChild(
         "cube_r63",
         CubeListBuilder.create().texOffs(136, 297).addBox(-18.4594F, -7.1597F, 2.6731F, 1.0F, 5.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.473F, 3.5501F, 6.4081F, 0.711F, -0.7414F, 0.9718F)
      );
      PartDefinition cube_r64 = head.addOrReplaceChild(
         "cube_r64",
         CubeListBuilder.create().texOffs(399, 148).addBox(-19.2221F, -11.3545F, -1.5707F, 5.0F, 6.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.473F, 3.5501F, 6.4081F, 0.5336F, -0.9478F, 0.6288F)
      );
      PartDefinition cube_r65 = head.addOrReplaceChild(
         "cube_r65",
         CubeListBuilder.create().texOffs(230, 393).addBox(-19.0623F, -12.2364F, -13.0856F, 6.0F, 7.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.8559F, 3.7558F, 6.9968F, 0.0F, -1.0908F, 0.4363F)
      );
      PartDefinition cube_r66 = head.addOrReplaceChild(
         "cube_r66",
         CubeListBuilder.create().texOffs(344, 81).addBox(0.0F, 0.0F, 0.0F, 7.0F, 5.0F, 19.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-5.0F, -5.0F, -18.0F, 0.1309F, -0.3054F, 0.0F)
      );
      PartDefinition cube_r67 = head.addOrReplaceChild(
         "cube_r67",
         CubeListBuilder.create()
            .texOffs(0, 339)
            .addBox(0.0F, -9.0F, 0.0F, 7.0F, 5.0F, 19.0F, new CubeDeformation(0.001F))
            .texOffs(192, 157)
            .addBox(0.0F, -4.0F, 12.0F, 7.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, 4.0F, -18.0F, 0.0F, -0.3054F, 0.0F)
      );
      PartDefinition cube_r68 = head.addOrReplaceChild(
         "cube_r68",
         CubeListBuilder.create()
            .texOffs(53, 357)
            .addBox(0.0F, 0.005F, 1.0F, 0.0F, 3.0F, 19.0F, new CubeDeformation(0.0F))
            .texOffs(346, 106)
            .addBox(0.0F, -3.995F, 1.0F, 7.0F, 4.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.6993F, 8.0F, -18.9537F, 0.0F, -0.3054F, 0.0F)
      );
      PartDefinition cube_r69 = head.addOrReplaceChild(
         "cube_r69",
         CubeListBuilder.create().texOffs(337, 299).addBox(0.0F, -4.0F, 0.0F, 7.0F, 4.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0038F, 4.0F, -17.9128F, 0.0F, -0.2618F, 0.0F)
      );
      PartDefinition cube_r70 = head.addOrReplaceChild(
         "cube_r70",
         CubeListBuilder.create()
            .texOffs(246, 157)
            .addBox(-3.5F, -6.5F, 8.5F, 10.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(193, 349)
            .addBox(-3.5F, -6.5F, -6.5F, 10.0F, 7.0F, 15.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0293F, -3.5F, 6.4185F, 0.5728F, 0.517F, -0.998F)
      );
      PartDefinition cube_r71 = head.addOrReplaceChild(
         "cube_r71",
         CubeListBuilder.create().texOffs(192, 372).addBox(-1.6859F, -2.25F, -12.061F, 3.0F, 5.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0502F, 0.25F, 5.7564F, 0.2009F, -0.5148F, -0.0999F)
      );
      PartDefinition cube_r72 = head.addOrReplaceChild(
         "cube_r72",
         CubeListBuilder.create().texOffs(164, 375).addBox(-1.88F, -2.75F, -12.7854F, 3.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.2444F, 7.75F, 8.4808F, -0.0302F, -0.5214F, -0.0503F)
      );
      PartDefinition cube_r73 = head.addOrReplaceChild(
         "cube_r73",
         CubeListBuilder.create().texOffs(312, 33).addBox(-3.5F, -2.0F, -2.5F, 7.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.5187F, 2.0F, -7.8872F, 0.0F, 1.0472F, 0.0F)
      );
      PartDefinition cube_r74 = head.addOrReplaceChild(
         "cube_r74",
         CubeListBuilder.create().texOffs(261, 393).addBox(-3.0F, -11.1871F, 4.9888F, 6.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -11.1899F, 25.4664F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r75 = head.addOrReplaceChild(
         "cube_r75",
         CubeListBuilder.create().texOffs(287, 190).addBox(-4.0F, -10.4402F, -3.5937F, 8.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -11.1899F, 25.4664F, 0.4363F, 0.0F, 0.0F)
      );
      PartDefinition cube_r76 = head.addOrReplaceChild(
         "cube_r76",
         CubeListBuilder.create().texOffs(158, 286).addBox(-5.0F, -10.82F, -24.2002F, 10.0F, 10.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -11.1899F, 25.4664F, 0.5672F, 0.0F, 0.0F)
      );
      PartDefinition cube_r77 = head.addOrReplaceChild(
         "cube_r77",
         CubeListBuilder.create()
            .texOffs(392, 263)
            .addBox(0.5F, 0.0F, 30.0F, 1.0F, 2.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(352, 55)
            .addBox(-0.5F, 0.0F, 13.0F, 3.0F, 4.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(358, 317)
            .addBox(-1.5F, 0.0F, 0.0F, 5.0F, 6.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -5.0F, -18.0F, 0.8727F, 0.0F, 0.0F)
      );
      PartDefinition cube_r78 = head.addOrReplaceChild(
         "cube_r78",
         CubeListBuilder.create()
            .texOffs(392, 281)
            .addBox(0.5F, 10.0F, 39.0F, 1.0F, 2.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(112, 352)
            .addBox(-0.5F, 10.0F, 22.0F, 3.0F, 4.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(0, 364)
            .addBox(-1.5F, 10.0F, 9.0F, 5.0F, 6.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -5.0F, -18.0F, 0.9163F, 0.0F, 0.0F)
      );
      PartDefinition cube_r79 = head.addOrReplaceChild(
         "cube_r79",
         CubeListBuilder.create().texOffs(89, 220).addBox(-5.0F, 0.0F, 0.0F, 10.0F, 4.0F, 32.0F, new CubeDeformation(-0.05F)),
         PartPose.offsetAndRotation(0.0F, -5.0F, -18.0F, 0.1309F, 0.0F, 0.0F)
      );
      PartDefinition jaw = head.addOrReplaceChild(
         "jaw",
         CubeListBuilder.create()
            .texOffs(344, 154)
            .addBox(-5.0F, -1.9967F, -17.5502F, 10.0F, 4.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(246, 166)
            .addBox(-5.0F, -4.9967F, -17.5502F, 10.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 9.9967F, -0.4248F)
      );
      PartDefinition cube_r80 = jaw.addOrReplaceChild(
         "cube_r80",
         CubeListBuilder.create()
            .texOffs(153, 352)
            .mirror()
            .addBox(-0.001F, 6.995F, 0.0F, 0.0F, 3.0F, 19.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(344, 198)
            .mirror()
            .addBox(-7.0F, 9.995F, 0.0F, 7.0F, 4.0F, 19.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, -11.9967F, -17.5502F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition cube_r81 = jaw.addOrReplaceChild(
         "cube_r81",
         CubeListBuilder.create()
            .texOffs(153, 352)
            .addBox(0.001F, 6.995F, 0.0F, 0.0F, 3.0F, 19.0F, new CubeDeformation(0.0F))
            .texOffs(344, 198)
            .addBox(0.0F, 9.995F, 0.0F, 7.0F, 4.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, -11.9967F, -17.5502F, 0.0F, -0.3054F, 0.0F)
      );
      PartDefinition left_arm = upper.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create()
            .texOffs(283, 81)
            .mirror()
            .addBox(-6.0F, -8.0F, -8.0F, 14.0F, 23.0F, 16.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0F, 25.384F, -24.3133F, 0.5236F, 0.0F, 0.0F)
      );
      PartDefinition cube_r82 = left_arm.addOrReplaceChild(
         "cube_r82",
         CubeListBuilder.create()
            .texOffs(206, 41)
            .mirror()
            .addBox(-4.0117F, -1.6942F, -0.3176F, 6.0F, 7.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 10.5F, 0.0F, -0.2051F, -0.3829F, -0.979F)
      );
      PartDefinition cube_r83 = left_arm.addOrReplaceChild(
         "cube_r83",
         CubeListBuilder.create()
            .texOffs(371, 374)
            .mirror()
            .addBox(1.7029F, -7.5915F, -6.5382F, 8.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 10.5F, 0.0F, 0.6707F, -0.6808F, -0.9001F)
      );
      PartDefinition left_forearm = left_arm.addOrReplaceChild(
         "left_forearm",
         CubeListBuilder.create()
            .texOffs(348, 0)
            .mirror()
            .addBox(-7.0F, -0.7081F, -6.3142F, 11.0F, 17.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 10.019F, -1.4358F, -1.4835F, 0.0F, 0.0F)
      );
      PartDefinition left_hand = left_forearm.addOrReplaceChild(
         "left_hand",
         CubeListBuilder.create()
            .texOffs(291, 349)
            .mirror()
            .addBox(-5.5F, -0.5F, -6.0F, 11.0F, 9.0F, 12.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(-1.5F, 16.3505F, -0.8388F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition left_finger1 = left_hand.addOrReplaceChild(
         "left_finger1",
         CubeListBuilder.create()
            .texOffs(112, 330)
            .mirror()
            .addBox(-2.5F, -0.75F, -4.95F, 5.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(273, 157)
            .mirror()
            .addBox(-1.5F, 0.25F, -6.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(0.0F, 3.25F, -6.05F)
      );
      PartDefinition left_finger2 = left_hand.addOrReplaceChild(
         "left_finger2",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .mirror()
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(273, 157)
            .mirror()
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.619F, 3.25F, 3.2005F, 0.0F, -0.3054F, 0.0F)
      );
      PartDefinition left_finger3 = left_hand.addOrReplaceChild(
         "left_finger3",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(273, 157)
            .mirror()
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.619F, 3.25F, 3.2005F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition right_arm = upper.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create().texOffs(283, 81).addBox(-8.0F, -8.0F, -8.0F, 14.0F, 23.0F, 16.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0F, 25.384F, -24.3133F, 0.5236F, 0.0F, 0.0F)
      );
      PartDefinition cube_r84 = right_arm.addOrReplaceChild(
         "cube_r84",
         CubeListBuilder.create().texOffs(206, 41).addBox(-1.9883F, -1.6942F, -0.3176F, 6.0F, 7.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 10.5F, 0.0F, -0.2051F, 0.3829F, 0.979F)
      );
      PartDefinition cube_r85 = right_arm.addOrReplaceChild(
         "cube_r85",
         CubeListBuilder.create().texOffs(371, 374).addBox(-9.7029F, -7.5915F, -6.5382F, 8.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 10.5F, 0.0F, 0.6707F, 0.6808F, 0.9001F)
      );
      PartDefinition right_forearm = right_arm.addOrReplaceChild(
         "right_forearm",
         CubeListBuilder.create().texOffs(348, 0).addBox(-4.0F, -0.7081F, -6.3142F, 11.0F, 17.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 10.019F, -1.4358F, -1.4835F, 0.0F, 0.0F)
      );
      PartDefinition right_hand = right_forearm.addOrReplaceChild(
         "right_hand",
         CubeListBuilder.create().texOffs(291, 349).addBox(-5.5F, -0.5F, -6.0F, 11.0F, 9.0F, 12.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(1.5F, 16.3505F, -0.8388F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition right_finger1 = right_hand.addOrReplaceChild(
         "right_finger1",
         CubeListBuilder.create()
            .texOffs(112, 330)
            .addBox(-2.5F, -0.75F, -4.95F, 5.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(273, 157)
            .addBox(-1.5F, 0.25F, -6.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 3.25F, -6.05F)
      );
      PartDefinition right_finger2 = right_hand.addOrReplaceChild(
         "right_finger2",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(273, 157)
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.619F, 3.25F, 3.2005F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition right_finger3 = right_hand.addOrReplaceChild(
         "right_finger3",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .mirror()
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(273, 157)
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.619F, 3.25F, 3.2005F, 0.0F, -0.3054F, 0.0F)
      );
      PartDefinition lower = torso.addOrReplaceChild(
         "lower",
         CubeListBuilder.create().texOffs(0, 121).addBox(-13.0F, -1.0F, 0.0F, 26.0F, 38.0F, 22.0F, new CubeDeformation(-0.01F)),
         PartPose.offset(0.0F, -6.0F, 13.0F)
      );
      PartDefinition cube_r86 = lower.addOrReplaceChild(
         "cube_r86",
         CubeListBuilder.create()
            .texOffs(303, 319)
            .mirror()
            .addBox(-7.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, 17.5F, 0.0F, 0.0F, 0.3491F, 0.5672F)
      );
      PartDefinition cube_r87 = lower.addOrReplaceChild(
         "cube_r87",
         CubeListBuilder.create()
            .texOffs(164, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 1.683F, 14.4702F, 0.5354F, -0.0309F, 1.0297F)
      );
      PartDefinition cube_r88 = lower.addOrReplaceChild(
         "cube_r88",
         CubeListBuilder.create()
            .texOffs(164, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.0F, -3.317F, 21.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r89 = lower.addOrReplaceChild(
         "cube_r89",
         CubeListBuilder.create().texOffs(303, 319).addBox(0.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, 17.5F, 0.0F, 0.0F, -0.3491F, -0.5672F)
      );
      PartDefinition cube_r90 = lower.addOrReplaceChild(
         "cube_r90",
         CubeListBuilder.create().texOffs(164, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 1.683F, 14.4702F, 0.5354F, 0.0309F, -1.0297F)
      );
      PartDefinition cube_r91 = lower.addOrReplaceChild(
         "cube_r91",
         CubeListBuilder.create().texOffs(164, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.0F, -3.317F, 21.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r92 = lower.addOrReplaceChild(
         "cube_r92",
         CubeListBuilder.create()
            .texOffs(79, 257)
            .addBox(-5.0F, -4.9147F, -27.1215F, 10.0F, 10.0F, 29.0F, new CubeDeformation(0.0F))
            .texOffs(105, 394)
            .addBox(-3.0F, -4.9147F, 1.8784F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -10.9036F, 23.8464F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r93 = lower.addOrReplaceChild(
         "cube_r93",
         CubeListBuilder.create()
            .texOffs(253, 246)
            .addBox(-5.0F, -7.9147F, -25.9215F, 10.0F, 10.0F, 29.0F, new CubeDeformation(0.05F))
            .texOffs(279, 371)
            .addBox(-3.0F, -7.9147F, 3.0785F, 6.0F, 10.0F, 11.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -10.9036F, 23.8464F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition hip = lower.addOrReplaceChild(
         "hip",
         CubeListBuilder.create().texOffs(97, 58).addBox(-13.0F, -2.0F, 0.0F, 26.0F, 40.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.0F, 22.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition cube_r94 = hip.addOrReplaceChild(
         "cube_r94",
         CubeListBuilder.create()
            .texOffs(303, 319)
            .mirror()
            .addBox(-7.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 18.5F, -1.0F, 0.0F, 0.3491F, 0.5672F)
      );
      PartDefinition cube_r95 = hip.addOrReplaceChild(
         "cube_r95",
         CubeListBuilder.create()
            .texOffs(164, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 0.683F, 18.4702F, 0.5354F, -0.0309F, 1.0297F)
      );
      PartDefinition cube_r96 = hip.addOrReplaceChild(
         "cube_r96",
         CubeListBuilder.create()
            .texOffs(79, 297)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -3.317F, 14.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r97 = hip.addOrReplaceChild(
         "cube_r97",
         CubeListBuilder.create()
            .texOffs(399, 99)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -3.317F, 14.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r98 = hip.addOrReplaceChild(
         "cube_r98",
         CubeListBuilder.create().texOffs(303, 319).addBox(0.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.0F, 18.5F, -1.0F, 0.0F, -0.3491F, -0.5672F)
      );
      PartDefinition cube_r99 = hip.addOrReplaceChild(
         "cube_r99",
         CubeListBuilder.create().texOffs(164, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 0.683F, 18.4702F, 0.5354F, 0.0309F, -1.0297F)
      );
      PartDefinition cube_r100 = hip.addOrReplaceChild(
         "cube_r100",
         CubeListBuilder.create().texOffs(79, 297).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -3.317F, 14.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r101 = hip.addOrReplaceChild(
         "cube_r101",
         CubeListBuilder.create().texOffs(399, 99).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -3.317F, 14.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition tail1 = hip.addOrReplaceChild(
         "tail1",
         CubeListBuilder.create().texOffs(109, 0).addBox(-13.0F, -1.0F, 0.0F, 26.0F, 32.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.0F, 22.0F, -0.1309F, 0.0F, 0.0F)
      );
      PartDefinition cube_r102 = tail1.addOrReplaceChild(
         "cube_r102",
         CubeListBuilder.create()
            .texOffs(303, 319)
            .mirror()
            .addBox(-7.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.0F, 22.5F, 1.0F, 0.0F, 0.3491F, 0.5672F)
      );
      PartDefinition cube_r103 = tail1.addOrReplaceChild(
         "cube_r103",
         CubeListBuilder.create()
            .texOffs(197, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 6.683F, 17.4702F, 0.5354F, -0.0309F, 1.3788F)
      );
      PartDefinition cube_r104 = tail1.addOrReplaceChild(
         "cube_r104",
         CubeListBuilder.create()
            .texOffs(72, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.0F, -4.317F, 17.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r105 = tail1.addOrReplaceChild(
         "cube_r105",
         CubeListBuilder.create().texOffs(303, 319).addBox(0.0F, -12.5F, 0.0F, 7.0F, 9.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0F, 22.5F, 1.0F, 0.0F, -0.3491F, -0.5672F)
      );
      PartDefinition cube_r106 = tail1.addOrReplaceChild(
         "cube_r106",
         CubeListBuilder.create().texOffs(197, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 6.683F, 17.4702F, 0.5354F, 0.0309F, -1.3788F)
      );
      PartDefinition cube_r107 = tail1.addOrReplaceChild(
         "cube_r107",
         CubeListBuilder.create().texOffs(72, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.0F, -4.317F, 17.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r108 = tail1.addOrReplaceChild(
         "cube_r108",
         CubeListBuilder.create()
            .texOffs(0, 266)
            .addBox(-5.0F, -4.9147F, -27.1215F, 10.0F, 10.0F, 29.0F, new CubeDeformation(0.0F))
            .texOffs(132, 394)
            .addBox(-3.0F, -4.9147F, 1.8785F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -6.9036F, 11.8464F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r109 = tail1.addOrReplaceChild(
         "cube_r109",
         CubeListBuilder.create()
            .texOffs(253, 246)
            .addBox(-5.0F, -7.9147F, -25.9215F, 10.0F, 10.0F, 29.0F, new CubeDeformation(0.05F))
            .texOffs(279, 371)
            .addBox(-3.0F, -7.9147F, 3.0784F, 6.0F, 10.0F, 11.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -6.9036F, 11.8464F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition tail2 = tail1.addOrReplaceChild(
         "tail2",
         CubeListBuilder.create().texOffs(97, 171).addBox(-12.0F, -2.0F, 0.0F, 24.0F, 26.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 2.0F, 22.0F, -0.1309F, 0.0F, 0.0F)
      );
      PartDefinition cube_r110 = tail2.addOrReplaceChild(
         "cube_r110",
         CubeListBuilder.create()
            .texOffs(197, 392)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 4.683F, 18.4702F, 0.5354F, -0.0309F, 1.4224F)
      );
      PartDefinition cube_r111 = tail2.addOrReplaceChild(
         "cube_r111",
         CubeListBuilder.create()
            .texOffs(136, 319)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -6.317F, 14.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r112 = tail2.addOrReplaceChild(
         "cube_r112",
         CubeListBuilder.create()
            .texOffs(35, 399)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -6.317F, 14.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r113 = tail2.addOrReplaceChild(
         "cube_r113",
         CubeListBuilder.create().texOffs(197, 392).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 4.683F, 18.4702F, 0.5354F, 0.0309F, -1.4224F)
      );
      PartDefinition cube_r114 = tail2.addOrReplaceChild(
         "cube_r114",
         CubeListBuilder.create().texOffs(136, 319).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -6.317F, 14.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r115 = tail2.addOrReplaceChild(
         "cube_r115",
         CubeListBuilder.create().texOffs(35, 399).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -6.317F, 14.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r116 = tail2.addOrReplaceChild(
         "cube_r116",
         CubeListBuilder.create().texOffs(0, 306).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -6.317F, 10.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition cube_r117 = tail2.addOrReplaceChild(
         "cube_r117",
         CubeListBuilder.create().texOffs(395, 0).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -6.317F, 10.4702F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition tail3 = tail2.addOrReplaceChild(
         "tail3",
         CubeListBuilder.create().texOffs(0, 182).addBox(-11.0F, -2.0F, 0.0F, 22.0F, 21.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 22.0F)
      );
      PartDefinition cube_r118 = tail3.addOrReplaceChild(
         "cube_r118",
         CubeListBuilder.create()
            .texOffs(314, 384)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -5.317F, 13.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r119 = tail3.addOrReplaceChild(
         "cube_r119",
         CubeListBuilder.create()
            .texOffs(393, 30)
            .mirror()
            .addBox(-3.0F, -4.5777F, -12.0024F, 6.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 3.683F, 18.4702F, 0.5354F, -0.0309F, 1.466F)
      );
      PartDefinition cube_r120 = tail3.addOrReplaceChild(
         "cube_r120",
         CubeListBuilder.create().texOffs(314, 384).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -5.317F, 13.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r121 = tail3.addOrReplaceChild(
         "cube_r121",
         CubeListBuilder.create().texOffs(393, 30).addBox(-3.0F, -4.5777F, -12.0024F, 6.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 3.683F, 18.4702F, 0.5354F, 0.0309F, -1.466F)
      );
      PartDefinition cube_r122 = tail3.addOrReplaceChild(
         "cube_r122",
         CubeListBuilder.create().texOffs(0, 306).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -4.317F, 16.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition cube_r123 = tail3.addOrReplaceChild(
         "cube_r123",
         CubeListBuilder.create().texOffs(395, 0).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.317F, 16.4702F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition tail4 = tail3.addOrReplaceChild(
         "tail4",
         CubeListBuilder.create().texOffs(206, 0).addBox(-10.0F, -2.0F, 0.0F, 20.0F, 18.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 22.0F, 0.0436F, 0.0F, 0.0F)
      );
      PartDefinition cube_r124 = tail4.addOrReplaceChild(
         "cube_r124",
         CubeListBuilder.create()
            .texOffs(348, 386)
            .mirror()
            .addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 3.683F, 17.4702F, 0.5354F, -0.0309F, 1.5969F)
      );
      PartDefinition cube_r125 = tail4.addOrReplaceChild(
         "cube_r125",
         CubeListBuilder.create().texOffs(348, 386).addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 3.683F, 17.4702F, 0.5354F, 0.0309F, -1.5969F)
      );
      PartDefinition cube_r126 = tail4.addOrReplaceChild(
         "cube_r126",
         CubeListBuilder.create().texOffs(352, 30).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.317F, 17.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild(
         "tail5",
         CubeListBuilder.create().texOffs(190, 207).addBox(-10.0F, -4.0F, 0.0F, 20.0F, 16.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 2.0F, 22.0F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r127 = tail5.addOrReplaceChild(
         "cube_r127",
         CubeListBuilder.create()
            .texOffs(348, 386)
            .mirror()
            .addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 1.683F, 18.4702F, 0.5354F, -0.0309F, 1.5969F)
      );
      PartDefinition cube_r128 = tail5.addOrReplaceChild(
         "cube_r128",
         CubeListBuilder.create()
            .texOffs(314, 384)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -7.317F, 13.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r129 = tail5.addOrReplaceChild(
         "cube_r129",
         CubeListBuilder.create().texOffs(348, 386).addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 1.683F, 18.4702F, 0.5354F, 0.0309F, -1.5969F)
      );
      PartDefinition cube_r130 = tail5.addOrReplaceChild(
         "cube_r130",
         CubeListBuilder.create().texOffs(314, 384).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -7.317F, 13.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r131 = tail5.addOrReplaceChild(
         "cube_r131",
         CubeListBuilder.create().texOffs(352, 30).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -5.317F, 18.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create().texOffs(194, 55).addBox(-11.0F, -4.0F, 0.0F, 22.0F, 14.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 22.0F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r132 = tail6.addOrReplaceChild(
         "cube_r132",
         CubeListBuilder.create()
            .texOffs(348, 386)
            .mirror()
            .addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 1.683F, 18.4702F, 0.5354F, -0.0309F, 1.5969F)
      );
      PartDefinition cube_r133 = tail6.addOrReplaceChild(
         "cube_r133",
         CubeListBuilder.create()
            .texOffs(395, 222)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -6.317F, 14.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r134 = tail6.addOrReplaceChild(
         "cube_r134",
         CubeListBuilder.create()
            .texOffs(223, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -6.317F, 14.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r135 = tail6.addOrReplaceChild(
         "cube_r135",
         CubeListBuilder.create().texOffs(348, 386).addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 1.683F, 18.4702F, 0.5354F, 0.0309F, -1.5969F)
      );
      PartDefinition cube_r136 = tail6.addOrReplaceChild(
         "cube_r136",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -6.317F, 14.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r137 = tail6.addOrReplaceChild(
         "cube_r137",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -6.317F, 14.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition tail7 = tail6.addOrReplaceChild(
         "tail7",
         CubeListBuilder.create().texOffs(190, 171).addBox(-13.0F, -4.0F, 0.0F, 26.0F, 13.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 22.0F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r138 = tail7.addOrReplaceChild(
         "cube_r138",
         CubeListBuilder.create()
            .texOffs(397, 81)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r139 = tail7.addOrReplaceChild(
         "cube_r139",
         CubeListBuilder.create()
            .texOffs(287, 157)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r140 = tail7.addOrReplaceChild(
         "cube_r140",
         CubeListBuilder.create()
            .texOffs(395, 222)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r141 = tail7.addOrReplaceChild(
         "cube_r141",
         CubeListBuilder.create()
            .texOffs(223, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r142 = tail7.addOrReplaceChild(
         "cube_r142",
         CubeListBuilder.create().texOffs(397, 81).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r143 = tail7.addOrReplaceChild(
         "cube_r143",
         CubeListBuilder.create().texOffs(287, 157).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r144 = tail7.addOrReplaceChild(
         "cube_r144",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r145 = tail7.addOrReplaceChild(
         "cube_r145",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r146 = tail7.addOrReplaceChild(
         "cube_r146",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r147 = tail7.addOrReplaceChild(
         "cube_r147",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition tail8 = tail7.addOrReplaceChild(
         "tail8",
         CubeListBuilder.create().texOffs(192, 121).addBox(-13.0F, -4.0F, 0.0F, 26.0F, 13.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.8203F, 21.6658F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r148 = tail8.addOrReplaceChild(
         "cube_r148",
         CubeListBuilder.create()
            .texOffs(397, 198)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -0.317F, 22.4702F, 0.2695F, -0.1231F, 1.534F)
      );
      PartDefinition cube_r149 = tail8.addOrReplaceChild(
         "cube_r149",
         CubeListBuilder.create()
            .texOffs(291, 0)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -0.317F, 22.4702F, -0.0796F, -0.1231F, 1.534F)
      );
      PartDefinition cube_r150 = tail8.addOrReplaceChild(
         "cube_r150",
         CubeListBuilder.create()
            .texOffs(397, 130)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r151 = tail8.addOrReplaceChild(
         "cube_r151",
         CubeListBuilder.create()
            .texOffs(289, 121)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r152 = tail8.addOrReplaceChild(
         "cube_r152",
         CubeListBuilder.create()
            .texOffs(395, 222)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r153 = tail8.addOrReplaceChild(
         "cube_r153",
         CubeListBuilder.create()
            .texOffs(223, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r154 = tail8.addOrReplaceChild(
         "cube_r154",
         CubeListBuilder.create().texOffs(397, 198).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -0.317F, 22.4702F, 0.2695F, 0.1231F, -1.534F)
      );
      PartDefinition cube_r155 = tail8.addOrReplaceChild(
         "cube_r155",
         CubeListBuilder.create().texOffs(291, 0).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-8.0F, -0.317F, 22.4702F, -0.0796F, 0.1231F, -1.534F)
      );
      PartDefinition cube_r156 = tail8.addOrReplaceChild(
         "cube_r156",
         CubeListBuilder.create().texOffs(397, 130).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r157 = tail8.addOrReplaceChild(
         "cube_r157",
         CubeListBuilder.create().texOffs(289, 121).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r158 = tail8.addOrReplaceChild(
         "cube_r158",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r159 = tail8.addOrReplaceChild(
         "cube_r159",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r160 = tail8.addOrReplaceChild(
         "cube_r160",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r161 = tail8.addOrReplaceChild(
         "cube_r161",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.051F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition left_leg = hip.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(194, 92)
            .addBox(-6.0F, 5.0F, -8.0F, 14.0F, 11.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(275, 207)
            .addBox(-6.0F, -11.0F, -10.0F, 14.0F, 16.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.0F, 26.8826F, 24.5755F, -0.829F, 0.0F, 0.0F)
      );
      PartDefinition cube_r162 = left_leg.addOrReplaceChild(
         "cube_r162",
         CubeListBuilder.create()
            .texOffs(371, 374)
            .mirror()
            .addBox(-4.0F, -4.5F, -4.5F, 8.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.578F, -3.4936F, 0.548F, 1.3574F, 0.5002F, -0.9786F)
      );
      PartDefinition left_knee = left_leg.addOrReplaceChild(
         "left_knee",
         CubeListBuilder.create().texOffs(332, 244).addBox(-7.0F, -2.0662F, -5.4333F, 11.0F, 19.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, 15.7544F, 1.5212F, 1.6581F, 0.0F, 0.0F)
      );
      PartDefinition left_foot = left_knee.addOrReplaceChild(
         "left_foot",
         CubeListBuilder.create().texOffs(291, 349).addBox(-5.5F, -0.5F, -8.0F, 11.0F, 9.0F, 12.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-1.5F, 13.6527F, -0.5657F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition left_toe1 = left_foot.addOrReplaceChild(
         "left_toe1",
         CubeListBuilder.create()
            .texOffs(112, 330)
            .addBox(-2.5F, -0.75F, -4.95F, 5.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(273, 157)
            .addBox(-1.5F, 0.25F, -6.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 3.25F, -8.05F)
      );
      PartDefinition left_toe2 = left_foot.addOrReplaceChild(
         "left_toe2",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .mirror()
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(273, 157)
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.619F, 3.25F, 1.2005F, 0.0F, -0.3054F, 0.0F)
      );
      PartDefinition left_toe3 = left_foot.addOrReplaceChild(
         "left_toe3",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(273, 157)
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.619F, 3.25F, 1.2005F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition right_leg = hip.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(275, 207)
            .mirror()
            .addBox(-8.0F, -11.0F, -10.0F, 14.0F, 16.0F, 20.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(194, 92)
            .mirror()
            .addBox(-8.0F, 5.0F, -8.0F, 14.0F, 11.0F, 16.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-13.0F, 26.8826F, 24.5755F, -0.829F, 0.0F, 0.0F)
      );
      PartDefinition cube_r163 = right_leg.addOrReplaceChild(
         "cube_r163",
         CubeListBuilder.create().texOffs(371, 374).addBox(-4.0F, -4.5F, -4.5F, 8.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.578F, -3.4936F, 0.548F, 1.3574F, -0.5002F, 0.9786F)
      );
      PartDefinition right_knee = right_leg.addOrReplaceChild(
         "right_knee",
         CubeListBuilder.create()
            .texOffs(332, 244)
            .mirror()
            .addBox(-4.0F, -2.0662F, -5.4333F, 11.0F, 19.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-1.0F, 15.7544F, 1.5212F, 1.6581F, 0.0F, 0.0F)
      );
      PartDefinition right_foot = right_knee.addOrReplaceChild(
         "right_foot",
         CubeListBuilder.create()
            .texOffs(291, 349)
            .mirror()
            .addBox(-5.5F, -0.5F, -8.0F, 11.0F, 9.0F, 12.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(1.5F, 13.6527F, -0.5657F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition right_toe1 = right_foot.addOrReplaceChild(
         "right_toe1",
         CubeListBuilder.create()
            .texOffs(112, 330)
            .mirror()
            .addBox(-2.5F, -0.75F, -4.95F, 5.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(273, 157)
            .mirror()
            .addBox(-1.5F, 0.25F, -6.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(0.0F, 3.25F, -8.05F)
      );
      PartDefinition right_toe2 = right_foot.addOrReplaceChild(
         "right_toe2",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(273, 157)
            .mirror()
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.619F, 3.25F, 1.2005F, 0.0F, 0.3054F, 0.0F)
      );
      PartDefinition right_toe3 = right_foot.addOrReplaceChild(
         "right_toe3",
         CubeListBuilder.create()
            .texOffs(0, 384)
            .mirror()
            .addBox(-2.5F, -0.75F, -12.95F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(273, 157)
            .mirror()
            .addBox(-1.5F, 0.25F, -14.95F, 3.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.619F, 3.25F, 1.2005F, 0.0F, -0.3054F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 512, 512);
   }

   protected void animate(AnimationState pState, AnimationDefinition pDefinition, float pAgeInTicks, float pSpeed) {
      super.animate(pState, pDefinition, pAgeInTicks, pSpeed);
      if (pState.isStarted() && this.frameAnimBit < 64) {
         this.frameAnimHash = this.frameAnimHash | 1L << this.frameAnimBit;
      }

      this.frameAnimBit++;
   }

   public void setupAnim(RakothEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.frameAnimHash = 0L;
      this.frameAnimBit = 0;
      float partialTicks = ageInTicks - (float)entity.tickCount;
      RakothAnimationState animState = entity.getAnimationState();
      this.root().getAllParts().forEach(ModelPart::resetPose);
      boolean tailCut = entity.isTailCut();
      this.tail8.visible = !tailCut;
      this.tail7.visible = !tailCut;
      this.tail6.visible = !tailCut;
      int historyIndex = animState.getAndIncrementHistoryIndex();
      animState.getBodyPositionHistory()[historyIndex] = entity.getPosition(partialTicks);
      animState.getBodyHeadYawHistory()[historyIndex] = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.getYHeadRot());
      animState.getBodyPitchHistory()[historyIndex] = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
      animState.getBodyBodyYawHistory()[historyIndex] = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
      this.animateWalk(RakothModelAnimations.walk, limbSwing, limbSwingAmount, 1.0F, 5.0F);
      this.animate(entity.smashAnimation, RakothModelAnimations.smash, ageInTicks, 1.0F);
      this.animate(entity.slideAnimation, RakothModelAnimations.slide, ageInTicks, 1.0F);
      this.animate(entity.rightSlamAnimation, RakothModelAnimations.right_slam, ageInTicks, 1.0F);
      this.animate(entity.leftSlamAnimation, RakothModelAnimations.left_slam, ageInTicks, 1.0F);
      this.animate(entity.frontSlamAnimation, RakothModelAnimations.front_slam, ageInTicks, 1.0F);
      this.animate(entity.tailswipeAnimation, RakothModelAnimations.tailswipe, ageInTicks, 1.0F);
      this.animate(entity.tailSlamAnimation, RakothModelAnimations.tail_slam, ageInTicks, 1.0F);
      this.animate(entity.tailSweepAnimation, RakothModelAnimations.tail_sweep, ageInTicks, 1.0F);
      this.animate(entity.rollStartAnimation, RakothModelAnimations.roll_start, ageInTicks, 1.0F);
      this.animate(entity.rollAnimation, RakothModelAnimations.roll, ageInTicks, 1.0F);
      this.animate(entity.rollEndAnimation, RakothModelAnimations.roll_end, ageInTicks, 1.0F);
      this.animate(entity.enrageAnimation, RakothModelAnimations.enrage, ageInTicks, 1.0F);
      this.animate(entity.turnLeftAnimation, RakothModelAnimations.turn_left, ageInTicks, 1.0F);
      this.animate(entity.turnRightAnimation, RakothModelAnimations.turn_right, ageInTicks, 1.0F);
      this.animate(entity.turnRightEndAnimation, RakothModelAnimations.turn_right_end, ageInTicks, 1.0F);
      this.animate(entity.turnLeftEndAnimation, RakothModelAnimations.turn_left_end, ageInTicks, 1.0F);
      this.animate(entity.chargeAnimation, RakothModelAnimations.charge, ageInTicks, 1.0F);
      this.animate(entity.temperAnimation, RakothModelAnimations.temper, ageInTicks, 1.0F);
      this.animate(entity.spinAnimation, RakothModelAnimations.spin, ageInTicks, 1.5F);
      this.animate(entity.staggerAnimation, RakothModelAnimations.stagger, ageInTicks, 1.0F);
      this.animate(entity.toppleAnimation, RakothModelAnimations.topple, ageInTicks, 1.0F);
      this.animate(entity.tailCutAnimation, RakothModelAnimations.tail_cut, ageInTicks, 1.0F);
      this.animate(entity.leftClawBreakAnimation, RakothModelAnimations.left_claw_break, ageInTicks, 1.0F);
      this.animate(entity.rightClawBreakAnimation, RakothModelAnimations.right_claw_break, ageInTicks, 1.0F);
      this.animate(entity.headSwipeAnimation, RakothModelAnimations.head_swipe, ageInTicks, 1.0F);
      this.animate(entity.enragedHeadSwipeAnimation, RakothModelAnimations.enraged_head_swipe, ageInTicks, 1.0F);
      this.animate(entity.smashEndAnimation, RakothModelAnimations.smash_end, ageInTicks, 1.0F);
      this.animate(entity.roarAnimation, RakothModelAnimations.roar, ageInTicks, 1.0F);
      this.animate(entity.idleAnimation, RakothModelAnimations.idle, ageInTicks, 1.0F);
      this.animate(entity.frontFlinchAnimation, RakothModelAnimations.front_flinch, ageInTicks, 1.0F);
      this.animate(entity.bodyFlinchAnimation, RakothModelAnimations.body_flinch, ageInTicks, 1.0F);
      this.animate(entity.rightFlinchAnimation, RakothModelAnimations.right_flinch, ageInTicks, 1.0F);
      this.animate(entity.leftFlinchAnimation, RakothModelAnimations.left_flinch, ageInTicks, 1.0F);
      this.animate(entity.chargeEndAnimation, RakothModelAnimations.charge_end, ageInTicks, 1.0F);
      Map<ModelPart, BoneTransform> currentState = new HashMap<>();
      this.root().getAllParts().forEach(part -> currentState.put(part, BoneTransform.from(part)));
      AnimationBlender blender = animState.getGlobalBlender();
      blender.detectTransition(currentState, 5.0F, ageInTicks, this.frameAnimHash);
      blender.applyBlending(currentState, ageInTicks);
      this.applyHeadRotation(entity, netHeadYaw, headPitch);
      this.applyProceduralTurning(entity, ageInTicks, animState.getYawRotators(), animState.getPitchRotators());
   }

   private void applyHeadRotation(RakothEntity entity, float pNetHeadYaw, float pHeadPitch) {
      pNetHeadYaw = Mth.clamp(pNetHeadYaw, -30.0F, 30.0F);
      pHeadPitch = Mth.clamp(pHeadPitch, -25.0F, 45.0F);
      this.neck3.yRot = pNetHeadYaw * (float) (Math.PI / 180.0);
      this.neck3.xRot = pHeadPitch * (float) (Math.PI / 180.0);
   }

   private void applyProceduralTurning(RakothEntity entity, float ageInTicks, SmoothRotator[] yawRotators, SmoothRotator[] pitchRotators) {
      float stiffness = 0.05F;
      float damping = 0.65F;
      float bendFactor = 2.0F;
      float MAX_TURN_VELOCITY = 15.0F;
      float[] bendDistribution = new float[]{0.5F, 0.8F, 1.0F, -0.5F, -0.6F, -0.7F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F};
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

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.Rakoth.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.Rakoth;
   }

   public Optional<ModelPart> getAnyDescendantWithName(String name) {
      return this.partCache.computeIfAbsent(name, x$0 -> super.getAnyDescendantWithName(x$0));
   }
}
