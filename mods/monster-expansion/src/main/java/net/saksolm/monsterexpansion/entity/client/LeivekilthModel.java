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
import net.saksolm.monsterexpansion.entity.animations.LeivekilthAnimationState;
import net.saksolm.monsterexpansion.entity.animations.LeivekilthModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.BoneTransform;

public class LeivekilthModel<T extends LeivekilthEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "leivekilthmodel"), "main");
   private long frameAnimHash = 0L;
   private int frameAnimBit = 0;
   private final ModelPart Leivekilth;
   private final ModelPart body;
   private final ModelPart torso;
   private final ModelPart upper;
   private final ModelPart upper_neck;
   private final ModelPart neck;
   private final ModelPart head;
   private final ModelPart jaw;
   private final ModelPart head_ice;
   private final ModelPart head_anchor;
   private final ModelPart right_arm;
   private final ModelPart right_arm_membrane1;
   private final ModelPart right_arm_membrane2;
   private final ModelPart right_forearm;
   private final ModelPart right_arm_tip;
   private final ModelPart right_lower_ice;
   private final ModelPart right_upper_ice2;
   private final ModelPart right_armtip_membrane1;
   private final ModelPart right_armtip_membrane2;
   private final ModelPart right_upper_ice1;
   private final ModelPart right_forearm_membrane1;
   private final ModelPart right_forearm_membrane2;
   private final ModelPart left_arm;
   private final ModelPart left_arm_membrane1;
   private final ModelPart left_arm_membrane2;
   private final ModelPart left_forearm;
   private final ModelPart left_arm_tip;
   private final ModelPart left_lower_ice;
   private final ModelPart left_upper_ice2;
   private final ModelPart left_armtip_membrane1;
   private final ModelPart left_armtip_membrane2;
   private final ModelPart left_upper_ice1;
   private final ModelPart left_forearm_membrane1;
   private final ModelPart left_forearm_membrane2;
   private final ModelPart tip7;
   private final ModelPart lower;
   private final ModelPart tail;
   private final ModelPart tail1;
   private final ModelPart tail2;
   private final ModelPart tail3;
   private final ModelPart tail4;
   private final ModelPart tail5;
   private final ModelPart tail6;
   private final ModelPart tail6_anchor;
   private final ModelPart tail5_anchor;
   private final ModelPart tail4_anchor;
   private final ModelPart tail3_anchor;
   private final ModelPart tail2_anchor;
   private final ModelPart tail1_anchor;
   private final ModelPart tail_anchor;
   private ModelPart[] spineBones;
   private final Map<String, Optional<ModelPart>> partCache = new HashMap<>();

   public LeivekilthModel(ModelPart root) {
      this.Leivekilth = root.getChild("Leivekilth");
      this.body = this.Leivekilth.getChild("body");
      this.torso = this.body.getChild("torso");
      this.upper = this.torso.getChild("upper");
      this.upper_neck = this.upper.getChild("upper_neck");
      this.neck = this.upper_neck.getChild("neck");
      this.head = this.neck.getChild("head");
      this.jaw = this.head.getChild("jaw");
      this.head_ice = this.head.getChild("head_ice");
      this.head_anchor = this.head.getChild("head_anchor");
      this.right_arm = this.upper.getChild("right_arm");
      this.right_arm_membrane1 = this.right_arm.getChild("right_arm_membrane1");
      this.right_arm_membrane2 = this.right_arm_membrane1.getChild("right_arm_membrane2");
      this.right_forearm = this.right_arm.getChild("right_forearm");
      this.right_arm_tip = this.right_forearm.getChild("right_arm_tip");
      this.right_lower_ice = this.right_arm_tip.getChild("right_lower_ice");
      this.right_upper_ice2 = this.right_arm_tip.getChild("right_upper_ice2");
      this.right_armtip_membrane1 = this.right_arm_tip.getChild("right_armtip_membrane1");
      this.right_armtip_membrane2 = this.right_armtip_membrane1.getChild("right_armtip_membrane2");
      this.right_upper_ice1 = this.right_forearm.getChild("right_upper_ice1");
      this.right_forearm_membrane1 = this.right_forearm.getChild("right_forearm_membrane1");
      this.right_forearm_membrane2 = this.right_forearm_membrane1.getChild("right_forearm_membrane2");
      this.left_arm = this.upper.getChild("left_arm");
      this.left_arm_membrane1 = this.left_arm.getChild("left_arm_membrane1");
      this.left_arm_membrane2 = this.left_arm_membrane1.getChild("left_arm_membrane2");
      this.left_forearm = this.left_arm.getChild("left_forearm");
      this.left_arm_tip = this.left_forearm.getChild("left_arm_tip");
      this.left_lower_ice = this.left_arm_tip.getChild("left_lower_ice");
      this.left_upper_ice2 = this.left_arm_tip.getChild("left_upper_ice2");
      this.left_armtip_membrane1 = this.left_arm_tip.getChild("left_armtip_membrane1");
      this.left_armtip_membrane2 = this.left_armtip_membrane1.getChild("left_armtip_membrane2");
      this.left_upper_ice1 = this.left_forearm.getChild("left_upper_ice1");
      this.left_forearm_membrane1 = this.left_forearm.getChild("left_forearm_membrane1");
      this.left_forearm_membrane2 = this.left_forearm_membrane1.getChild("left_forearm_membrane2");
      this.tip7 = this.upper.getChild("tip7");
      this.lower = this.torso.getChild("lower");
      this.tail = this.lower.getChild("tail");
      this.tail1 = this.tail.getChild("tail1");
      this.tail2 = this.tail1.getChild("tail2");
      this.tail3 = this.tail2.getChild("tail3");
      this.tail4 = this.tail3.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
      this.tail6_anchor = this.tail6.getChild("tail6_anchor");
      this.tail5_anchor = this.tail5.getChild("tail5_anchor");
      this.tail4_anchor = this.tail4.getChild("tail4_anchor");
      this.tail3_anchor = this.tail3.getChild("tail3_anchor");
      this.tail2_anchor = this.tail2.getChild("tail2_anchor");
      this.tail1_anchor = this.tail1.getChild("tail1_anchor");
      this.tail_anchor = this.tail.getChild("tail_anchor");
      this.spineBones = new ModelPart[]{this.upper_neck, this.neck, this.tail, this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6};
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition Leivekilth = partdefinition.addOrReplaceChild("Leivekilth", CubeListBuilder.create(), PartPose.offset(0.0F, -49.0F, 0.0F));
      PartDefinition body = Leivekilth.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition torso = body.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 24.0F, 0.0F, -0.4363F, 0.0F, 0.0F));
      PartDefinition upper = torso.addOrReplaceChild(
         "upper",
         CubeListBuilder.create()
            .texOffs(475, 446)
            .addBox(-26.5F, 0.25F, -63.75F, 53.0F, 70.0F, 32.0F, new CubeDeformation(0.0F))
            .texOffs(646, 428)
            .addBox(-24.5F, -6.5F, -32.24F, 49.0F, 82.0F, 32.0F, new CubeDeformation(0.0F))
            .texOffs(333, -4)
            .addBox(11.5F, -22.5F, -24.24F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F))
            .texOffs(333, 13)
            .addBox(19.5F, -22.5F, -24.24F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F))
            .texOffs(409, -9)
            .addBox(-1.5F, -21.5F, -32.24F, 0.0F, 16.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(382, -10)
            .addBox(-9.5F, -21.5F, -32.24F, 0.0F, 16.0F, 13.0F, new CubeDeformation(0.0F))
            .texOffs(654, 330)
            .addBox(-33.5F, -3.5F, -32.25F, 67.0F, 65.0F, 32.0F, new CubeDeformation(0.0F))
            .texOffs(804, 83)
            .addBox(11.125F, -25.376F, -32.9664F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(805, 103)
            .addBox(10.625F, -16.126F, -34.7164F, 5.0F, 14.0F, 9.0F, new CubeDeformation(0.0F))
            .texOffs(791, 96)
            .addBox(11.125F, -35.876F, -32.0914F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .texOffs(798, 57)
            .addBox(12.25F, -46.751F, -31.2164F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(791, 86)
            .addBox(11.125F, -39.751F, -31.2164F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(773, 123)
            .addBox(-16.875F, -9.626F, -15.4664F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(774, 107)
            .addBox(-16.875F, -20.126F, -14.5914F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .texOffs(769, 101)
            .addBox(-15.75F, -31.001F, -13.7164F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(778, 97)
            .addBox(-16.875F, -24.001F, -13.7164F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offset(0.0F, -27.0F, 27.0F)
      );
      PartDefinition cube_r1 = upper.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(792, 112)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(760, 93)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.625F, -29.426F, -11.0914F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r2 = upper.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(760, 112)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(751, 93)
            .addBox(-1.126F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.625F, -29.426F, -14.5914F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r3 = upper.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(807, 55)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(798, 67)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.375F, -45.176F, -28.5914F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r4 = upper.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create()
            .texOffs(776, 69)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(789, 67)
            .addBox(-1.124F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.375F, -45.176F, -32.0914F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r5 = upper.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(382, 13).addBox(0.0F, -8.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-28.6F, -8.8F, -17.24F, 0.0F, 0.0F, -0.6545F)
      );
      PartDefinition cube_r6 = upper.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(391, 40).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.5F, -13.5F, -31.24F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r7 = upper.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(391, 57).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.5F, -13.5F, -23.24F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r8 = upper.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(333, 57).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(19.5F, -14.5F, -12.24F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r9 = upper.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(362, 40).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(19.5F, -14.5F, -4.24F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r10 = upper.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(333, 40).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(19.5F, -14.5F, -20.24F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r11 = upper.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(382, -4).addBox(0.0F, -8.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(28.6F, -8.8F, -17.24F, 0.0F, 0.0F, 0.6545F)
      );
      PartDefinition upper_neck = upper.addOrReplaceChild(
         "upper_neck",
         CubeListBuilder.create()
            .texOffs(477, 325)
            .addBox(-23.0F, -28.2441F, -22.3479F, 46.0F, 60.0F, 42.0F, new CubeDeformation(0.0F))
            .texOffs(704, 114)
            .addBox(-11.625F, -41.4951F, 3.1857F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.015F))
            .texOffs(704, 124)
            .addBox(-11.625F, -37.6201F, 2.3107F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(693, 102)
            .addBox(-10.5F, -48.4951F, 3.1857F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(333, 74)
            .addBox(12.0F, -44.2441F, -0.3378F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(333, 91)
            .addBox(4.0F, -44.2441F, 0.6622F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(395, 26)
            .addBox(-1.5F, -44.2441F, 8.6622F, 0.0F, 16.0F, 11.0F, new CubeDeformation(0.0F))
            .texOffs(395, 9)
            .addBox(-9.5F, -44.2441F, 8.6622F, 0.0F, 16.0F, 11.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 22.7441F, -51.9021F)
      );
      PartDefinition cube_r12 = upper_neck.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(333, 13).addBox(0.0F, -16.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-22.4F, -21.6441F, 8.1622F, 0.0F, 0.0F, -0.6545F)
      );
      PartDefinition cube_r13 = upper_neck.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(333, -4).addBox(0.0F, -16.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(22.4F, -21.6441F, 8.1622F, 0.0F, 0.0F, 0.6545F)
      );
      PartDefinition cube_r14 = upper_neck.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(362, 57).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.5F, -36.2441F, 12.6621F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r15 = upper_neck.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create()
            .texOffs(362, 74)
            .addBox(0.0F, -8.0F, -7.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(362, 91)
            .addBox(8.0F, -8.0F, -7.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.0F, -36.2441F, 2.6622F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r16 = upper_neck.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create()
            .texOffs(702, 95)
            .addBox(-0.251F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(691, 112)
            .addBox(-1.375F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.25F, -46.9201F, 2.3107F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r17 = upper_neck.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(711, 95)
            .addBox(-0.25F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(721, 112)
            .addBox(-1.375F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.25F, -46.9201F, 5.8107F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition neck = upper_neck.addOrReplaceChild(
         "neck",
         CubeListBuilder.create()
            .texOffs(376, 398)
            .addBox(-17.5F, -10.75F, -21.5F, 35.0F, 49.0F, 30.0F, new CubeDeformation(0.0F))
            .texOffs(724, 92)
            .addBox(3.5F, -19.251F, -14.9664F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(720, 102)
            .addBox(2.375F, -12.251F, -14.9664F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(362, 40)
            .addBox(-3.5F, -26.7408F, -6.4896F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(333, 40)
            .addBox(4.5F, -26.7408F, -7.4896F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(333, 91)
            .addBox(-11.5F, -26.8337F, -19.4942F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(333, 74)
            .addBox(-3.5F, -26.8337F, -20.4942F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -20.4941F, -9.8479F, 0.0436F, 0.0F, 0.0F)
      );
      PartDefinition cube_r18 = neck.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create()
            .texOffs(362, 91)
            .addBox(-2.5023F, -8.0464F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(362, 74)
            .addBox(-10.5023F, -8.0464F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(391, 57)
            .addBox(10.5023F, -7.9536F, -11.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(362, 57)
            .addBox(2.5023F, -7.9536F, -11.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.5F, -18.7872F, -6.9919F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r19 = neck.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create()
            .texOffs(747, 112)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(742, 93)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.625F, -17.676F, -12.3414F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r20 = neck.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(734, 112)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(733, 93)
            .addBox(-1.124F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.625F, -17.676F, -15.8414F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition head = neck.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(272, 416)
            .addBox(-16.0F, -6.0F, -19.25F, 32.0F, 23.0F, 19.0F, new CubeDeformation(0.0F))
            .texOffs(245, 374)
            .addBox(-16.0F, 43.0F, -38.5F, 4.0F, 23.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(258, 378)
            .addBox(-15.75F, 66.0F, -38.5F, 2.0F, 21.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(214, 422)
            .addBox(5.0F, -1.0F, -39.25F, 10.0F, 17.0F, 37.0F, new CubeDeformation(0.0F))
            .texOffs(98, 422)
            .addBox(-15.0F, -1.0F, -39.25F, 10.0F, 17.0F, 37.0F, new CubeDeformation(0.0F))
            .texOffs(156, 406)
            .addBox(-5.0F, -1.0F, -39.25F, 10.0F, 15.0F, 37.0F, new CubeDeformation(0.0F))
            .texOffs(226, 367)
            .addBox(-15.25F, 15.25F, -38.5F, 5.0F, 28.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(241, 363)
            .addBox(-8.25F, 13.25F, -38.5F, 2.0F, 6.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(248, 369)
            .addBox(-8.25F, 19.25F, -38.5F, 2.0F, 4.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(594, 83)
            .mirror()
            .addBox(3.25F, -5.5F, -38.5F, 19.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(182, 377)
            .addBox(-5.0F, -3.0F, -39.25F, 10.0F, 2.0F, 23.0F, new CubeDeformation(0.0F))
            .texOffs(248, 369)
            .mirror()
            .addBox(6.25F, 19.25F, -38.5F, 2.0F, 4.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(241, 363)
            .mirror()
            .addBox(6.25F, 13.25F, -38.5F, 2.0F, 6.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(258, 378)
            .mirror()
            .addBox(13.75F, 66.0F, -38.5F, 2.0F, 21.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(245, 374)
            .mirror()
            .addBox(12.0F, 43.0F, -38.5F, 4.0F, 23.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(226, 367)
            .mirror()
            .addBox(10.25F, 15.25F, -38.5F, 5.0F, 28.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(664, 120)
            .addBox(-4.0F, -17.0F, -39.25F, 8.0F, 14.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(594, 83)
            .addBox(-22.25F, -5.5F, -38.5F, 19.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.5F, -21.25F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r21 = head.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(563, 108)
            .addBox(-0.375F, -31.25F, -5.25F, 3.0F, 13.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(570, 119)
            .addBox(-1.375F, -7.25F, -5.25F, 5.0F, 16.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(574, 102)
            .addBox(-1.375F, -19.0F, -5.25F, 5.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.125F, -9.876F, -26.9664F, -0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r22 = head.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create().texOffs(635, 111).addBox(-2.3125F, 11.7262F, -4.4995F, 5.0F, 16.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-30.9375F, -6.3522F, -34.7169F, 0.0F, -1.5708F, -1.5708F)
      );
      PartDefinition cube_r23 = head.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create().texOffs(547, 119).addBox(-2.624F, -7.25F, -5.25F, 5.0F, 16.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.125F, -8.126F, -21.7164F, -0.48F, 0.0F, 0.0F)
      );
      PartDefinition cube_r24 = head.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(670, 65)
            .mirror()
            .addBox(-2.625F, -14.25F, -5.25F, 2.0F, 23.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.875F, -9.876F, -26.9664F, -0.2921F, 0.0905F, 0.2921F)
      );
      PartDefinition cube_r25 = head.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create()
            .texOffs(661, 70)
            .mirror()
            .addBox(-2.625F, -9.25F, -5.25F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.875F, -4.626F, -26.9664F, -0.4847F, 0.1509F, 0.5033F)
      );
      PartDefinition cube_r26 = head.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create()
            .texOffs(546, 93)
            .mirror()
            .addBox(-33.7786F, -5.1926F, -0.875F, 26.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.0286F, 7.6926F, -23.625F, 0.0F, -0.3491F, 0.3491F)
      );
      PartDefinition cube_r27 = head.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create()
            .texOffs(553, 86)
            .mirror()
            .addBox(-8.0767F, -4.1698F, -0.875F, 18.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.0286F, 7.6926F, -23.625F, -0.0475F, -0.346F, 0.4883F)
      );
      PartDefinition cube_r28 = head.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create()
            .texOffs(622, 109)
            .mirror()
            .addBox(-1.8125F, -12.0955F, -3.3555F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(600, 118)
            .mirror()
            .addBox(-0.9375F, -27.5955F, -3.3555F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.9375F, -6.3522F, -34.7169F, 0.0F, 1.5708F, 1.6581F)
      );
      PartDefinition cube_r29 = head.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create()
            .texOffs(609, 109)
            .mirror()
            .addBox(-1.8125F, -12.1172F, 1.3574F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(591, 118)
            .mirror()
            .addBox(-0.9385F, -27.2672F, 1.3574F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.9375F, -6.3522F, -34.7169F, 0.0F, 1.5708F, 1.4835F)
      );
      PartDefinition cube_r30 = head.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create()
            .texOffs(600, 76)
            .mirror()
            .addBox(0.0F, -0.5F, -0.875F, 18.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(22.5F, -4.0F, -37.625F, 0.0F, 0.0F, 0.1309F)
      );
      PartDefinition cube_r31 = head.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create()
            .texOffs(606, 73)
            .mirror()
            .addBox(0.0F, -0.25F, -0.875F, 18.0F, 2.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(39.6219F, 0.0192F, -37.625F, 0.0F, 0.0F, 0.4363F)
      );
      PartDefinition cube_r32 = head.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create()
            .texOffs(607, 99)
            .mirror()
            .addBox(-0.9275F, -18.6488F, -0.9995F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(616, 93)
            .mirror()
            .addBox(-1.8105F, -7.7738F, -1.8745F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(596, 108)
            .mirror()
            .addBox(-1.8115F, -11.6488F, -0.9995F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(633, 94)
            .mirror()
            .addBox(-1.8115F, 2.7262F, -2.7495F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(635, 111)
            .mirror()
            .addBox(-2.6875F, 11.7262F, -4.4995F, 5.0F, 16.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.9375F, -6.3522F, -34.7169F, 0.0F, 1.5708F, 1.5708F)
      );
      PartDefinition cube_r33 = head.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create()
            .texOffs(561, 83)
            .mirror()
            .addBox(8.4098F, -4.9145F, -0.875F, 18.0F, 2.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.0286F, 7.6926F, -23.625F, -0.1526F, -0.3152F, 0.8097F)
      );
      PartDefinition jaw = head.addOrReplaceChild(
         "jaw",
         CubeListBuilder.create()
            .texOffs(292, 459)
            .addBox(-16.0F, 0.0F, -19.25F, 32.0F, 14.0F, 19.0F, new CubeDeformation(0.0F))
            .texOffs(214, 477)
            .addBox(5.0F, -1.0F, -38.25F, 6.0F, 14.0F, 19.0F, new CubeDeformation(0.0F))
            .texOffs(142, 477)
            .addBox(-11.0F, -1.0F, -38.25F, 6.0F, 14.0F, 19.0F, new CubeDeformation(0.0F))
            .texOffs(174, 459)
            .addBox(-5.0F, -3.0F, -38.25F, 10.0F, 16.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 17.0F, 0.0F)
      );
      PartDefinition head_ice = head.addOrReplaceChild("head_ice", CubeListBuilder.create(), PartPose.offset(-30.9375F, -6.3522F, -34.7169F));
      PartDefinition cube_r34 = head_ice.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create()
            .texOffs(526, 124)
            .addBox(-2.625F, -2.25F, -5.25F, 5.0F, 11.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(533, 110)
            .addBox(-1.625F, -10.75F, -5.25F, 3.0F, 9.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(31.0625F, -0.0238F, 18.2505F, -0.6981F, 0.0F, 0.0F)
      );
      PartDefinition cube_r35 = head_ice.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create().texOffs(548, 102).addBox(-2.625F, -19.0F, -5.25F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(32.0625F, -1.7738F, 13.0005F, -0.48F, 0.0F, 0.0F)
      );
      PartDefinition cube_r36 = head_ice.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create().texOffs(661, 70).addBox(0.625F, -9.25F, -5.25F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(25.0625F, 1.7262F, 7.7505F, -0.4847F, -0.1509F, -0.5033F)
      );
      PartDefinition cube_r37 = head_ice.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create().texOffs(670, 65).addBox(0.625F, -14.25F, -5.25F, 2.0F, 23.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(25.0625F, -3.5238F, 7.7505F, -0.2921F, -0.0905F, -0.2921F)
      );
      PartDefinition cube_r38 = head_ice.addOrReplaceChild(
         "cube_r38",
         CubeListBuilder.create().texOffs(641, 75).addBox(0.0152F, -15.917F, -0.1586F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(28.9375F, -34.6478F, -2.2831F, -0.3483F, 0.0114F, 0.0435F)
      );
      PartDefinition cube_r39 = head_ice.addOrReplaceChild(
         "cube_r39",
         CubeListBuilder.create().texOffs(650, 75).addBox(-2.0152F, -15.917F, -0.1586F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(32.9375F, -34.6478F, -2.2831F, -0.3483F, -0.0114F, -0.0435F)
      );
      PartDefinition cube_r40 = head_ice.addOrReplaceChild(
         "cube_r40",
         CubeListBuilder.create().texOffs(672, 91).addBox(-4.0F, -24.0F, -0.25F, 4.0F, 24.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(34.9375F, -10.6478F, -4.2831F, -0.0869F, 0.0F, -0.0869F)
      );
      PartDefinition cube_r41 = head_ice.addOrReplaceChild(
         "cube_r41",
         CubeListBuilder.create().texOffs(655, 91).addBox(0.0F, -24.0F, -0.25F, 4.0F, 24.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(26.9375F, -10.6478F, -4.2831F, -0.0869F, 0.0F, 0.0869F)
      );
      PartDefinition cube_r42 = head_ice.addOrReplaceChild(
         "cube_r42",
         CubeListBuilder.create().texOffs(561, 83).addBox(-26.4098F, -4.9145F, -0.875F, 18.0F, 2.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.9089F, 14.0448F, 11.0919F, -0.1526F, 0.3152F, -0.8097F)
      );
      PartDefinition cube_r43 = head_ice.addOrReplaceChild(
         "cube_r43",
         CubeListBuilder.create().texOffs(553, 86).addBox(-9.9233F, -4.1698F, -0.875F, 18.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.9089F, 14.0448F, 11.0919F, -0.0475F, 0.346F, -0.4883F)
      );
      PartDefinition cube_r44 = head_ice.addOrReplaceChild(
         "cube_r44",
         CubeListBuilder.create().texOffs(546, 93).addBox(7.7786F, -5.1926F, -0.875F, 26.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.9089F, 14.0448F, 11.0919F, 0.0F, 0.3491F, -0.3491F)
      );
      PartDefinition cube_r45 = head_ice.addOrReplaceChild(
         "cube_r45",
         CubeListBuilder.create().texOffs(606, 73).addBox(-18.0F, -0.25F, -0.875F, 18.0F, 2.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.6844F, 6.3715F, -2.9081F, 0.0F, 0.0F, -0.4363F)
      );
      PartDefinition cube_r46 = head_ice.addOrReplaceChild(
         "cube_r46",
         CubeListBuilder.create().texOffs(600, 76).addBox(-18.0F, -0.5F, -0.875F, 18.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.4375F, 2.3522F, -2.9081F, 0.0F, 0.0F, -0.1309F)
      );
      PartDefinition cube_r47 = head_ice.addOrReplaceChild(
         "cube_r47",
         CubeListBuilder.create()
            .texOffs(591, 118)
            .addBox(-1.0615F, -27.2672F, 1.3574F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(609, 109)
            .addBox(-2.1875F, -12.1172F, 1.3574F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, -1.4835F)
      );
      PartDefinition cube_r48 = head_ice.addOrReplaceChild(
         "cube_r48",
         CubeListBuilder.create()
            .texOffs(596, 108)
            .addBox(-2.1885F, -11.6488F, -0.9995F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(616, 93)
            .addBox(-2.1895F, -7.7738F, -1.8745F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(607, 99)
            .addBox(-1.0725F, -18.6488F, -0.9995F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(633, 94)
            .addBox(-2.1885F, 2.7262F, -2.7495F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, -1.5708F)
      );
      PartDefinition cube_r49 = head_ice.addOrReplaceChild(
         "cube_r49",
         CubeListBuilder.create()
            .texOffs(600, 118)
            .addBox(-1.0625F, -27.5955F, -3.3555F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(622, 109)
            .addBox(-2.1875F, -12.0955F, -3.3555F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, -1.6581F)
      );
      PartDefinition head_anchor = head.addOrReplaceChild("head_anchor", CubeListBuilder.create(), PartPose.offset(0.0F, 11.0F, -19.0F));
      PartDefinition right_arm = upper.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create()
            .texOffs(374, 323)
            .addBox(-15.0F, -2.75F, -14.25F, 16.0F, 33.0F, 35.0F, new CubeDeformation(0.0F))
            .texOffs(263, 362)
            .addBox(-54.75F, -3.25F, -14.25F, 40.0F, 23.0F, 30.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-27.0F, 6.75F, -46.0F, 0.0F, 0.3927F, -1.0472F)
      );
      PartDefinition right_arm_membrane1 = right_arm.addOrReplaceChild(
         "right_arm_membrane1",
         CubeListBuilder.create().texOffs(-28, 222).addBox(0.0F, 1.0F, -8.25F, 74.0F, 0.0F, 123.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-53.0F, 2.25F, -2.0F)
      );
      PartDefinition right_arm_membrane2 = right_arm_membrane1.addOrReplaceChild(
         "right_arm_membrane2",
         CubeListBuilder.create().texOffs(-2, 0).addBox(-30.0F, 1.0F, -0.25F, 74.0F, 0.0F, 97.0F, new CubeDeformation(0.0F)),
         PartPose.offset(30.0F, 0.0F, 115.0F)
      );
      PartDefinition right_forearm = right_arm.addOrReplaceChild(
         "right_forearm",
         CubeListBuilder.create().texOffs(262, 316).addBox(-48.7225F, -4.7365F, -10.8435F, 48.0F, 16.0F, 25.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-53.2703F, 1.4797F, 2.1107F, 1.2915F, -1.0011F, -0.4171F)
      );
      PartDefinition right_arm_tip = right_forearm.addOrReplaceChild(
         "right_arm_tip",
         CubeListBuilder.create()
            .texOffs(266, 271)
            .addBox(-116.0F, 0.25F, -9.25F, 58.0F, 5.0F, 11.0F, new CubeDeformation(0.0F))
            .texOffs(263, 288)
            .addBox(-58.25F, -1.25F, -9.25F, 59.0F, 9.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-48.7225F, -3.4865F, -1.5935F, 2.8095F, 0.8449F, -2.9141F)
      );
      PartDefinition right_lower_ice = right_arm_tip.addOrReplaceChild(
         "right_lower_ice",
         CubeListBuilder.create()
            .texOffs(503, 70)
            .addBox(-28.5F, -26.0F, -2.75F, 9.0F, 6.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(501, 85)
            .addBox(-31.5F, -25.0F, -2.35F, 15.0F, 3.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(522, 62)
            .addBox(-31.5F, -29.0F, -1.35F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(513, 62)
            .addBox(-31.5F, -34.0F, -1.35F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(520, 59)
            .addBox(-31.5F, -37.0F, -1.35F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(532, 60)
            .addBox(-31.5F, -40.0F, -1.35F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-85.5F, 23.5F, -7.45F)
      );
      PartDefinition cube_r50 = right_lower_ice.addOrReplaceChild(
         "cube_r50",
         CubeListBuilder.create()
            .texOffs(547, 65)
            .addBox(1.25F, -7.25F, -1.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(542, 67)
            .addBox(0.25F, -4.25F, -1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-22.75F, -35.75F, 0.65F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition cube_r51 = right_lower_ice.addOrReplaceChild(
         "cube_r51",
         CubeListBuilder.create().texOffs(535, 64).addBox(-0.75F, -4.25F, -1.0F, 2.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-23.25F, -32.75F, 0.65F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition cube_r52 = right_lower_ice.addOrReplaceChild(
         "cube_r52",
         CubeListBuilder.create().texOffs(545, 70).addBox(-0.75F, -0.25F, -1.0F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-22.75F, -32.75F, 1.15F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition cube_r53 = right_lower_ice.addOrReplaceChild(
         "cube_r53",
         CubeListBuilder.create().texOffs(530, 70).addBox(-1.75F, 3.75F, -1.0F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-23.25F, -32.75F, 1.65F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition cube_r54 = right_lower_ice.addOrReplaceChild(
         "cube_r54",
         CubeListBuilder.create()
            .texOffs(540, 83)
            .addBox(-0.75F, -7.25F, -1.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(538, 79)
            .addBox(-0.75F, -4.25F, -1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(543, 77)
            .addBox(-0.75F, -1.25F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(540, 85)
            .addBox(-0.75F, 3.75F, -1.0F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-17.75F, -32.75F, 3.65F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition right_upper_ice2 = right_arm_tip.addOrReplaceChild(
         "right_upper_ice2",
         CubeListBuilder.create()
            .texOffs(439, 122)
            .addBox(-31.5F, -25.0F, -2.75F, 11.0F, 3.0F, 8.0F, new CubeDeformation(0.005F))
            .texOffs(444, 107)
            .addBox(-27.5F, -26.0F, -2.45F, 7.0F, 8.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(445, 99)
            .addBox(-29.5F, -28.0F, -2.45F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(475, 110)
            .addBox(-29.5F, -33.0F, -2.45F, 2.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(477, 119)
            .addBox(-29.5F, -36.0F, -2.45F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(483, 108)
            .addBox(-29.5F, -39.0F, -2.45F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offset(20.5F, 23.5F, -7.05F)
      );
      PartDefinition cube_r55 = right_upper_ice2.addOrReplaceChild(
         "cube_r55",
         CubeListBuilder.create()
            .texOffs(500, 99)
            .addBox(2.5F, -27.0F, -1.75F, 2.0F, 7.0F, 0.0F, new CubeDeformation(0.0F))
            .texOffs(456, 94)
            .addBox(2.5F, -20.0F, -1.75F, 3.0F, 7.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(457, 75)
            .addBox(2.5F, -13.0F, -1.75F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-19.0F, -18.0F, 1.3F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition right_armtip_membrane1 = right_arm_tip.addOrReplaceChild(
         "right_armtip_membrane1",
         CubeListBuilder.create().texOffs(-61, 160).addBox(0.0F, 1.0F, 0.75F, 116.0F, 0.0F, 61.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-115.75F, 4.25F, -6.0F)
      );
      PartDefinition right_armtip_membrane2 = right_armtip_membrane1.addOrReplaceChild(
         "right_armtip_membrane2",
         CubeListBuilder.create().texOffs(-61, 98).addBox(-92.0F, 1.0F, -0.25F, 116.0F, 0.0F, 61.0F, new CubeDeformation(0.0F)),
         PartPose.offset(92.0F, 0.0F, 62.0F)
      );
      PartDefinition right_upper_ice1 = right_forearm.addOrReplaceChild(
         "right_upper_ice1",
         CubeListBuilder.create()
            .texOffs(478, 119)
            .addBox(-46.5F, -26.0F, -1.75F, 10.0F, 8.0F, 6.0F, new CubeDeformation(0.01F))
            .texOffs(487, 134)
            .addBox(-46.5F, -25.0F, -2.05F, 15.0F, 3.0F, 8.0F, new CubeDeformation(0.005F))
            .texOffs(531, 99)
            .addBox(-36.5F, -31.0F, -1.75F, 5.0F, 6.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(518, 119)
            .addBox(-36.5F, -38.0F, -1.75F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(524, 110)
            .addBox(-36.5F, -45.0F, -1.75F, 3.0F, 7.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(526, 101)
            .addBox(-36.5F, -52.0F, -1.75F, 2.0F, 7.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-2.2225F, 20.0135F, -9.3435F)
      );
      PartDefinition cube_r56 = right_upper_ice1.addOrReplaceChild(
         "cube_r56",
         CubeListBuilder.create()
            .texOffs(479, 66)
            .addBox(1.0956F, -68.9914F, 35.497F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(505, 97)
            .addBox(-0.0294F, -53.4914F, 35.497F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, -0.0873F)
      );
      PartDefinition cube_r57 = right_upper_ice1.addOrReplaceChild(
         "cube_r57",
         CubeListBuilder.create()
            .texOffs(494, 71)
            .addBox(1.0956F, -56.501F, 41.313F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(478, 97)
            .addBox(-0.0294F, -49.501F, 41.313F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(484, 81)
            .addBox(-0.0294F, -45.626F, 40.438F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .texOffs(486, 102)
            .addBox(-0.0294F, -35.126F, 39.963F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r58 = right_upper_ice1.addOrReplaceChild(
         "cube_r58",
         CubeListBuilder.create()
            .texOffs(470, 66)
            .addBox(1.0956F, -61.2876F, 46.8079F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(465, 85)
            .addBox(-0.0294F, -46.1376F, 46.8079F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, 0.0873F)
      );
      PartDefinition right_forearm_membrane1 = right_forearm.addOrReplaceChild(
         "right_forearm_membrane1",
         CubeListBuilder.create().texOffs(-123, 222).addBox(-23.0F, 1.0F, -8.25F, 47.0F, 0.0F, 123.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-25.4725F, 0.7635F, 1.4065F)
      );
      PartDefinition right_forearm_membrane2 = right_forearm_membrane1.addOrReplaceChild(
         "right_forearm_membrane2",
         CubeListBuilder.create().texOffs(-46, 51).addBox(-22.0F, 1.0F, -0.25F, 47.0F, 0.0F, 46.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-1.0F, 0.0F, 115.0F)
      );
      PartDefinition left_arm = upper.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create()
            .texOffs(374, 323)
            .mirror()
            .addBox(-1.0F, -2.75F, -14.25F, 16.0F, 33.0F, 35.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(263, 362)
            .mirror()
            .addBox(14.75F, -3.25F, -14.25F, 40.0F, 23.0F, 30.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(27.0F, 6.75F, -46.0F, 0.0F, -0.3927F, 1.0472F)
      );
      PartDefinition left_arm_membrane1 = left_arm.addOrReplaceChild(
         "left_arm_membrane1",
         CubeListBuilder.create()
            .texOffs(-28, 222)
            .mirror()
            .addBox(-74.0F, 1.0F, -8.25F, 74.0F, 0.0F, 123.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(53.0F, 2.25F, -2.0F)
      );
      PartDefinition left_arm_membrane2 = left_arm_membrane1.addOrReplaceChild(
         "left_arm_membrane2",
         CubeListBuilder.create()
            .texOffs(-2, 0)
            .mirror()
            .addBox(-44.0F, 1.0F, -0.25F, 74.0F, 0.0F, 97.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-30.0F, 0.0F, 115.0F)
      );
      PartDefinition left_forearm = left_arm.addOrReplaceChild(
         "left_forearm",
         CubeListBuilder.create()
            .texOffs(262, 316)
            .mirror()
            .addBox(0.7225F, -4.7365F, -10.8435F, 48.0F, 16.0F, 25.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(53.2703F, 1.4797F, 2.1107F, 1.2915F, 1.0011F, 0.4171F)
      );
      PartDefinition left_arm_tip = left_forearm.addOrReplaceChild(
         "left_arm_tip",
         CubeListBuilder.create()
            .texOffs(266, 271)
            .mirror()
            .addBox(58.0F, 0.25F, -9.25F, 58.0F, 5.0F, 11.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(263, 288)
            .mirror()
            .addBox(-0.75F, -1.25F, -9.25F, 59.0F, 9.0F, 18.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(48.7225F, -3.4865F, -1.5935F, 2.8095F, -0.8449F, 2.9141F)
      );
      PartDefinition left_lower_ice = left_arm_tip.addOrReplaceChild(
         "left_lower_ice",
         CubeListBuilder.create()
            .texOffs(503, 70)
            .mirror()
            .addBox(19.5F, -26.0F, -2.75F, 9.0F, 6.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(501, 85)
            .mirror()
            .addBox(16.5F, -25.0F, -2.35F, 15.0F, 3.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(522, 62)
            .mirror()
            .addBox(28.5F, -29.0F, -1.35F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(513, 62)
            .mirror()
            .addBox(29.5F, -34.0F, -1.35F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(520, 59)
            .mirror()
            .addBox(30.5F, -37.0F, -1.35F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(532, 60)
            .mirror()
            .addBox(31.5F, -40.0F, -1.35F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(85.5F, 23.5F, -7.45F)
      );
      PartDefinition cube_r59 = left_lower_ice.addOrReplaceChild(
         "cube_r59",
         CubeListBuilder.create()
            .texOffs(547, 65)
            .mirror()
            .addBox(-1.25F, -7.25F, -1.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(542, 67)
            .mirror()
            .addBox(-1.25F, -4.25F, -1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(22.75F, -35.75F, 0.65F, 0.0F, -3.1416F, 0.0F)
      );
      PartDefinition cube_r60 = left_lower_ice.addOrReplaceChild(
         "cube_r60",
         CubeListBuilder.create()
            .texOffs(535, 64)
            .mirror()
            .addBox(-1.25F, -4.25F, -1.0F, 2.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(23.25F, -32.75F, 0.65F, 0.0F, -3.1416F, 0.0F)
      );
      PartDefinition cube_r61 = left_lower_ice.addOrReplaceChild(
         "cube_r61",
         CubeListBuilder.create()
            .texOffs(545, 70)
            .mirror()
            .addBox(-2.25F, -0.25F, -1.0F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(22.75F, -32.75F, 1.15F, 0.0F, -3.1416F, 0.0F)
      );
      PartDefinition cube_r62 = left_lower_ice.addOrReplaceChild(
         "cube_r62",
         CubeListBuilder.create()
            .texOffs(530, 70)
            .mirror()
            .addBox(-2.25F, 3.75F, -1.0F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(23.25F, -32.75F, 1.65F, 0.0F, -3.1416F, 0.0F)
      );
      PartDefinition cube_r63 = left_lower_ice.addOrReplaceChild(
         "cube_r63",
         CubeListBuilder.create()
            .texOffs(540, 83)
            .mirror()
            .addBox(0.75F, -7.25F, -1.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(538, 79)
            .mirror()
            .addBox(-0.25F, -4.25F, -1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(543, 77)
            .mirror()
            .addBox(-1.25F, -1.25F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(540, 85)
            .mirror()
            .addBox(-2.25F, 3.75F, -1.0F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(17.75F, -32.75F, 3.65F, 0.0F, -3.1416F, 0.0F)
      );
      PartDefinition left_upper_ice2 = left_arm_tip.addOrReplaceChild(
         "left_upper_ice2",
         CubeListBuilder.create()
            .texOffs(439, 122)
            .mirror()
            .addBox(20.5F, -25.0F, -2.75F, 11.0F, 3.0F, 8.0F, new CubeDeformation(0.005F))
            .mirror(false)
            .texOffs(444, 107)
            .mirror()
            .addBox(20.5F, -26.0F, -2.45F, 7.0F, 8.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(445, 99)
            .mirror()
            .addBox(26.5F, -28.0F, -2.45F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(475, 110)
            .mirror()
            .addBox(27.5F, -33.0F, -2.45F, 2.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(477, 119)
            .mirror()
            .addBox(28.5F, -36.0F, -2.45F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(483, 108)
            .mirror()
            .addBox(29.5F, -39.0F, -2.45F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-20.5F, 23.5F, -7.05F)
      );
      PartDefinition cube_r64 = left_upper_ice2.addOrReplaceChild(
         "cube_r64",
         CubeListBuilder.create()
            .texOffs(500, 99)
            .mirror()
            .addBox(-4.5F, -27.0F, -1.75F, 2.0F, 7.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(456, 94)
            .mirror()
            .addBox(-5.5F, -20.0F, -1.75F, 3.0F, 7.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(457, 75)
            .mirror()
            .addBox(-6.5F, -13.0F, -1.75F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(19.0F, -18.0F, 1.3F, 0.0F, -3.1416F, 0.0F)
      );
      PartDefinition left_armtip_membrane1 = left_arm_tip.addOrReplaceChild(
         "left_armtip_membrane1",
         CubeListBuilder.create()
            .texOffs(-61, 160)
            .mirror()
            .addBox(-116.0F, 1.0F, 0.75F, 116.0F, 0.0F, 61.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(115.75F, 4.25F, -6.0F)
      );
      PartDefinition left_armtip_membrane2 = left_armtip_membrane1.addOrReplaceChild(
         "left_armtip_membrane2",
         CubeListBuilder.create()
            .texOffs(-61, 98)
            .mirror()
            .addBox(-24.0F, 1.0F, -0.25F, 116.0F, 0.0F, 61.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-92.0F, 0.0F, 62.0F)
      );
      PartDefinition left_upper_ice1 = left_forearm.addOrReplaceChild(
         "left_upper_ice1",
         CubeListBuilder.create()
            .texOffs(478, 119)
            .mirror()
            .addBox(36.5F, -26.0F, -1.75F, 10.0F, 8.0F, 6.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(487, 134)
            .mirror()
            .addBox(31.5F, -25.0F, -2.05F, 15.0F, 3.0F, 8.0F, new CubeDeformation(0.005F))
            .mirror(false)
            .texOffs(531, 99)
            .mirror()
            .addBox(31.5F, -31.0F, -1.75F, 5.0F, 6.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(518, 119)
            .mirror()
            .addBox(32.5F, -38.0F, -1.75F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(524, 110)
            .mirror()
            .addBox(33.5F, -45.0F, -1.75F, 3.0F, 7.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(526, 101)
            .mirror()
            .addBox(34.5F, -52.0F, -1.75F, 2.0F, 7.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(2.2225F, 20.0135F, -9.3435F)
      );
      PartDefinition cube_r65 = left_upper_ice1.addOrReplaceChild(
         "cube_r65",
         CubeListBuilder.create()
            .texOffs(478, 97)
            .mirror()
            .addBox(-3.9706F, -49.501F, 41.313F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(494, 71)
            .mirror()
            .addBox(-3.0956F, -56.501F, 41.313F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(486, 102)
            .mirror()
            .addBox(-3.9706F, -35.126F, 39.963F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(484, 81)
            .mirror()
            .addBox(-3.9706F, -45.626F, 40.438F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 1.5708F, 0.0F)
      );
      PartDefinition cube_r66 = left_upper_ice1.addOrReplaceChild(
         "cube_r66",
         CubeListBuilder.create()
            .texOffs(479, 66)
            .mirror()
            .addBox(-3.0956F, -68.9914F, 35.497F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(505, 97)
            .mirror()
            .addBox(-3.9706F, -53.4914F, 35.497F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 1.5708F, 0.0873F)
      );
      PartDefinition cube_r67 = left_upper_ice1.addOrReplaceChild(
         "cube_r67",
         CubeListBuilder.create()
            .texOffs(470, 66)
            .mirror()
            .addBox(-3.0956F, -61.2876F, 46.8079F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(465, 85)
            .mirror()
            .addBox(-3.9706F, -46.1376F, 46.8079F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 1.5708F, -0.0873F)
      );
      PartDefinition left_forearm_membrane1 = left_forearm.addOrReplaceChild(
         "left_forearm_membrane1",
         CubeListBuilder.create()
            .texOffs(-123, 222)
            .mirror()
            .addBox(-24.0F, 1.0F, -8.25F, 47.0F, 0.0F, 123.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(25.4725F, 0.7635F, 1.4065F)
      );
      PartDefinition left_forearm_membrane2 = left_forearm_membrane1.addOrReplaceChild(
         "left_forearm_membrane2",
         CubeListBuilder.create()
            .texOffs(-46, 51)
            .mirror()
            .addBox(-25.0F, 1.0F, -0.25F, 47.0F, 0.0F, 46.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(1.0F, 0.0F, 115.0F)
      );
      PartDefinition tip7 = upper.addOrReplaceChild(
         "tip7",
         CubeListBuilder.create()
            .texOffs(855, 62)
            .addBox(-1.375F, 20.05F, -0.875F, 4.0F, 9.0F, 5.0F, new CubeDeformation(0.015F))
            .texOffs(838, 70)
            .addBox(-1.375F, 28.5118F, -1.7508F, 4.0F, 11.0F, 7.0F, new CubeDeformation(0.01F))
            .texOffs(860, 80)
            .addBox(-1.375F, 38.9737F, -2.6267F, 4.0F, 11.0F, 9.0F, new CubeDeformation(0.015F))
            .texOffs(838, 90)
            .addBox(-1.875F, 49.4355F, -3.5025F, 5.0F, 11.0F, 11.0F, new CubeDeformation(0.01F))
            .texOffs(859, 101)
            .addBox(-1.875F, 60.2237F, -4.3767F, 5.0F, 9.0F, 12.0F, new CubeDeformation(0.015F))
            .texOffs(820, 113)
            .addBox(-1.875F, 68.7618F, -5.2508F, 5.0F, 11.0F, 14.0F, new CubeDeformation(0.01F))
            .texOffs(843, 123)
            .addBox(-1.875F, 79.8F, -6.125F, 5.0F, 7.0F, 16.0F, new CubeDeformation(0.015F))
            .texOffs(838, 54)
            .addBox(-1.375F, 9.3F, 0.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(840, 91)
            .addBox(-0.25F, -1.575F, 0.875F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(838, 44)
            .addBox(-1.375F, 5.425F, 0.875F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.015F)),
         PartPose.offsetAndRotation(2.0F, -88.926F, -7.8414F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition cube_r68 = tip7.addOrReplaceChild(
         "cube_r68",
         CubeListBuilder.create()
            .texOffs(891, 75)
            .addBox(-2.75F, 50.75F, -1.75F, 5.0F, 35.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(878, 40)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 46.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(860, 43)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.875F, 0.0F, 3.5F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r69 = tip7.addOrReplaceChild(
         "cube_r69",
         CubeListBuilder.create()
            .texOffs(825, 29)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 80.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(851, 39)
            .addBox(-1.124F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.875F, 0.0F, 0.0F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition lower = torso.addOrReplaceChild(
         "lower",
         CubeListBuilder.create()
            .texOffs(809, 428)
            .addBox(-30.0F, 0.0F, -0.75F, 60.0F, 58.0F, 38.0F, new CubeDeformation(0.0F))
            .texOffs(853, 325)
            .addBox(-23.0F, -5.1F, -0.76F, 46.0F, 70.0F, 32.0F, new CubeDeformation(0.0F))
            .texOffs(920, 94)
            .addBox(11.125F, -18.376F, 12.5336F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(915, 114)
            .addBox(10.625F, -9.126F, 10.7836F, 5.0F, 14.0F, 9.0F, new CubeDeformation(0.0F))
            .texOffs(907, 107)
            .addBox(11.125F, -28.876F, 13.4086F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .texOffs(906, 97)
            .addBox(12.25F, -39.751F, 14.2836F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(894, 113)
            .addBox(11.125F, -32.751F, 14.2836F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(922, 78)
            .addBox(-13.375F, -14.876F, 18.6586F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(913, 59)
            .addBox(-12.25F, -25.751F, 19.5336F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(922, 68)
            .addBox(-13.375F, -18.751F, 19.5336F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.015F))
            .texOffs(333, -4)
            .addBox(1.0F, -21.1F, 1.26F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F))
            .texOffs(382, 13)
            .addBox(-7.0F, -21.1F, 1.26F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F))
            .texOffs(333, -4)
            .addBox(21.0F, -20.1F, 3.26F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F))
            .texOffs(333, 13)
            .addBox(-21.0F, -20.1F, 3.26F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -27.0F, 27.0F)
      );
      PartDefinition cube_r70 = lower.addOrReplaceChild(
         "cube_r70",
         CubeListBuilder.create().texOffs(362, 57).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, -13.1F, 5.26F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r71 = lower.addOrReplaceChild(
         "cube_r71",
         CubeListBuilder.create().texOffs(391, 40).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, -13.1F, 13.26F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r72 = lower.addOrReplaceChild(
         "cube_r72",
         CubeListBuilder.create().texOffs(333, -4).addBox(0.0F, -8.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-25.4F, -3.1F, 15.26F, 0.0F, 0.0F, -0.6545F)
      );
      PartDefinition cube_r73 = lower.addOrReplaceChild(
         "cube_r73",
         CubeListBuilder.create().texOffs(333, 13).addBox(0.0F, -8.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(25.4F, -3.1F, 15.26F, 0.0F, 0.0F, 0.6545F)
      );
      PartDefinition cube_r74 = lower.addOrReplaceChild(
         "cube_r74",
         CubeListBuilder.create().texOffs(333, 57).addBox(0.0F, -8.0F, -3.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, -13.1F, 21.26F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r75 = lower.addOrReplaceChild(
         "cube_r75",
         CubeListBuilder.create()
            .texOffs(939, 66)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(931, 49)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.125F, -24.176F, 22.1586F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r76 = lower.addOrReplaceChild(
         "cube_r76",
         CubeListBuilder.create()
            .texOffs(909, 69)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(922, 49)
            .addBox(-1.126F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.125F, -24.176F, 18.6586F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r77 = lower.addOrReplaceChild(
         "cube_r77",
         CubeListBuilder.create()
            .texOffs(900, 123)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(900, 56)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.375F, -38.176F, 16.9086F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r78 = lower.addOrReplaceChild(
         "cube_r78",
         CubeListBuilder.create()
            .texOffs(886, 123)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(891, 56)
            .addBox(-1.124F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.375F, -38.176F, 13.4086F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition tail = lower.addOrReplaceChild(
         "tail",
         CubeListBuilder.create()
            .texOffs(858, 151)
            .addBox(-17.5F, -1.75F, -2.76F, 35.0F, 54.0F, 34.0F, new CubeDeformation(0.0F))
            .texOffs(858, 240)
            .addBox(-24.5F, 1.0F, -0.75F, 49.0F, 46.0F, 34.0F, new CubeDeformation(0.0F))
            .texOffs(996, 92)
            .addBox(4.125F, -10.126F, 6.4086F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(985, 70)
            .addBox(5.25F, -21.001F, 7.2836F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(996, 82)
            .addBox(4.125F, -14.001F, 7.2836F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.015F))
            .texOffs(966, 103)
            .addBox(-9.875F, -24.626F, -3.2164F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(976, 111)
            .addBox(-10.375F, -15.376F, -4.9664F, 5.0F, 14.0F, 9.0F, new CubeDeformation(0.0F))
            .texOffs(953, 116)
            .addBox(-9.875F, -35.126F, -2.3414F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .texOffs(944, 122)
            .addBox(-8.75F, -46.001F, -1.4664F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(953, 106)
            .addBox(-9.875F, -39.001F, -1.4664F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(333, 13)
            .addBox(4.5F, -17.75F, 6.26F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F))
            .texOffs(333, -4)
            .addBox(-3.5F, -17.75F, 6.26F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.25F, 31.5F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r79 = tail.addOrReplaceChild(
         "cube_r79",
         CubeListBuilder.create().texOffs(333, 13).addBox(0.0F, -8.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-20.0F, -2.15F, 18.26F, 0.0F, 0.0F, -0.6545F)
      );
      PartDefinition cube_r80 = tail.addOrReplaceChild(
         "cube_r80",
         CubeListBuilder.create().texOffs(333, -4).addBox(0.0F, -8.0F, -12.0F, 0.0F, 16.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(20.0F, -2.15F, 18.26F, 0.0F, 0.0F, 0.6545F)
      );
      PartDefinition cube_r81 = tail.addOrReplaceChild(
         "cube_r81",
         CubeListBuilder.create()
            .texOffs(333, 74)
            .addBox(-8.0F, -8.0F, -7.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(362, 40)
            .addBox(0.0F, -8.0F, -7.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F))
            .texOffs(362, 74)
            .addBox(8.0F, -8.0F, -7.0F, 0.0F, 16.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.5F, -9.75F, 18.26F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r82 = tail.addOrReplaceChild(
         "cube_r82",
         CubeListBuilder.create()
            .texOffs(970, 75)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(961, 87)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.625F, -44.426F, 1.1586F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r83 = tail.addOrReplaceChild(
         "cube_r83",
         CubeListBuilder.create()
            .texOffs(939, 94)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(952, 87)
            .addBox(-1.126F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.625F, -44.426F, -2.3414F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r84 = tail.addOrReplaceChild(
         "cube_r84",
         CubeListBuilder.create()
            .texOffs(1012, 68)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(1003, 63)
            .addBox(-1.124F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(6.375F, -19.426F, 9.9086F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r85 = tail.addOrReplaceChild(
         "cube_r85",
         CubeListBuilder.create()
            .texOffs(983, 80)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(994, 63)
            .addBox(-1.125F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(6.375F, -19.426F, 6.4086F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition tail1 = tail.addOrReplaceChild(
         "tail1",
         CubeListBuilder.create()
            .texOffs(741, 193)
            .addBox(-14.0F, -2.0F, -0.76F, 28.0F, 38.0F, 30.0F, new CubeDeformation(0.0F))
            .texOffs(719, 262)
            .addBox(-17.5F, -0.25F, -1.75F, 35.0F, 33.0F, 34.0F, new CubeDeformation(0.0F))
            .texOffs(948, 46)
            .addBox(3.5F, -10.751F, 7.2836F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(944, 56)
            .addBox(2.375F, -3.751F, 7.2836F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(0.0F, 2.0F, 31.5F, 0.0436F, 0.0012F, -0.0013F)
      );
      PartDefinition cube_r86 = tail1.addOrReplaceChild(
         "cube_r86",
         CubeListBuilder.create()
            .texOffs(970, 47)
            .addBox(-2.25F, 4.75F, -1.75F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(961, 68)
            .addBox(-1.125F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.625F, -9.176F, 9.9086F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r87 = tail1.addOrReplaceChild(
         "cube_r87",
         CubeListBuilder.create()
            .texOffs(957, 40)
            .addBox(-2.25F, 4.75F, 0.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(952, 68)
            .addBox(-1.124F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.625F, -9.176F, 6.4086F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition tail2 = tail1.addOrReplaceChild(
         "tail2",
         CubeListBuilder.create().texOffs(594, 264).addBox(-16.0F, -2.0F, 0.25F, 32.0F, 30.0F, 30.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 28.75F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition tail3 = tail2.addOrReplaceChild(
         "tail3",
         CubeListBuilder.create().texOffs(626, 205).addBox(-12.5F, -2.001F, -2.75F, 25.0F, 26.0F, 32.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 30.75F, 0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail4 = tail3.addOrReplaceChild(
         "tail4",
         CubeListBuilder.create().texOffs(557, 188).addBox(-9.0F, -2.0F, -2.75F, 18.0F, 16.0F, 32.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 29.75F, 0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild(
         "tail5",
         CubeListBuilder.create().texOffs(503, 241).addBox(-9.0F, -1.0F, -2.75F, 18.0F, 10.0F, 42.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, 29.75F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create()
            .texOffs(472, 215)
            .addBox(-3.0F, -4.0F, 39.0F, 6.0F, 8.0F, 30.0F, new CubeDeformation(0.0F))
            .texOffs(446, 254)
            .addBox(-4.0F, -5.0F, -1.0F, 8.0F, 10.0F, 40.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 4.0F, 40.25F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r88 = tail6.addOrReplaceChild(
         "cube_r88",
         CubeListBuilder.create().texOffs(783, 10).addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F)),
         PartPose.offsetAndRotation(-18.3432F, 6.9645F, 29.8688F, -2.0977F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r89 = tail6.addOrReplaceChild(
         "cube_r89",
         CubeListBuilder.create().texOffs(792, 10).addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-19.3915F, 6.9219F, 29.0224F, -1.9232F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r90 = tail6.addOrReplaceChild(
         "cube_r90",
         CubeListBuilder.create().texOffs(804, 44).addBox(-1.0F, -3.5F, -1.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-17.0045F, 6.3671F, 25.4857F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r91 = tail6.addOrReplaceChild(
         "cube_r91",
         CubeListBuilder.create().texOffs(786, 29).addBox(-2.0F, -3.5F, -1.0F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-14.0646F, 5.5773F, 19.181F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r92 = tail6.addOrReplaceChild(
         "cube_r92",
         CubeListBuilder.create().texOffs(772, 28).addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.4083F, 4.4879F, 12.688F, -2.0977F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r93 = tail6.addOrReplaceChild(
         "cube_r93",
         CubeListBuilder.create().texOffs(801, 0).addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-12.7347F, 4.4907F, 10.6944F, -1.9232F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r94 = tail6.addOrReplaceChild(
         "cube_r94",
         CubeListBuilder.create().texOffs(799, 28).addBox(-2.0F, -5.5F, -2.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F)),
         PartPose.offsetAndRotation(-11.7162F, 4.8105F, 13.8492F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r95 = tail6.addOrReplaceChild(
         "cube_r95",
         CubeListBuilder.create().texOffs(785, 39).addBox(-2.0F, -5.5F, -2.5F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-7.3394F, 2.8399F, 4.4038F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r96 = tail6.addOrReplaceChild(
         "cube_r96",
         CubeListBuilder.create().texOffs(689, 38).addBox(-0.5F, -5.5F, -0.5F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.4581F, 9.6853F, 12.8581F, -1.9917F, 0.3681F, 1.4471F)
      );
      PartDefinition cube_r97 = tail6.addOrReplaceChild(
         "cube_r97",
         CubeListBuilder.create().texOffs(694, 40).addBox(-0.5F, -3.5F, -1.5F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.1734F, 6.2981F, 5.1941F, -1.9917F, 0.3681F, 1.4471F)
      );
      PartDefinition cube_r98 = tail6.addOrReplaceChild(
         "cube_r98",
         CubeListBuilder.create().texOffs(627, 40).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.7268F, 5.154F, 4.6559F, -2.2947F, 0.3197F, 1.5447F)
      );
      PartDefinition cube_r99 = tail6.addOrReplaceChild(
         "cube_r99",
         CubeListBuilder.create().texOffs(636, 37).addBox(-0.5F, -8.5F, -0.5F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-20.238F, 8.8172F, 14.9695F, -2.2947F, 0.3197F, 1.5447F)
      );
      PartDefinition cube_r100 = tail6.addOrReplaceChild(
         "cube_r100",
         CubeListBuilder.create().texOffs(743, 28).addBox(-0.5F, -12.0F, -1.5F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.7565F, 2.078F, 8.9371F, -2.3197F, 0.1731F, 1.5559F)
      );
      PartDefinition cube_r101 = tail6.addOrReplaceChild(
         "cube_r101",
         CubeListBuilder.create().texOffs(752, 33).addBox(-0.5F, -10.5F, -0.5F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-30.0321F, 5.1447F, 25.1698F, -2.3197F, 0.1731F, 1.5559F)
      );
      PartDefinition cube_r102 = tail6.addOrReplaceChild(
         "cube_r102",
         CubeListBuilder.create()
            .texOffs(681, 12)
            .mirror()
            .addBox(-0.5F, -6.5F, -0.5F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.6702F, 15.5197F, 17.2727F, -1.8345F, -0.5965F, -1.4396F)
      );
      PartDefinition cube_r103 = tail6.addOrReplaceChild(
         "cube_r103",
         CubeListBuilder.create()
            .texOffs(672, 11)
            .mirror()
            .addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.3272F, 8.3724F, 7.289F, -1.8345F, -0.5965F, -1.4396F)
      );
      PartDefinition cube_r104 = tail6.addOrReplaceChild(
         "cube_r104",
         CubeListBuilder.create()
            .texOffs(617, 32)
            .addBox(-7.0F, 0.001F, -1.0F, 14.0F, 5.0F, 24.0F, new CubeDeformation(0.01F))
            .texOffs(673, 11)
            .addBox(-5.0F, 1.0F, 23.0F, 10.0F, 4.0F, 22.0F, new CubeDeformation(0.01F))
            .texOffs(670, 41)
            .addBox(-2.0F, 1.0F, 68.0F, 4.0F, 4.0F, 10.0F, new CubeDeformation(0.01F))
            .texOffs(694, 45)
            .addBox(-1.0F, 2.0F, 78.0F, 2.0F, 2.0F, 11.0F, new CubeDeformation(0.01F))
            .texOffs(636, 4)
            .addBox(-3.0F, 1.0F, 45.0F, 6.0F, 4.0F, 23.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.1601F, 0.1F, 0.0F, -0.1309F, 0.0F, 0.0F)
      );
      PartDefinition cube_r105 = tail6.addOrReplaceChild(
         "cube_r105",
         CubeListBuilder.create().texOffs(681, 12).addBox(-0.5F, -6.5F, -0.5F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.6702F, 15.5197F, 17.2727F, -1.8345F, 0.5965F, 1.4396F)
      );
      PartDefinition cube_r106 = tail6.addOrReplaceChild(
         "cube_r106",
         CubeListBuilder.create().texOffs(672, 11).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.3272F, 8.3724F, 7.289F, -1.8345F, 0.5965F, 1.4396F)
      );
      PartDefinition cube_r107 = tail6.addOrReplaceChild(
         "cube_r107",
         CubeListBuilder.create()
            .texOffs(801, 0)
            .mirror()
            .addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(12.7347F, 4.4907F, 10.6944F, -1.9232F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r108 = tail6.addOrReplaceChild(
         "cube_r108",
         CubeListBuilder.create()
            .texOffs(792, 10)
            .mirror()
            .addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(19.3915F, 6.9219F, 29.0224F, -1.9232F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r109 = tail6.addOrReplaceChild(
         "cube_r109",
         CubeListBuilder.create()
            .texOffs(786, 29)
            .mirror()
            .addBox(-2.0F, -3.5F, -1.0F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0646F, 5.5773F, 19.181F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r110 = tail6.addOrReplaceChild(
         "cube_r110",
         CubeListBuilder.create()
            .texOffs(804, 44)
            .mirror()
            .addBox(-1.0F, -3.5F, -1.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(17.0045F, 6.3671F, 25.4857F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r111 = tail6.addOrReplaceChild(
         "cube_r111",
         CubeListBuilder.create()
            .texOffs(799, 28)
            .mirror()
            .addBox(-2.0F, -5.5F, -2.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .mirror(false),
         PartPose.offsetAndRotation(11.7162F, 4.8105F, 13.8492F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r112 = tail6.addOrReplaceChild(
         "cube_r112",
         CubeListBuilder.create()
            .texOffs(785, 39)
            .mirror()
            .addBox(-2.0F, -5.5F, -2.5F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(7.3394F, 2.8399F, 4.4038F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r113 = tail6.addOrReplaceChild(
         "cube_r113",
         CubeListBuilder.create()
            .texOffs(772, 28)
            .mirror()
            .addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.4083F, 4.4879F, 12.688F, -2.0977F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r114 = tail6.addOrReplaceChild(
         "cube_r114",
         CubeListBuilder.create()
            .texOffs(783, 10)
            .mirror()
            .addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F))
            .mirror(false),
         PartPose.offsetAndRotation(18.3432F, 6.9645F, 29.8688F, -2.0977F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r115 = tail6.addOrReplaceChild(
         "cube_r115",
         CubeListBuilder.create()
            .texOffs(743, 28)
            .mirror()
            .addBox(-0.5F, -12.0F, -1.5F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.7565F, 2.078F, 8.9371F, -2.3197F, -0.1731F, -1.5559F)
      );
      PartDefinition cube_r116 = tail6.addOrReplaceChild(
         "cube_r116",
         CubeListBuilder.create()
            .texOffs(636, 37)
            .mirror()
            .addBox(-0.5F, -8.5F, -0.5F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(20.238F, 8.8172F, 14.9695F, -2.2947F, -0.3197F, -1.5447F)
      );
      PartDefinition cube_r117 = tail6.addOrReplaceChild(
         "cube_r117",
         CubeListBuilder.create()
            .texOffs(694, 40)
            .mirror()
            .addBox(-0.5F, -3.5F, -1.5F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.1734F, 6.2981F, 5.1941F, -1.9917F, -0.3681F, -1.4471F)
      );
      PartDefinition cube_r118 = tail6.addOrReplaceChild(
         "cube_r118",
         CubeListBuilder.create()
            .texOffs(752, 33)
            .mirror()
            .addBox(-0.5F, -10.5F, -0.5F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.0321F, 5.1447F, 25.1698F, -2.3197F, -0.1731F, -1.5559F)
      );
      PartDefinition cube_r119 = tail6.addOrReplaceChild(
         "cube_r119",
         CubeListBuilder.create()
            .texOffs(627, 40)
            .mirror()
            .addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.7268F, 5.154F, 4.6559F, -2.2947F, -0.3197F, -1.5447F)
      );
      PartDefinition cube_r120 = tail6.addOrReplaceChild(
         "cube_r120",
         CubeListBuilder.create()
            .texOffs(689, 38)
            .mirror()
            .addBox(-0.5F, -5.5F, -0.5F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.4581F, 9.6853F, 12.8581F, -1.9917F, -0.3681F, -1.4471F)
      );
      PartDefinition cube_r121 = tail6.addOrReplaceChild(
         "cube_r121",
         CubeListBuilder.create()
            .texOffs(716, 8)
            .mirror()
            .addBox(-0.5F, -10.5F, -1.5F, 1.0F, 21.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.1528F, 9.0172F, 12.1219F, 1.5708F, -2.7489F, 1.5708F)
      );
      PartDefinition cube_r122 = tail6.addOrReplaceChild(
         "cube_r122",
         CubeListBuilder.create()
            .texOffs(630, 12)
            .addBox(5.0F, 2.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(557, 7)
            .addBox(5.0F, 1.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(559, 32)
            .addBox(5.0F, 0.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.8399F, 0.1F, 0.0F, -0.1314F, -0.0865F, 0.0114F)
      );
      PartDefinition cube_r123 = tail6.addOrReplaceChild(
         "cube_r123",
         CubeListBuilder.create()
            .texOffs(709, 47)
            .addBox(-7.0F, 2.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(683, 7)
            .addBox(-7.0F, 1.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(743, 32)
            .addBox(-7.0F, 0.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.1601F, 0.1F, 0.0F, -0.1314F, 0.0865F, -0.0114F)
      );
      PartDefinition cube_r124 = tail6.addOrReplaceChild(
         "cube_r124",
         CubeListBuilder.create().texOffs(725, 10).addBox(-0.5F, -10.5F, -0.5F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.1524F, 17.0535F, 31.5234F, -1.5708F, 0.3927F, 1.5708F)
      );
      PartDefinition cube_r125 = tail6.addOrReplaceChild(
         "cube_r125",
         CubeListBuilder.create()
            .texOffs(681, 12)
            .addBox(-17.0949F, 12.0782F, -0.166F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(672, 11)
            .addBox(-17.0949F, 25.0782F, -1.166F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -1.8345F, -0.5965F, 1.702F)
      );
      PartDefinition cube_r126 = tail6.addOrReplaceChild(
         "cube_r126",
         CubeListBuilder.create()
            .texOffs(689, 38)
            .addBox(-8.3025F, 20.3936F, 9.4407F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(694, 40)
            .addBox(-8.3025F, 31.3936F, 8.4407F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -1.9917F, -0.3681F, 1.6945F)
      );
      PartDefinition cube_r127 = tail6.addOrReplaceChild(
         "cube_r127",
         CubeListBuilder.create()
            .texOffs(783, 10)
            .addBox(-0.9375F, -21.8673F, -2.8543F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F))
            .texOffs(772, 28)
            .addBox(-2.0625F, -6.3673F, -2.8543F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0625F, -5.1022F, 17.0331F, -2.0977F, -0.1186F, 1.6264F)
      );
      PartDefinition cube_r128 = tail6.addOrReplaceChild(
         "cube_r128",
         CubeListBuilder.create()
            .texOffs(792, 10)
            .addBox(-0.9375F, -21.539F, 0.8562F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(801, 0)
            .addBox(-2.0625F, -6.389F, 0.8562F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0625F, -5.1022F, 17.0331F, -1.9232F, -0.1186F, 1.6264F)
      );
      PartDefinition cube_r129 = tail6.addOrReplaceChild(
         "cube_r129",
         CubeListBuilder.create()
            .texOffs(804, 44)
            .addBox(-0.9375F, -12.8988F, -0.9995F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(786, 29)
            .addBox(-2.0625F, -5.8988F, -0.9995F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(785, 39)
            .addBox(-2.0625F, 8.4762F, -2.3495F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(799, 28)
            .addBox(-2.0625F, -2.0238F, -1.8745F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F)),
         PartPose.offsetAndRotation(-13.0625F, -5.1022F, 17.0331F, -2.0104F, -0.1186F, 1.6264F)
      );
      PartDefinition cube_r130 = tail6.addOrReplaceChild(
         "cube_r130",
         CubeListBuilder.create()
            .texOffs(627, 40)
            .addBox(-5.0952F, 22.6633F, 22.3857F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(636, 37)
            .addBox(-5.0952F, 5.6633F, 23.3857F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -2.2947F, -0.3197F, 1.5969F)
      );
      PartDefinition cube_r131 = tail6.addOrReplaceChild(
         "cube_r131",
         CubeListBuilder.create()
            .texOffs(743, 28)
            .addBox(4.2378F, 10.7947F, 23.7567F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(752, 33)
            .addBox(4.2378F, -10.2053F, 24.7567F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -2.3197F, -0.1731F, 1.5857F)
      );
      PartDefinition cube_r132 = tail6.addOrReplaceChild(
         "cube_r132",
         CubeListBuilder.create()
            .texOffs(801, 0)
            .mirror()
            .addBox(-1.9375F, -6.389F, 0.8562F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(792, 10)
            .mirror()
            .addBox(-1.0625F, -21.539F, 0.8562F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0625F, -5.1022F, 17.0331F, -1.9232F, 0.1186F, -1.6264F)
      );
      PartDefinition cube_r133 = tail6.addOrReplaceChild(
         "cube_r133",
         CubeListBuilder.create()
            .texOffs(786, 29)
            .mirror()
            .addBox(-1.9375F, -5.8988F, -0.9995F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(804, 44)
            .mirror()
            .addBox(-1.0625F, -12.8988F, -0.9995F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(799, 28)
            .mirror()
            .addBox(-1.9375F, -2.0238F, -1.8745F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .mirror(false)
            .texOffs(785, 39)
            .mirror()
            .addBox(-1.9375F, 8.4762F, -2.3495F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0625F, -5.1022F, 17.0331F, -2.0104F, 0.1186F, -1.6264F)
      );
      PartDefinition cube_r134 = tail6.addOrReplaceChild(
         "cube_r134",
         CubeListBuilder.create()
            .texOffs(772, 28)
            .mirror()
            .addBox(-1.9375F, -6.3673F, -2.8543F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(783, 10)
            .mirror()
            .addBox(-1.0625F, -21.8673F, -2.8543F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0625F, -5.1022F, 17.0331F, -2.0977F, 0.1186F, -1.6264F)
      );
      PartDefinition cube_r135 = tail6.addOrReplaceChild(
         "cube_r135",
         CubeListBuilder.create()
            .texOffs(354, 230)
            .mirror()
            .addBox(-3.0F, -4.0F, 36.0F, 6.0F, 8.0F, 32.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(394, 234)
            .mirror()
            .addBox(-4.0F, -4.999F, -1.0F, 8.0F, 10.0F, 37.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, 0.0F, 0.0F, 0.0F, 0.4363F, 0.0F)
      );
      PartDefinition cube_r136 = tail6.addOrReplaceChild(
         "cube_r136",
         CubeListBuilder.create()
            .texOffs(743, 28)
            .mirror()
            .addBox(-5.2378F, 10.7947F, 23.7567F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(752, 33)
            .mirror()
            .addBox(-5.2378F, -10.2053F, 24.7567F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -2.3197F, 0.1731F, -1.5857F)
      );
      PartDefinition cube_r137 = tail6.addOrReplaceChild(
         "cube_r137",
         CubeListBuilder.create()
            .texOffs(636, 37)
            .mirror()
            .addBox(4.0952F, 5.6633F, 23.3857F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(627, 40)
            .mirror()
            .addBox(4.0952F, 22.6633F, 22.3857F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -2.2947F, 0.3197F, -1.5969F)
      );
      PartDefinition cube_r138 = tail6.addOrReplaceChild(
         "cube_r138",
         CubeListBuilder.create()
            .texOffs(694, 40)
            .mirror()
            .addBox(7.3025F, 31.3936F, 8.4407F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(689, 38)
            .mirror()
            .addBox(7.3025F, 20.3936F, 9.4407F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -1.9917F, 0.3681F, -1.6945F)
      );
      PartDefinition cube_r139 = tail6.addOrReplaceChild(
         "cube_r139",
         CubeListBuilder.create()
            .texOffs(672, 11)
            .mirror()
            .addBox(16.0949F, 25.0782F, -1.166F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(681, 12)
            .mirror()
            .addBox(16.0949F, 12.0782F, -0.166F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -1.8345F, 0.5965F, -1.702F)
      );
      PartDefinition cube_r140 = tail6.addOrReplaceChild(
         "cube_r140",
         CubeListBuilder.create()
            .texOffs(716, 8)
            .mirror()
            .addBox(7.4919F, 17.9944F, -13.2737F, 1.0F, 21.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6209F, -12.4379F, 41.5057F, -1.5708F, 0.3927F, -1.5708F)
      );
      PartDefinition cube_r141 = tail6.addOrReplaceChild(
         "cube_r141",
         CubeListBuilder.create()
            .texOffs(415, 174)
            .mirror()
            .addBox(-4.0F, -2.0F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.384F, 0.0F)
      );
      PartDefinition cube_r142 = tail6.addOrReplaceChild(
         "cube_r142",
         CubeListBuilder.create()
            .texOffs(398, 174)
            .mirror()
            .addBox(-4.0F, -1.999F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.2356F, 0.0F)
      );
      PartDefinition cube_r143 = tail6.addOrReplaceChild(
         "cube_r143",
         CubeListBuilder.create()
            .texOffs(381, 174)
            .mirror()
            .addBox(-4.0F, -2.001F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0873F, 0.0F)
      );
      PartDefinition cube_r144 = tail6.addOrReplaceChild(
         "cube_r144",
         CubeListBuilder.create()
            .texOffs(630, 12)
            .addBox(5.0F, -4.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(557, 7)
            .addBox(5.0F, -5.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(559, 32)
            .addBox(5.0F, -5.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.8399F, 0.0F, 0.0F, 0.1314F, -0.0865F, -0.0114F)
      );
      PartDefinition cube_r145 = tail6.addOrReplaceChild(
         "cube_r145",
         CubeListBuilder.create()
            .texOffs(709, 47)
            .addBox(-7.0F, -4.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(683, 7)
            .addBox(-7.0F, -5.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(743, 32)
            .addBox(-7.0F, -5.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.1601F, 0.0F, 0.0F, 0.1314F, 0.0865F, 0.0114F)
      );
      PartDefinition cube_r146 = tail6.addOrReplaceChild(
         "cube_r146",
         CubeListBuilder.create()
            .texOffs(617, 32)
            .addBox(-7.0F, -5.001F, -1.0F, 14.0F, 5.0F, 24.0F, new CubeDeformation(0.01F))
            .texOffs(673, 11)
            .addBox(-5.0F, -5.0F, 23.0F, 10.0F, 4.0F, 22.0F, new CubeDeformation(0.01F))
            .texOffs(670, 41)
            .addBox(-2.0F, -5.0F, 68.0F, 4.0F, 4.0F, 10.0F, new CubeDeformation(0.01F))
            .texOffs(694, 45)
            .addBox(-1.0F, -4.0F, 78.0F, 2.0F, 2.0F, 11.0F, new CubeDeformation(0.01F))
            .texOffs(636, 4)
            .addBox(-3.0F, -5.0F, 45.0F, 6.0F, 4.0F, 23.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.1601F, 0.0F, 0.0F, 0.1309F, 0.0F, 0.0F)
      );
      PartDefinition cube_r147 = tail6.addOrReplaceChild(
         "cube_r147",
         CubeListBuilder.create()
            .texOffs(354, 230)
            .addBox(-3.0F, -4.0F, 36.0F, 6.0F, 8.0F, 32.0F, new CubeDeformation(0.0F))
            .texOffs(394, 234)
            .addBox(-4.0F, -4.999F, -1.0F, 8.0F, 10.0F, 37.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, 0.0F, 0.0F, 0.0F, -0.4363F, 0.0F)
      );
      PartDefinition cube_r148 = tail6.addOrReplaceChild(
         "cube_r148",
         CubeListBuilder.create().texOffs(725, 10).addBox(-8.4919F, -3.0056F, -12.2737F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.926F, -12.4379F, 41.5057F, -1.5708F, -0.3927F, 1.5708F)
      );
      PartDefinition cube_r149 = tail6.addOrReplaceChild(
         "cube_r149",
         CubeListBuilder.create().texOffs(415, 174).addBox(-4.0F, -2.0F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, -0.384F, 0.0F)
      );
      PartDefinition cube_r150 = tail6.addOrReplaceChild(
         "cube_r150",
         CubeListBuilder.create().texOffs(398, 174).addBox(-4.0F, -1.999F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, -0.2356F, 0.0F)
      );
      PartDefinition cube_r151 = tail6.addOrReplaceChild(
         "cube_r151",
         CubeListBuilder.create().texOffs(381, 174).addBox(-4.0F, -2.001F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, -0.0873F, 0.0F)
      );
      PartDefinition tail6_anchor = tail6.addOrReplaceChild("tail6_anchor", CubeListBuilder.create(), PartPose.offset(-0.0183F, -1.6025F, 32.1003F));
      PartDefinition tail5_anchor = tail5.addOrReplaceChild("tail5_anchor", CubeListBuilder.create(), PartPose.offset(-0.0194F, 3.2104F, 18.1575F));
      PartDefinition tail4_anchor = tail4.addOrReplaceChild("tail4_anchor", CubeListBuilder.create(), PartPose.offset(-0.0229F, 6.1037F, 14.9246F));
      PartDefinition tail3_anchor = tail3.addOrReplaceChild("tail3_anchor", CubeListBuilder.create(), PartPose.offset(-0.0301F, 10.5445F, 15.0603F));
      PartDefinition tail2_anchor = tail2.addOrReplaceChild("tail2_anchor", CubeListBuilder.create(), PartPose.offset(-0.0333F, 11.8301F, 15.9388F));
      PartDefinition tail1_anchor = tail1.addOrReplaceChild("tail1_anchor", CubeListBuilder.create(), PartPose.offset(-0.0406F, 15.4652F, 17.4592F));
      PartDefinition tail_anchor = tail.addOrReplaceChild("tail_anchor", CubeListBuilder.create(), PartPose.offset(0.0F, 25.199F, 15.5567F));
      return LayerDefinition.create(meshdefinition, 1024, 1024);
   }

   protected void animate(AnimationState pState, AnimationDefinition pDefinition, float pAgeInTicks, float pSpeed) {
      super.animate(pState, pDefinition, pAgeInTicks, pSpeed);
      if (pState.isStarted() && this.frameAnimBit < 64) {
         this.frameAnimHash = this.frameAnimHash | 1L << this.frameAnimBit;
      }

      this.frameAnimBit++;
   }

   public void setupAnim(LeivekilthEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.frameAnimHash = 0L;
      this.frameAnimBit = 0;
      float partialTicks = ageInTicks - (float)entity.tickCount;
      float interpolatedHeadYaw = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.getYHeadRot());
      float interpolatedPitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
      float interpolatedBodyYaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
      LeivekilthAnimationState animState = entity.getAnimationState();
      this.root().getAllParts().forEach(ModelPart::resetPose);
      int historyIndex = animState.getAndIncrementHistoryIndex();
      animState.getBodyPositionHistory()[historyIndex] = entity.getPosition(partialTicks);
      animState.getBodyHeadYawHistory()[historyIndex] = interpolatedHeadYaw;
      animState.getBodyPitchHistory()[historyIndex] = interpolatedPitch;
      animState.getBodyBodyYawHistory()[historyIndex] = interpolatedBodyYaw;
      boolean isCut = !entity.isTailCut();
      this.tail6.visible = isCut;
      this.tail5.visible = isCut;
      boolean isRightUpperIceBroken = !entity.isRightUpperIceBroken();
      this.right_upper_ice1.visible = isRightUpperIceBroken;
      this.right_upper_ice2.visible = isRightUpperIceBroken;
      boolean isRightLowerIceBroken = !entity.isRightLowerIceBroken();
      this.right_lower_ice.visible = isRightLowerIceBroken;
      boolean isLeftUpperIceBroken = !entity.isLeftUpperIceBroken();
      this.left_upper_ice1.visible = isLeftUpperIceBroken;
      this.left_upper_ice2.visible = isLeftUpperIceBroken;
      boolean isLeftLowerIceBroken = !entity.isLeftLowerIceBroken();
      this.left_lower_ice.visible = isLeftLowerIceBroken;
      boolean isHeadIceBroken = !entity.isHeadIceBroken();
      this.head_ice.visible = isHeadIceBroken;
      if (!entity.isInWater()) {
         this.animateWalk(LeivekilthModelAnimations.walk, limbSwing, limbSwingAmount, 1.0F, 5.0F);
      } else {
         this.animateWalk(LeivekilthModelAnimations.swim, limbSwing, limbSwingAmount, 0.5F, 5.0F);
      }

      this.animate(entity.landMembraneScale, LeivekilthModelAnimations.land_membrane_scale, ageInTicks, 1.0F);
      this.animate(entity.rightSlamAnimation, LeivekilthModelAnimations.right_slam, ageInTicks, 1.0F);
      this.animate(entity.headStabAnimation, LeivekilthModelAnimations.head_stab, ageInTicks, 1.0F);
      this.animate(entity.turnLeftAnimation, LeivekilthModelAnimations.turn_left, ageInTicks, 1.0F);
      this.animate(entity.turnRightAnimation, LeivekilthModelAnimations.turn_right, ageInTicks, 1.0F);
      this.animate(entity.bellySlamAnimation, LeivekilthModelAnimations.belly_slam, ageInTicks, 1.0F);
      this.animate(entity.tailswipeAnimation, LeivekilthModelAnimations.tailswipe, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopEndAnimation, LeivekilthModelAnimations.belly_flop_end, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopStartAnimation, LeivekilthModelAnimations.belly_flop_start, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopSecondAnimation, LeivekilthModelAnimations.belly_flop_second, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopTurnAnimation, LeivekilthModelAnimations.belly_flop_turn, ageInTicks, 1.0F);
      this.animate(entity.turnSlamLeftAnimation, LeivekilthModelAnimations.turn_slam_left, ageInTicks, 1.0F);
      this.animate(entity.turnSlamRightAnimation, LeivekilthModelAnimations.turn_slam_right, ageInTicks, 1.0F);
      this.animate(entity.breathSpinAnimation, LeivekilthModelAnimations.breath_spin, ageInTicks, 1.0F);
      this.animate(entity.breathForwardAnimation, LeivekilthModelAnimations.breath_forward, ageInTicks, 1.0F);
      this.animate(entity.enrageAnimation, LeivekilthModelAnimations.enrage, ageInTicks, 1.0F);
      this.animate(entity.aerialAnimation, LeivekilthModelAnimations.aerial, ageInTicks, 1.0F);
      this.animate(entity.airTailswipeAnimation, LeivekilthModelAnimations.air_tailswipe, ageInTicks, 1.0F);
      this.animate(entity.airBombardTurnRightAnimation, LeivekilthModelAnimations.air_bombard_turn_right, ageInTicks, 1.0F);
      this.animate(entity.airBombardTurnLeftAnimation, LeivekilthModelAnimations.air_bombard_turn_left, ageInTicks, 1.0F);
      this.animate(entity.airBombardTurnRightEndAnimation, LeivekilthModelAnimations.air_bombard_turn_right_end, ageInTicks, 1.0F);
      this.animate(entity.airBombardTurnLeftEndAnimation, LeivekilthModelAnimations.air_bombard_turn_left_end, ageInTicks, 1.0F);
      this.animate(entity.airBombardGlideAnimation, LeivekilthModelAnimations.air_bombard_glide, ageInTicks, 1.0F);
      this.animate(entity.airBombardStartAnimation, LeivekilthModelAnimations.air_bombard_start_glide, ageInTicks, 1.0F);
      this.animate(entity.airBombardStopAnimation, LeivekilthModelAnimations.air_bombard_stop, ageInTicks, 1.0F);
      this.animate(entity.airBreathAnimation, LeivekilthModelAnimations.air_breath, ageInTicks, 1.0F);
      this.animate(entity.supercoolDetonationAnimation, LeivekilthModelAnimations.supercool_detonation, ageInTicks, 1.0F);
      this.animate(entity.groundTailCutAnimation, LeivekilthModelAnimations.ground_tail_cut, ageInTicks, 1.0F);
      this.animate(entity.groundStaggerAnimation, LeivekilthModelAnimations.ground_stagger, ageInTicks, 1.0F);
      this.animate(entity.groundToppleAnimation, LeivekilthModelAnimations.ground_topple, ageInTicks, 0.8F);
      this.animate(entity.groundWingBreakRightAnimation, LeivekilthModelAnimations.ground_wing_break_right, ageInTicks, 1.0F);
      this.animate(entity.groundWingBreakLeftAnimation, LeivekilthModelAnimations.ground_wing_break_left, ageInTicks, 1.0F);
      this.animate(entity.airStaggerAnimation, LeivekilthModelAnimations.air_stagger, ageInTicks, 1.0F);
      this.animate(entity.airWingBreakLeftAnimation, LeivekilthModelAnimations.air_wing_break_left, ageInTicks, 1.0F);
      this.animate(entity.airWingBreakRightAnimation, LeivekilthModelAnimations.air_wing_break_right, ageInTicks, 1.0F);
      this.animate(entity.airTailCutStartAnimation, LeivekilthModelAnimations.air_tail_cut_start, ageInTicks, 1.0F);
      this.animate(entity.airTailCutFallAnimation, LeivekilthModelAnimations.air_tail_cut_fall, ageInTicks, 1.0F);
      this.animate(entity.airTailCutCrashAnimation, LeivekilthModelAnimations.air_tail_cut_crash, ageInTicks, 1.0F);
      this.animate(entity.airToppleStartAnimation, LeivekilthModelAnimations.air_topple_start, ageInTicks, 1.0F);
      this.animate(entity.airToppleFallAnimation, LeivekilthModelAnimations.air_topple_fall, ageInTicks, 1.0F);
      this.animate(entity.airToppleCrashAnimation, LeivekilthModelAnimations.air_topple_crash, ageInTicks, 0.8F);
      this.animate(entity.swimIdle, LeivekilthModelAnimations.swim_idle, ageInTicks, 1.0F);
      this.animate(entity.deathAnimation, LeivekilthModelAnimations.death, ageInTicks, 1.0F);
      this.animate(entity.rightBreathAnimation, LeivekilthModelAnimations.right_breath, ageInTicks, 1.0F);
      this.animate(entity.leftBreathAnimation, LeivekilthModelAnimations.left_breath, ageInTicks, 1.0F);
      this.animate(entity.roarAnimation, LeivekilthModelAnimations.roar, ageInTicks, 1.0F);
      this.animate(entity.biteAnimation, LeivekilthModelAnimations.bite, ageInTicks, 1.0F);
      this.animate(entity.biteLeftAnimation, LeivekilthModelAnimations.bite_right, ageInTicks, 1.0F);
      this.animate(entity.biteRightAnimation, LeivekilthModelAnimations.bite_left, ageInTicks, 1.0F);
      this.animate(entity.turnLeftEndAnimation, LeivekilthModelAnimations.turn_left_end, ageInTicks, 1.0F);
      this.animate(entity.turnRightEndAnimation, LeivekilthModelAnimations.turn_right_end, ageInTicks, 1.0F);
      this.animate(entity.swipeLeftAnimation, LeivekilthModelAnimations.left_swipe, ageInTicks, 1.0F);
      this.animate(entity.swipeRightAnimation, LeivekilthModelAnimations.right_swipe, ageInTicks, 1.0F);
      this.animate(entity.pressureBreathFrontAnimation, LeivekilthModelAnimations.pressure_breath_front, ageInTicks, 1.0F);
      this.animate(entity.pressureBreathRightAnimation, LeivekilthModelAnimations.pressure_breath_right, ageInTicks, 1.0F);
      this.animate(entity.pressureBreathLeftAnimation, LeivekilthModelAnimations.pressure_breath_left, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopMegaTurnAnimation, LeivekilthModelAnimations.belly_flop_mega_turn, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopMegaLeapAnimation, LeivekilthModelAnimations.belly_flop_mega_leap, ageInTicks, 1.0F);
      this.animate(entity.bellyFlopMegaCrashAnimation, LeivekilthModelAnimations.belly_flop_mega_crash, ageInTicks, 1.0F);
      Map<ModelPart, BoneTransform> currentState = new HashMap<>();
      this.root().getAllParts().forEach(part -> currentState.put(part, BoneTransform.from(part)));
      AnimationBlender blender = animState.getGlobalBlender();
      boolean usesGimbalWorkaround = entity.enrageAnimation.isStarted() || entity.supercoolDetonationAnimation.isStarted();
      float blendDuration = !usesGimbalWorkaround && !animState.usedGimbalWorkaroundLastFrame() ? 5.0F : 0.0F;
      blender.detectTransition(currentState, blendDuration, ageInTicks, this.frameAnimHash);
      animState.setUsedGimbalWorkaroundLastFrame(usesGimbalWorkaround);
      blender.applyBlending(currentState, ageInTicks);
      this.applyProceduralUpperBodyRotation(entity, ageInTicks);
      this.applyProceduralTailRotation(entity, ageInTicks);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.Leivekilth.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.Leivekilth;
   }

   private void applyHeadRotation(LeivekilthEntity entity, float pNetHeadYaw, float pHeadPitch, float pAgeInTicks) {
      pNetHeadYaw = Mth.clamp(pNetHeadYaw, -30.0F, 30.0F);
      pHeadPitch = Mth.clamp(pHeadPitch, -25.0F, 45.0F);
      if (!entity.isAerial()) {
         this.neck.yRot = pNetHeadYaw * (float) (Math.PI / 180.0);
         this.neck.xRot = pHeadPitch * (float) (Math.PI / 180.0);
      }
   }

   private void applyProceduralTailRotation(LeivekilthEntity entity, float ageInTicks) {
      float partialTick = ageInTicks - (float)entity.tickCount;
      ModelPart[] tailParts = new ModelPart[]{this.tail, this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6};

      for (int i = 0; i < tailParts.length; i++) {
         float rotRad = entity.tailRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
         tailParts[i].yRot += rotRad;
         float tiltFactor = (float)(i + 1) * 0.05F;
         tailParts[i].xRot = tailParts[i].xRot + Math.abs(rotRad) * tiltFactor;
         tailParts[i].zRot += rotRad * 0.2F;
      }
   }

   private void applyProceduralUpperBodyRotation(LeivekilthEntity entity, float ageInTicks) {
      float partialTick = ageInTicks - (float)entity.tickCount;
      ModelPart[] parts = new ModelPart[]{this.upper_neck, this.neck, this.head};

      for (int i = 0; i < parts.length; i++) {
         parts[i].yRot = parts[i].yRot + entity.upperBodyRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
      }
   }

   public Optional<ModelPart> getAnyDescendantWithName(String name) {
      return this.partCache.computeIfAbsent(name, x$0 -> super.getAnyDescendantWithName(x$0));
   }
}
