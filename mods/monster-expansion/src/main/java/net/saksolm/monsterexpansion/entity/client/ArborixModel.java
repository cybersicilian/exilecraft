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
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.animations.ArborixAnimationState;
import net.saksolm.monsterexpansion.entity.animations.ArborixModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.BoneTransform;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class ArborixModel<T extends ArborixEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "arborixmodel"), "main");
   private long frameAnimHash = 0L;
   private int frameAnimBit = 0;
   protected final ModelPart root;
   protected final ModelPart body;
   protected final ModelPart torso;
   protected final ModelPart stomach;
   protected final ModelPart hip;
   protected final ModelPart tail1;
   protected final ModelPart tail2;
   protected final ModelPart tail3;
   protected final ModelPart tail4;
   protected final ModelPart tail5;
   protected final ModelPart tail5_feather_short;
   protected final ModelPart tail5_feather_long;
   protected final ModelPart tail6;
   protected final ModelPart tail6_feather_short;
   protected final ModelPart tail6_feather_long;
   protected final ModelPart tail7;
   protected final ModelPart tail7_feather_short;
   protected final ModelPart tail7_feather_long;
   protected final ModelPart left_leg;
   protected final ModelPart left_leg_feathers;
   protected final ModelPart left_knee;
   protected final ModelPart left_knee_feathers;
   protected final ModelPart left_ankle;
   protected final ModelPart left_ankle_feathers;
   protected final ModelPart left_foot;
   protected final ModelPart left_toe_1;
   protected final ModelPart left_toe_2;
   protected final ModelPart left_toe_3;
   protected final ModelPart right_leg;
   protected final ModelPart right_leg_feathers;
   protected final ModelPart right_knee;
   protected final ModelPart right_knee_feathers;
   protected final ModelPart right_ankle;
   protected final ModelPart right_ankle_feathers;
   protected final ModelPart right_foot;
   protected final ModelPart right_toe_1;
   protected final ModelPart right_toe_2;
   protected final ModelPart right_toe_3;
   protected final ModelPart chest;
   protected final ModelPart left_arm;
   protected final ModelPart left_arm_feathers_long;
   protected final ModelPart left_forearm;
   protected final ModelPart left_forearm_feathers_long;
   protected final ModelPart left_hand;
   protected final ModelPart left_finger_1;
   protected final ModelPart left_finger_2;
   protected final ModelPart left_finger_3;
   protected final ModelPart left_hand_feathers_long;
   protected final ModelPart left_hand_feathers_short;
   protected final ModelPart left_forearm_feathers_short;
   protected final ModelPart left_arm_feathers_short;
   protected final ModelPart right_arm;
   protected final ModelPart right_arm_feathers_long;
   protected final ModelPart right_forearm;
   protected final ModelPart right_forearm_feathers_long;
   protected final ModelPart right_hand;
   protected final ModelPart right_finger_1;
   protected final ModelPart right_finger_2;
   protected final ModelPart right_finger_3;
   protected final ModelPart right_hand_feathers_long;
   protected final ModelPart right_hand_feathers_short;
   protected final ModelPart right_forearm_feathers_short;
   protected final ModelPart right_arm_feathers_short;
   protected final ModelPart neck1;
   protected final ModelPart neck2;
   protected final ModelPart head;
   protected final ModelPart jaw;
   protected final ModelPart tongue;
   protected final ModelPart left_eyeball;
   protected final ModelPart left_eyelid;
   protected final ModelPart right_eyelid;
   protected final ModelPart right_eyeball;
   private final Map<String, Optional<ModelPart>> partCache = new HashMap<>();

   public ArborixModel(ModelPart root) {
      this.root = root.getChild("root");
      this.body = this.root.getChild("body");
      this.torso = this.body.getChild("torso");
      this.stomach = this.torso.getChild("stomach");
      this.hip = this.stomach.getChild("hip");
      this.tail1 = this.hip.getChild("tail1");
      this.tail2 = this.tail1.getChild("tail2");
      this.tail3 = this.tail2.getChild("tail3");
      this.tail4 = this.tail3.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail5_feather_short = this.tail5.getChild("tail5_feather_short");
      this.tail5_feather_long = this.tail5.getChild("tail5_feather_long");
      this.tail6 = this.tail5.getChild("tail6");
      this.tail6_feather_short = this.tail6.getChild("tail6_feather_short");
      this.tail6_feather_long = this.tail6.getChild("tail6_feather_long");
      this.tail7 = this.tail6.getChild("tail7");
      this.tail7_feather_short = this.tail7.getChild("tail7_feather_short");
      this.tail7_feather_long = this.tail7.getChild("tail7_feather_long");
      this.left_leg = this.hip.getChild("left_leg");
      this.left_leg_feathers = this.left_leg.getChild("left_leg_feathers");
      this.left_knee = this.left_leg.getChild("left_knee");
      this.left_knee_feathers = this.left_knee.getChild("left_knee_feathers");
      this.left_ankle = this.left_knee.getChild("left_ankle");
      this.left_ankle_feathers = this.left_ankle.getChild("left_ankle_feathers");
      this.left_foot = this.left_ankle.getChild("left_foot");
      this.left_toe_1 = this.left_foot.getChild("left_toe_1");
      this.left_toe_2 = this.left_foot.getChild("left_toe_2");
      this.left_toe_3 = this.left_foot.getChild("left_toe_3");
      this.right_leg = this.hip.getChild("right_leg");
      this.right_leg_feathers = this.right_leg.getChild("right_leg_feathers");
      this.right_knee = this.right_leg.getChild("right_knee");
      this.right_knee_feathers = this.right_knee.getChild("right_knee_feathers");
      this.right_ankle = this.right_knee.getChild("right_ankle");
      this.right_ankle_feathers = this.right_ankle.getChild("right_ankle_feathers");
      this.right_foot = this.right_ankle.getChild("right_foot");
      this.right_toe_1 = this.right_foot.getChild("right_toe_1");
      this.right_toe_2 = this.right_foot.getChild("right_toe_2");
      this.right_toe_3 = this.right_foot.getChild("right_toe_3");
      this.chest = this.torso.getChild("chest");
      this.left_arm = this.chest.getChild("left_arm");
      this.left_arm_feathers_long = this.left_arm.getChild("left_arm_feathers_long");
      this.left_forearm = this.left_arm.getChild("left_forearm");
      this.left_forearm_feathers_long = this.left_forearm.getChild("left_forearm_feathers_long");
      this.left_hand = this.left_forearm.getChild("left_hand");
      this.left_finger_1 = this.left_hand.getChild("left_finger_1");
      this.left_finger_2 = this.left_hand.getChild("left_finger_2");
      this.left_finger_3 = this.left_hand.getChild("left_finger_3");
      this.left_hand_feathers_long = this.left_hand.getChild("left_hand_feathers_long");
      this.left_hand_feathers_short = this.left_hand.getChild("left_hand_feathers_short");
      this.left_forearm_feathers_short = this.left_forearm.getChild("left_forearm_feathers_short");
      this.left_arm_feathers_short = this.left_arm.getChild("left_arm_feathers_short");
      this.right_arm = this.chest.getChild("right_arm");
      this.right_arm_feathers_long = this.right_arm.getChild("right_arm_feathers_long");
      this.right_forearm = this.right_arm.getChild("right_forearm");
      this.right_forearm_feathers_long = this.right_forearm.getChild("right_forearm_feathers_long");
      this.right_hand = this.right_forearm.getChild("right_hand");
      this.right_finger_1 = this.right_hand.getChild("right_finger_1");
      this.right_finger_2 = this.right_hand.getChild("right_finger_2");
      this.right_finger_3 = this.right_hand.getChild("right_finger_3");
      this.right_hand_feathers_long = this.right_hand.getChild("right_hand_feathers_long");
      this.right_hand_feathers_short = this.right_hand.getChild("right_hand_feathers_short");
      this.right_forearm_feathers_short = this.right_forearm.getChild("right_forearm_feathers_short");
      this.right_arm_feathers_short = this.right_arm.getChild("right_arm_feathers_short");
      this.neck1 = this.chest.getChild("neck1");
      this.neck2 = this.neck1.getChild("neck2");
      this.head = this.neck2.getChild("head");
      this.jaw = this.head.getChild("jaw");
      this.tongue = this.jaw.getChild("tongue");
      this.left_eyeball = this.head.getChild("left_eyeball");
      this.left_eyelid = this.head.getChild("left_eyelid");
      this.right_eyelid = this.head.getChild("right_eyelid");
      this.right_eyeball = this.head.getChild("right_eyeball");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, -12.0F, 11.0F));
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 33.2706F, -5.5879F));
      PartDefinition torso = body.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offset(0.0F, -33.0F, -5.0F));
      PartDefinition stomach = torso.addOrReplaceChild("stomach", CubeListBuilder.create(), PartPose.offset(0.0F, 4.7294F, -3.4121F));
      PartDefinition cube_r1 = stomach.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(122, 18).addBox(-4.0F, 2.888F, 2.1899F, 7.0F, 13.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.5F, -4.4588F, -7.1759F, 0.3491F, 0.0F, 0.0F)
      );
      PartDefinition hip = stomach.addOrReplaceChild(
         "hip",
         CubeListBuilder.create().texOffs(150, 1).addBox(-4.5F, 0.0F, 0.0F, 9.0F, 16.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -7.0F, 8.0F)
      );
      PartDefinition tail1 = hip.addOrReplaceChild(
         "tail1",
         CubeListBuilder.create().texOffs(186, 23).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 13.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 13.0F)
      );
      PartDefinition tail2 = tail1.addOrReplaceChild(
         "tail2",
         CubeListBuilder.create().texOffs(195, 0).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 9.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 7.0F)
      );
      PartDefinition tail3 = tail2.addOrReplaceChild(
         "tail3",
         CubeListBuilder.create().texOffs(220, 9).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 7.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 11.0F)
      );
      PartDefinition tail4 = tail3.addOrReplaceChild(
         "tail4",
         CubeListBuilder.create().texOffs(207, 32).addBox(-1.0F, 0.0F, -2.0F, 2.0F, 5.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 12.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild(
         "tail5",
         CubeListBuilder.create().texOffs(226, 38).addBox(-0.5F, 0.0F, -2.0F, 1.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 12.0F)
      );
      PartDefinition tail5_feather_short = tail5.addOrReplaceChild(
         "tail5_feather_short",
         CubeListBuilder.create().texOffs(197, 108).addBox(-1.5F, 0.0F, -5.0F, 3.0F, 0.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 1.0F, 5.0F)
      );
      PartDefinition tail5_feather_long = tail5.addOrReplaceChild(
         "tail5_feather_long",
         CubeListBuilder.create().texOffs(212, 117).addBox(-6.5F, 0.0F, -5.0F, 13.0F, 0.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 1.0F, 5.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create().texOffs(209, 52).addBox(-0.5F, 0.0F, -2.0F, 1.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 12.0F)
      );
      PartDefinition tail6_feather_short = tail6.addOrReplaceChild(
         "tail6_feather_short",
         CubeListBuilder.create().texOffs(194, 94).addBox(-2.5F, 0.0F, -7.0F, 5.0F, 0.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 1.0F, 5.0F)
      );
      PartDefinition tail6_feather_long = tail6.addOrReplaceChild(
         "tail6_feather_long",
         CubeListBuilder.create().texOffs(209, 103).addBox(-7.5F, 0.0F, -7.0F, 15.0F, 0.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 1.0F, 5.0F)
      );
      PartDefinition tail7 = tail6.addOrReplaceChild(
         "tail7",
         CubeListBuilder.create().texOffs(226, 56).addBox(-0.5F, 0.0F, -2.0F, 1.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 12.0F)
      );
      PartDefinition tail7_feather_short = tail7.addOrReplaceChild(
         "tail7_feather_short",
         CubeListBuilder.create().texOffs(183, 70).addBox(-3.5F, 0.0F, -12.0F, 7.0F, 0.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 1.0F, 10.0F)
      );
      PartDefinition tail7_feather_long = tail7.addOrReplaceChild(
         "tail7_feather_long",
         CubeListBuilder.create().texOffs(193, 74).addBox(-8.5F, 0.0F, -12.0F, 17.0F, 0.0F, 29.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 1.0F, 10.0F)
      );
      PartDefinition left_leg = hip.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(5.0F, 4.0F, 9.0F));
      PartDefinition cube_r2 = left_leg.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(142, 64)
            .addBox(1.5F, 12.0F, 0.0F, 5.0F, 7.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(159, 34)
            .addBox(1.0F, 0.0F, -2.0F, 6.0F, 12.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, -2.0F, -3.0F, -0.5236F, 0.0F, 0.0F)
      );
      PartDefinition left_leg_feathers = left_leg.addOrReplaceChild("left_leg_feathers", CubeListBuilder.create(), PartPose.offset(-1.0F, 9.9772F, -1.5228F));
      PartDefinition cube_r3 = left_leg_feathers.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(196, 41).addBox(4.0F, 0.0F, 7.0F, 0.0F, 19.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0F, -11.9772F, -1.4772F, -0.5236F, 0.0F, 0.0F)
      );
      PartDefinition left_knee = left_leg.addOrReplaceChild("left_knee", CubeListBuilder.create(), PartPose.offset(-1.0F, 15.5215F, -8.9199F));
      PartDefinition cube_r4 = left_knee.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(126, 45).addBox(-1.5F, -1.5F, -3.0F, 3.0F, 4.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.0F, 1.0F, -0.9163F, 0.0F, 0.0F)
      );
      PartDefinition left_knee_feathers = left_knee.addOrReplaceChild("left_knee_feathers", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, 6.0F));
      PartDefinition cube_r5 = left_knee_feathers.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(161, 42).addBox(0.0F, -12.5F, -3.0F, 0.0F, 12.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.1F, -5.0F, -5.0F, -0.9163F, 0.0F, 0.0F)
      );
      PartDefinition left_ankle = left_knee.addOrReplaceChild("left_ankle", CubeListBuilder.create(), PartPose.offset(0.0F, 10.0F, 8.0F));
      PartDefinition cube_r6 = left_ankle.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create()
            .texOffs(115, 52)
            .addBox(-0.75F, 0.0F, -1.0F, 1.0F, 0.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(112, 53)
            .addBox(-0.25F, -1.0F, -2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.75F, 3.1782F, -1.9067F, -2.0679F, 0.1719F, 0.3053F)
      );
      PartDefinition cube_r7 = left_ankle.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(121, 48).addBox(-1.5F, -12.6F, 3.3F, 3.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -9.0F, -7.0F, -2.0944F, 0.0F, 0.0F)
      );
      PartDefinition left_ankle_feathers = left_ankle.addOrReplaceChild(
         "left_ankle_feathers", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 1.0F, 0.5236F, 0.0F, 0.0F)
      );
      PartDefinition cube_r8 = left_ankle_feathers.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(182, 60).addBox(0.0F, -5.5F, -6.0F, 0.0F, 16.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.4079F, 6.8911F, -2.0944F, 0.0F, 0.0F)
      );
      PartDefinition left_foot = left_ankle.addOrReplaceChild("left_foot", CubeListBuilder.create(), PartPose.offset(0.0F, 3.3792F, -4.1567F));
      PartDefinition cube_r9 = left_foot.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(115, 59)
            .addBox(-1.5F, 0.0F, 1.5F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(123, 64)
            .addBox(-2.0F, 0.0F, 3.5F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.5F, 3.0F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition left_toe_1 = left_foot.addOrReplaceChild("left_toe_1", CubeListBuilder.create(), PartPose.offset(0.0F, 3.25F, 0.1F));
      PartDefinition cube_r10 = left_toe_1.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(123, 83)
            .addBox(0.0F, 3.0F, 3.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(121, 76)
            .addBox(-1.0F, 1.0F, 4.5F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.75F, 0.9F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition left_toe_2 = left_foot.addOrReplaceChild(
         "left_toe_2", CubeListBuilder.create(), PartPose.offsetAndRotation(1.2346F, 3.75F, 1.8478F, 0.0F, -0.3927F, 0.0F)
      );
      PartDefinition cube_r11 = left_toe_2.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create()
            .texOffs(130, 78)
            .addBox(0.0F, 3.0F, 3.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(130, 71)
            .addBox(-1.0F, 1.0F, 4.5F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -5.25F, 1.0F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition left_toe_3 = left_foot.addOrReplaceChild(
         "left_toe_3", CubeListBuilder.create(), PartPose.offsetAndRotation(-2.094F, 3.5573F, 1.5731F, -0.6109F, 0.3927F, 0.0F)
      );
      PartDefinition cube_r12 = left_toe_3.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create()
            .texOffs(110, 67)
            .addBox(0.0F, -2.0F, -2.0F, 0.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(121, 71)
            .addBox(-1.0F, 0.0F, -2.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.6888F, 1.05F, -2.663F, -2.2689F, 0.0F, 0.0F)
      );
      PartDefinition cube_r13 = left_toe_3.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(114, 65).addBox(-1.0F, 1.0F, 4.5F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.6888F, -5.45F, 2.337F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition right_leg = hip.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-5.0F, 4.0F, 9.0F));
      PartDefinition cube_r14 = right_leg.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create()
            .texOffs(142, 64)
            .mirror()
            .addBox(-6.5F, 12.0F, 0.0F, 5.0F, 7.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(159, 34)
            .mirror()
            .addBox(-7.0F, 0.0F, -2.0F, 6.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, -2.0F, -3.0F, -0.5236F, 0.0F, 0.0F)
      );
      PartDefinition right_leg_feathers = right_leg.addOrReplaceChild("right_leg_feathers", CubeListBuilder.create(), PartPose.offset(1.0F, 9.9772F, -1.5228F));
      PartDefinition cube_r15 = right_leg_feathers.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(196, 41).mirror().addBox(-4.0F, 0.0F, 7.0F, 0.0F, 19.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(4.0F, -11.9772F, -1.4772F, -0.5236F, 0.0F, 0.0F)
      );
      PartDefinition right_knee = right_leg.addOrReplaceChild("right_knee", CubeListBuilder.create(), PartPose.offset(1.0F, 15.5215F, -8.9199F));
      PartDefinition cube_r16 = right_knee.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create()
            .texOffs(126, 45)
            .mirror()
            .addBox(-1.5F, -1.5F, -3.0F, 3.0F, 4.0F, 14.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 1.0F, 1.0F, -0.9163F, 0.0F, 0.0F)
      );
      PartDefinition right_knee_feathers = right_knee.addOrReplaceChild("right_knee_feathers", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, 6.0F));
      PartDefinition cube_r17 = right_knee_feathers.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(161, 42)
            .mirror()
            .addBox(0.0F, -12.5F, -3.0F, 0.0F, 12.0F, 17.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.1F, -5.0F, -5.0F, -0.9163F, 0.0F, 0.0F)
      );
      PartDefinition right_ankle = right_knee.addOrReplaceChild("right_ankle", CubeListBuilder.create(), PartPose.offset(0.0F, 10.0F, 8.0F));
      PartDefinition cube_r18 = right_ankle.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create()
            .texOffs(115, 52)
            .mirror()
            .addBox(-0.25F, 0.0F, -1.0F, 1.0F, 0.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(112, 53)
            .mirror()
            .addBox(-0.75F, -1.0F, -2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.75F, 3.1782F, -1.9067F, -2.0679F, -0.1719F, -0.3053F)
      );
      PartDefinition cube_r19 = right_ankle.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create()
            .texOffs(121, 48)
            .mirror()
            .addBox(-1.5F, -12.6F, 3.3F, 3.0F, 4.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -9.0F, -7.0F, -2.0944F, 0.0F, 0.0F)
      );
      PartDefinition right_ankle_feathers = right_ankle.addOrReplaceChild(
         "right_ankle_feathers", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 1.0F, 0.5236F, 0.0F, 0.0F)
      );
      PartDefinition cube_r20 = right_ankle_feathers.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(182, 60)
            .mirror()
            .addBox(0.0F, -5.5F, -6.0F, 0.0F, 16.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 3.4079F, 6.8911F, -2.0944F, 0.0F, 0.0F)
      );
      PartDefinition right_foot = right_ankle.addOrReplaceChild("right_foot", CubeListBuilder.create(), PartPose.offset(0.0F, 3.3792F, -4.1567F));
      PartDefinition cube_r21 = right_foot.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(115, 59)
            .mirror()
            .addBox(-1.5F, 0.0F, 1.5F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(123, 64)
            .mirror()
            .addBox(-2.0F, 0.0F, 3.5F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -1.5F, 3.0F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition right_toe_1 = right_foot.addOrReplaceChild("right_toe_1", CubeListBuilder.create(), PartPose.offset(0.0F, 3.25F, 0.1F));
      PartDefinition cube_r22 = right_toe_1.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create()
            .texOffs(123, 83)
            .mirror()
            .addBox(0.0F, 3.0F, 3.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(121, 76)
            .mirror()
            .addBox(-1.0F, 1.0F, 4.5F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -4.75F, 0.9F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition right_toe_2 = right_foot.addOrReplaceChild(
         "right_toe_2", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.2346F, 3.75F, 1.8478F, 0.0F, 0.3927F, 0.0F)
      );
      PartDefinition cube_r23 = right_toe_2.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create()
            .texOffs(130, 78)
            .mirror()
            .addBox(0.0F, 3.0F, 3.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(130, 71)
            .mirror()
            .addBox(-1.0F, 1.0F, 4.5F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -5.25F, 1.0F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition right_toe_3 = right_foot.addOrReplaceChild(
         "right_toe_3", CubeListBuilder.create(), PartPose.offsetAndRotation(2.094F, 3.5573F, 1.5731F, -0.6109F, -0.3927F, 0.0F)
      );
      PartDefinition cube_r24 = right_toe_3.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(110, 67)
            .mirror()
            .addBox(0.0F, -2.0F, -2.0F, 0.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(121, 71)
            .mirror()
            .addBox(-1.0F, 0.0F, -2.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.6888F, 1.05F, -2.663F, -2.2689F, 0.0F, 0.0F)
      );
      PartDefinition cube_r25 = right_toe_3.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(114, 65).mirror().addBox(-1.0F, 1.0F, 4.5F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-0.6888F, -5.45F, 2.337F, -1.5708F, 0.0F, 0.0F)
      );
      PartDefinition chest = torso.addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.offset(0.0F, 4.7294F, -3.4121F));
      PartDefinition cube_r26 = chest.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(83, 1).addBox(-5.0F, -2.2367F, -2.1099F, 10.0F, 15.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.4588F, -7.1759F, -0.3491F, 0.0F, 0.0F)
      );
      PartDefinition left_arm = chest.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create()
            .texOffs(66, 46)
            .addBox(-0.6667F, -2.1868F, -3.114F, 5.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(85, 54)
            .addBox(4.3333F, -2.1566F, -2.943F, 9.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offset(4.6667F, -2.9385F, -5.7178F)
      );
      PartDefinition left_arm_feathers_long = left_arm.addOrReplaceChild(
         "left_arm_feathers_long",
         CubeListBuilder.create().texOffs(-12, 83).addBox(-7.0F, 0.0F, 0.0F, 14.0F, 0.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offset(6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition left_forearm = left_arm.addOrReplaceChild(
         "left_forearm",
         CubeListBuilder.create().texOffs(62, 59).addBox(0.0F, -0.7786F, -1.7443F, 9.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offset(13.3333F, -1.378F, -1.1987F)
      );
      PartDefinition left_forearm_feathers_long = left_forearm.addOrReplaceChild(
         "left_forearm_feathers_long",
         CubeListBuilder.create().texOffs(12, 78).addBox(-6.5F, 0.0F, 0.0F, 11.0F, 0.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offset(4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition left_hand = left_forearm.addOrReplaceChild(
         "left_hand",
         CubeListBuilder.create().texOffs(51, 56).addBox(0.0F, -0.7786F, -2.7443F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offset(9.0F, 0.0F, 1.0F)
      );
      PartDefinition left_finger_1 = left_hand.addOrReplaceChild(
         "left_finger_1",
         CubeListBuilder.create()
            .texOffs(51, 51)
            .addBox(-0.25F, -0.75F, -1.0F, 5.0F, 2.0F, 2.0F, new CubeDeformation(-0.15F))
            .texOffs(55, 47)
            .addBox(-0.25F, -1.75F, 0.0F, 8.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offset(3.05F, -0.4832F, -0.7881F)
      );
      PartDefinition left_finger_2 = left_hand.addOrReplaceChild(
         "left_finger_2",
         CubeListBuilder.create()
            .texOffs(51, 51)
            .addBox(-0.25F, -1.1604F, -0.9276F, 5.0F, 2.0F, 2.0F, new CubeDeformation(-0.15F))
            .texOffs(55, 47)
            .addBox(-0.25F, -2.1604F, 0.0724F, 8.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offset(3.05F, -0.0727F, 0.3395F)
      );
      PartDefinition left_finger_3 = left_hand.addOrReplaceChild(
         "left_finger_3",
         CubeListBuilder.create()
            .texOffs(51, 51)
            .addBox(-0.25F, -0.3396F, -1.0724F, 5.0F, 2.0F, 2.0F, new CubeDeformation(-0.15F))
            .texOffs(55, 47)
            .addBox(-0.25F, -1.3396F, -0.0724F, 8.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offset(3.05F, -0.8936F, -1.9157F)
      );
      PartDefinition left_hand_feathers_long = left_hand.addOrReplaceChild(
         "left_hand_feathers_long",
         CubeListBuilder.create().texOffs(35, 79).addBox(-3.5F, 0.0F, 0.0F, 31.0F, 0.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offset(1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition left_hand_feathers_short = left_hand.addOrReplaceChild(
         "left_hand_feathers_short",
         CubeListBuilder.create().texOffs(45, 97).addBox(-3.5F, 0.0F, 0.0F, 19.0F, 0.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offset(1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition left_forearm_feathers_short = left_forearm.addOrReplaceChild(
         "left_forearm_feathers_short",
         CubeListBuilder.create().texOffs(23, 96).addBox(-6.5F, 0.0F, 0.0F, 11.0F, 0.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offset(4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition left_arm_feathers_short = left_arm.addOrReplaceChild(
         "left_arm_feathers_short",
         CubeListBuilder.create().texOffs(-5, 96).addBox(-7.0F, 0.0F, 0.0F, 14.0F, 0.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offset(6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition right_arm = chest.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create()
            .texOffs(66, 46)
            .mirror()
            .addBox(-4.3333F, -2.1868F, -3.114F, 5.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(85, 54)
            .mirror()
            .addBox(-13.3333F, -2.1566F, -2.943F, 9.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-4.6667F, -2.9385F, -5.7178F)
      );
      PartDefinition right_arm_feathers_long = right_arm.addOrReplaceChild(
         "right_arm_feathers_long",
         CubeListBuilder.create()
            .texOffs(-12, 83)
            .mirror()
            .addBox(-7.0F, 0.0F, 0.0F, 14.0F, 0.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition right_forearm = right_arm.addOrReplaceChild(
         "right_forearm",
         CubeListBuilder.create()
            .texOffs(62, 59)
            .mirror()
            .addBox(-9.0F, -0.7786F, -1.7443F, 9.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-13.3333F, -1.378F, -1.1987F)
      );
      PartDefinition right_forearm_feathers_long = right_forearm.addOrReplaceChild(
         "right_forearm_feathers_long",
         CubeListBuilder.create().texOffs(12, 78).mirror().addBox(-4.5F, 0.0F, 0.0F, 11.0F, 0.0F, 17.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offset(-4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition right_hand = right_forearm.addOrReplaceChild(
         "right_hand",
         CubeListBuilder.create()
            .texOffs(51, 56)
            .mirror()
            .addBox(-3.0F, -0.7786F, -2.7443F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-9.0F, 0.0F, 1.0F)
      );
      PartDefinition right_finger_1 = right_hand.addOrReplaceChild(
         "right_finger_1",
         CubeListBuilder.create()
            .texOffs(51, 51)
            .mirror()
            .addBox(-4.75F, -0.75F, -1.0F, 5.0F, 2.0F, 2.0F, new CubeDeformation(-0.15F))
            .mirror(false)
            .texOffs(55, 47)
            .mirror()
            .addBox(-7.75F, -1.75F, 0.0F, 8.0F, 3.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-3.05F, -0.4832F, -0.7881F)
      );
      PartDefinition right_finger_2 = right_hand.addOrReplaceChild(
         "right_finger_2",
         CubeListBuilder.create()
            .texOffs(51, 51)
            .mirror()
            .addBox(-4.75F, -1.1604F, -0.9276F, 5.0F, 2.0F, 2.0F, new CubeDeformation(-0.15F))
            .mirror(false)
            .texOffs(55, 47)
            .mirror()
            .addBox(-7.75F, -2.1604F, 0.0724F, 8.0F, 3.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-3.05F, -0.0727F, 0.3395F)
      );
      PartDefinition right_finger_3 = right_hand.addOrReplaceChild(
         "right_finger_3",
         CubeListBuilder.create()
            .texOffs(51, 51)
            .mirror()
            .addBox(-4.75F, -0.3396F, -1.0724F, 5.0F, 2.0F, 2.0F, new CubeDeformation(-0.15F))
            .mirror(false)
            .texOffs(55, 47)
            .mirror()
            .addBox(-7.75F, -1.3396F, -0.0724F, 8.0F, 3.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-3.05F, -0.8936F, -1.9157F)
      );
      PartDefinition right_hand_feathers_long = right_hand.addOrReplaceChild(
         "right_hand_feathers_long",
         CubeListBuilder.create()
            .texOffs(35, 79)
            .mirror()
            .addBox(-27.5F, 0.0F, 0.0F, 31.0F, 0.0F, 17.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offset(-1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition right_hand_feathers_short = right_hand.addOrReplaceChild(
         "right_hand_feathers_short",
         CubeListBuilder.create().texOffs(45, 97).mirror().addBox(-15.5F, 0.0F, 0.0F, 19.0F, 0.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offset(-1.5F, 0.2214F, -0.7443F)
      );
      PartDefinition right_forearm_feathers_short = right_forearm.addOrReplaceChild(
         "right_forearm_feathers_short",
         CubeListBuilder.create().texOffs(23, 96).mirror().addBox(-4.5F, 0.0F, 0.0F, 11.0F, 0.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offset(-4.5F, 0.2214F, 1.2557F)
      );
      PartDefinition right_arm_feathers_short = right_arm.addOrReplaceChild(
         "right_arm_feathers_short",
         CubeListBuilder.create().texOffs(-5, 96).mirror().addBox(-7.0F, 0.0F, 0.0F, 14.0F, 0.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offset(-6.3333F, -1.1868F, -0.114F)
      );
      PartDefinition neck1 = chest.addOrReplaceChild("neck1", CubeListBuilder.create(), PartPose.offset(0.0F, 3.5412F, -9.1759F));
      PartDefinition cube_r27 = neck1.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create().texOffs(83, 31).addBox(-4.0F, 0.1783F, -3.0153F, 8.0F, 9.0F, 11.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.0F, 2.0F, -1.1781F, 0.0F, 0.0F)
      );
      PartDefinition neck2 = neck1.addOrReplaceChild("neck2", CubeListBuilder.create(), PartPose.offset(0.0F, -8.0F, -4.0F));
      PartDefinition cube_r28 = neck2.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create().texOffs(59, 20).addBox(-3.0F, 2.1783F, -13.0154F, 6.0F, 7.0F, 11.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 6.0F, -1.1781F, 0.0F, 0.0F)
      );
      PartDefinition head = neck2.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(41, 9)
            .addBox(-3.0F, -1.1288F, -5.0965F, 6.0F, 3.0F, 6.0F, new CubeDeformation(0.02F))
            .texOffs(45, 20)
            .addBox(-3.0F, 1.8434F, -5.0965F, 6.0F, 4.0F, 6.0F, new CubeDeformation(0.019F)),
         PartPose.offset(0.0F, -10.8823F, -2.8455F)
      );
      PartDefinition cube_r29 = head.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create()
            .texOffs(26, 5)
            .mirror()
            .addBox(-2.1681F, 1.3434F, -2.1853F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(15, 17)
            .mirror()
            .addBox(-2.1681F, 3.7434F, -4.1853F, 2.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(37, 4)
            .mirror()
            .addBox(-2.1681F, 0.7434F, 0.8147F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -0.9F, -7.0F, 0.0F, -0.3491F, 0.0F)
      );
      PartDefinition cube_r30 = head.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create()
            .texOffs(30, 10)
            .mirror()
            .addBox(-1.3888F, -0.3566F, 0.6361F, 2.0F, 2.0F, 3.0F, new CubeDeformation(-0.25F))
            .mirror(false),
         PartPose.offsetAndRotation(0.7F, 1.5F, -8.7F, 0.0F, -0.6981F, 0.0F)
      );
      PartDefinition cube_r31 = head.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create().texOffs(0, 13).mirror().addBox(0.0F, -1.0F, 0.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-0.6351F, 2.8434F, -14.5958F, -0.1745F, -0.1745F, 0.0F)
      );
      PartDefinition cube_r32 = head.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create()
            .texOffs(0, 29)
            .mirror()
            .addBox(0.0F, -1.0F, 0.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(6, 21)
            .mirror()
            .addBox(0.0F, -2.0F, 0.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.6351F, 4.8434F, -14.5958F, 0.0F, -0.1745F, 0.0F)
      );
      PartDefinition cube_r33 = head.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create()
            .texOffs(34, 16)
            .mirror()
            .addBox(-2.6079F, -5.2586F, 1.6493F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.3F, 1.9F, -7.0F, -0.0453F, 0.4602F, -0.6779F)
      );
      PartDefinition cube_r34 = head.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create()
            .texOffs(41, 19)
            .mirror()
            .addBox(-2.0376F, -1.3317F, 3.4871F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.15F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.3F, 1.9F, -7.0F, 0.9189F, 0.155F, -0.6641F)
      );
      PartDefinition cube_r35 = head.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create()
            .texOffs(27, 17)
            .mirror()
            .addBox(-0.3462F, -2.1198F, -0.497F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.25F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.3F, 1.9F, -7.0F, 0.71F, -0.2134F, -0.9737F)
      );
      PartDefinition cube_r36 = head.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create()
            .texOffs(9, 11)
            .mirror()
            .addBox(-1.6492F, -1.9612F, -7.2166F, 1.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 1.5F, -7.0F, 0.309F, -0.1498F, -0.0476F)
      );
      PartDefinition cube_r37 = head.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create()
            .texOffs(14, 1)
            .mirror()
            .addBox(-1.0366F, -2.0024F, 0.503F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 1.5412F, -7.0F, 0.3854F, -0.6437F, -0.2374F)
      );
      PartDefinition cube_r38 = head.addOrReplaceChild(
         "cube_r38",
         CubeListBuilder.create()
            .texOffs(17, 8)
            .mirror()
            .addBox(-1.6492F, -1.9612F, -3.2166F, 2.0F, 3.0F, 4.0F, new CubeDeformation(-0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 1.5F, -7.0F, 0.309F, -0.1498F, -0.0471F)
      );
      PartDefinition cube_r39 = head.addOrReplaceChild(
         "cube_r39",
         CubeListBuilder.create().texOffs(0, 13).addBox(-1.0F, -1.0F, 0.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.6351F, 2.8434F, -14.5958F, -0.1745F, 0.1745F, 0.0F)
      );
      PartDefinition cube_r40 = head.addOrReplaceChild(
         "cube_r40",
         CubeListBuilder.create()
            .texOffs(15, 17)
            .addBox(0.1681F, 1.3434F, -4.1853F, 2.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
            .texOffs(26, 5)
            .addBox(0.1681F, -1.0566F, -2.1853F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(37, 4)
            .addBox(1.1681F, -1.6566F, 0.8147F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.5F, -7.0F, 0.0F, 0.3491F, 0.0F)
      );
      PartDefinition cube_r41 = head.addOrReplaceChild(
         "cube_r41",
         CubeListBuilder.create().texOffs(34, 16).addBox(1.6079F, -5.2586F, 1.6493F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.3F, 1.9F, -7.0F, -0.0453F, -0.4602F, 0.6779F)
      );
      PartDefinition cube_r42 = head.addOrReplaceChild(
         "cube_r42",
         CubeListBuilder.create().texOffs(41, 19).addBox(1.0376F, -1.3317F, 3.4871F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.15F)),
         PartPose.offsetAndRotation(0.3F, 1.9F, -7.0F, 0.9189F, -0.155F, 0.6641F)
      );
      PartDefinition cube_r43 = head.addOrReplaceChild(
         "cube_r43",
         CubeListBuilder.create().texOffs(14, 1).addBox(-1.9634F, -2.0024F, 0.503F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.5412F, -7.0F, 0.3854F, 0.6437F, 0.2374F)
      );
      PartDefinition cube_r44 = head.addOrReplaceChild(
         "cube_r44",
         CubeListBuilder.create()
            .texOffs(0, 29)
            .addBox(-1.0F, -1.0F, 0.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.01F))
            .texOffs(6, 21)
            .addBox(-1.0F, -2.0F, 0.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(0.6351F, 4.8434F, -14.5958F, 0.0F, 0.1745F, 0.0F)
      );
      PartDefinition cube_r45 = head.addOrReplaceChild(
         "cube_r45",
         CubeListBuilder.create().texOffs(17, 8).addBox(-0.3508F, -1.9612F, -3.2166F, 2.0F, 3.0F, 4.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, 1.5F, -7.0F, 0.309F, 0.1498F, 0.0471F)
      );
      PartDefinition cube_r46 = head.addOrReplaceChild(
         "cube_r46",
         CubeListBuilder.create().texOffs(9, 11).addBox(0.6492F, -1.9612F, -7.2166F, 1.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.5F, -7.0F, 0.309F, 0.1498F, 0.0476F)
      );
      PartDefinition cube_r47 = head.addOrReplaceChild(
         "cube_r47",
         CubeListBuilder.create().texOffs(27, 17).addBox(-0.6538F, -2.1198F, -0.497F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.25F)),
         PartPose.offsetAndRotation(0.3F, 1.9F, -7.0F, 0.71F, 0.2134F, 0.9737F)
      );
      PartDefinition cube_r48 = head.addOrReplaceChild(
         "cube_r48",
         CubeListBuilder.create().texOffs(4, 0).addBox(-0.5F, -1.9612F, -4.3858F, 1.0F, 3.0F, 7.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(0.0F, 1.5F, -7.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r49 = head.addOrReplaceChild(
         "cube_r49",
         CubeListBuilder.create().texOffs(30, 10).addBox(-0.6112F, -0.3566F, 0.6361F, 2.0F, 2.0F, 3.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(-0.7F, 1.5F, -8.7F, 0.0F, 0.6981F, 0.0F)
      );
      PartDefinition jaw = head.addOrReplaceChild(
         "jaw",
         CubeListBuilder.create()
            .texOffs(30, 31)
            .addBox(-1.0F, 0.9333F, -6.4252F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.01F))
            .texOffs(15, 19)
            .addBox(-0.5F, 0.9333F, -8.4252F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.02F)),
         PartPose.offset(0.0F, 2.9101F, -4.1713F)
      );
      PartDefinition cube_r50 = jaw.addOrReplaceChild(
         "cube_r50",
         CubeListBuilder.create()
            .texOffs(30, 23)
            .mirror()
            .addBox(-2.1681F, 1.3434F, -1.1853F, 3.0F, 3.0F, 4.0F, new CubeDeformation(-0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -1.4101F, -2.3287F, 0.0F, -0.3491F, 0.0017F)
      );
      PartDefinition cube_r51 = jaw.addOrReplaceChild(
         "cube_r51",
         CubeListBuilder.create()
            .texOffs(22, 29)
            .addBox(1.9445F, 3.3434F, -7.3701F, 0.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(21, 26)
            .addBox(0.9445F, 4.3434F, -7.3701F, 1.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.4101F, -2.3287F, 0.0F, 0.1745F, 0.0F)
      );
      PartDefinition cube_r52 = jaw.addOrReplaceChild(
         "cube_r52",
         CubeListBuilder.create()
            .texOffs(22, 29)
            .mirror()
            .addBox(-1.9445F, 3.3434F, -7.3701F, 0.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(21, 26)
            .mirror()
            .addBox(-1.9445F, 4.3434F, -7.3701F, 1.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -3.4101F, -2.3287F, 0.0F, -0.1745F, 0.0F)
      );
      PartDefinition cube_r53 = jaw.addOrReplaceChild(
         "cube_r53",
         CubeListBuilder.create().texOffs(30, 23).addBox(-0.8319F, 1.3434F, -1.1853F, 3.0F, 3.0F, 4.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, -1.4101F, -2.3287F, 0.0F, 0.3491F, -0.0017F)
      );
      PartDefinition tongue = jaw.addOrReplaceChild(
         "tongue",
         CubeListBuilder.create()
            .texOffs(48, 31)
            .addBox(-1.0F, -0.0322F, -5.0F, 2.0F, 0.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(49, 31)
            .addBox(-0.5F, -0.0322F, -7.0F, 1.0F, 0.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -0.0667F, -1.4252F)
      );
      PartDefinition left_eyeball = head.addOrReplaceChild("left_eyeball", CubeListBuilder.create(), PartPose.offset(1.4242F, 2.1434F, -7.51F));
      PartDefinition cube_r54 = left_eyeball.addOrReplaceChild(
         "cube_r54",
         CubeListBuilder.create().texOffs(42, 11).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.2F)),
         PartPose.offsetAndRotation(-0.0109F, 0.0F, 0.0091F, 0.0F, 0.6981F, 0.0F)
      );
      PartDefinition left_eyelid = head.addOrReplaceChild("left_eyelid", CubeListBuilder.create(), PartPose.offset(1.8079F, 1.4434F, -7.8114F));
      PartDefinition cube_r55 = left_eyelid.addOrReplaceChild(
         "cube_r55",
         CubeListBuilder.create().texOffs(38, 8).addBox(0.0F, -0.5F, -1.037F, 0.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0171F, 0.5F, 0.0328F, 0.0F, 0.48F, 0.0F)
      );
      PartDefinition right_eyelid = head.addOrReplaceChild("right_eyelid", CubeListBuilder.create(), PartPose.offset(-1.8079F, 1.4434F, -7.8114F));
      PartDefinition cube_r56 = right_eyelid.addOrReplaceChild(
         "cube_r56",
         CubeListBuilder.create().texOffs(38, 8).mirror().addBox(0.0F, -0.5F, -1.037F, 0.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-0.0171F, 0.5F, 0.0328F, 0.0F, -0.48F, 0.0F)
      );
      PartDefinition right_eyeball = head.addOrReplaceChild("right_eyeball", CubeListBuilder.create(), PartPose.offset(-1.4242F, 2.1434F, -7.51F));
      PartDefinition cube_r57 = right_eyeball.addOrReplaceChild(
         "cube_r57",
         CubeListBuilder.create()
            .texOffs(42, 11)
            .mirror()
            .addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.2F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0109F, 0.0F, 0.0091F, 0.0F, -0.6981F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   protected void animate(AnimationState pState, AnimationDefinition pDefinition, float pAgeInTicks, float pSpeed) {
      super.animate(pState, pDefinition, pAgeInTicks, pSpeed);
      if (pState.isStarted() && this.frameAnimBit < 64) {
         this.frameAnimHash = this.frameAnimHash | 1L << this.frameAnimBit;
      }

      this.frameAnimBit++;
   }

   public void setupAnim(ArborixEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.frameAnimHash = 0L;
      this.frameAnimBit = 0;
      ArborixAnimationState animState = entity.getAnimationState();
      this.root().getAllParts().forEach(ModelPart::resetPose);
      if (entity.isStartClimbing() || entity.isLeaping()) {
         limbSwingAmount = 0.0F;
      }

      float gradient = entity.getMountStateGradient();
      float clampedSwing = Math.min(limbSwingAmount, 1.0F);
      float postPivotMult = entity.getPostPivotWalkGradient();
      limbSwingAmount *= postPivotMult;
      float walkLen = ArborixModelAnimations.walk.lengthInSeconds();
      float sprintLen = ArborixModelAnimations.sprint.lengthInSeconds();
      float boostedLen = ArborixModelAnimations.boosted_sprint.lengthInSeconds();
      float sprintTimeScale = sprintLen / walkLen;
      float boostedTimeScale = boostedLen / walkLen;
      if (!entity.isClimbing() && !entity.isLedgeCresting() && !entity.isClimbJumping() && !entity.isSwim()) {
         float callMount2Grad = entity.getCallRideMount2Gradient();
         if (gradient < 1.0F) {
            this.animateWalk(ArborixModelAnimations.walk, limbSwing, limbSwingAmount, 3.0F, 1.0F - gradient);
            this.animateWalk(ArborixModelAnimations.sprint, limbSwing * sprintTimeScale, limbSwingAmount, 3.0F, gradient);
         } else if (gradient < 2.0F) {
            float blendWeight = gradient - 1.0F;
            this.animateWalk(ArborixModelAnimations.sprint, limbSwing * sprintTimeScale, limbSwingAmount, 3.0F, 1.0F - blendWeight);
            float normalBoostWeight = blendWeight * (1.0F - callMount2Grad);
            float callBoostWeight = blendWeight * callMount2Grad;
            if (normalBoostWeight > 0.01F) {
               this.animateWalk(ArborixModelAnimations.boosted_sprint, limbSwing * boostedTimeScale, limbSwingAmount, 4.0F, normalBoostWeight);
            }

            if (callBoostWeight > 0.01F) {
               this.animateWalk(ArborixModelAnimations.call_ride_mount2_walk, limbSwing * boostedTimeScale, limbSwingAmount, 4.0F, callBoostWeight);
            }
         } else {
            float normalBoostWeightx = 1.0F - callMount2Grad;
            if (normalBoostWeightx > 0.01F) {
               this.animateWalk(ArborixModelAnimations.boosted_sprint, limbSwing * boostedTimeScale, limbSwingAmount, 4.0F, normalBoostWeightx);
            }

            if (callMount2Grad > 0.01F) {
               this.animateWalk(ArborixModelAnimations.call_ride_mount2_walk, limbSwing * boostedTimeScale, limbSwingAmount, 4.0F, callMount2Grad);
            }
         }
      }

      if (entity.isSwim()) {
         this.animateWalk(ArborixModelAnimations.swim, limbSwing, limbSwingAmount, 1.0F, 1.0F);
      }

      if (entity.isClimbing() || entity.isClimbJumping() && !entity.climbJumpAnimation.isStarted()) {
         this.animate(entity.climbIdleAnimation, ArborixModelAnimations.climb_idle, ageInTicks);
         float gradX = entity.getClimbGradientX();
         float gradY = entity.getClimbGradientY();
         float inputMagnitude = (float)Math.sqrt((double)(gradX * gradX + gradY * gradY));
         float movementAmount = Mth.clamp(inputMagnitude, 0.0F, 1.0F);
         float climbTime = ageInTicks * 0.6F;
         float weightUp = Math.max(0.0F, gradY);
         float weightDown = Math.max(0.0F, -gradY);
         float weightRight = Math.max(0.0F, gradX);
         float weightLeft = Math.max(0.0F, -gradX);
         if (weightUp > 0.01F) {
            this.animateWalk(ArborixModelAnimations.climb_forward, climbTime, movementAmount, 4.5F, weightUp);
         }

         if (weightDown > 0.01F) {
            this.animateWalk(ArborixModelAnimations.climb_backwards, climbTime, movementAmount, 1.0F, weightDown);
         }

         if (weightRight > 0.01F) {
            this.animateWalk(ArborixModelAnimations.climb_right, climbTime, movementAmount, 1.5F, weightRight);
         }

         if (weightLeft > 0.01F) {
            this.animateWalk(ArborixModelAnimations.climb_left, climbTime, movementAmount, 1.5F, weightLeft);
         }
      }

      this.animate(entity.startClimbAnimation, ArborixModelAnimations.start_climb, ageInTicks);
      this.animate(entity.leapAnimation, ArborixModelAnimations.leap, ageInTicks);
      this.animate(entity.ledgeCrestAnimation, ArborixModelAnimations.ledge_crest, ageInTicks, 0.65F);
      this.animate(entity.idleAnimation, ArborixModelAnimations.idle, ageInTicks);
      this.animate(entity.walkPivotRightAnimation, ArborixModelAnimations.walk_pivot_right, ageInTicks);
      this.animate(entity.walkPivotLeftAnimation, ArborixModelAnimations.walk_pivot_left, ageInTicks);
      this.animate(entity.runPivotRightAnimation, ArborixModelAnimations.run_pivot_right, ageInTicks);
      this.animate(entity.runPivotLeftAnimation, ArborixModelAnimations.run_pivot_left, ageInTicks);
      this.animate(entity.sprintPivotRightAnimation, ArborixModelAnimations.sprint_pivot_right, ageInTicks, 1.2F);
      this.animate(entity.sprintPivotLeftAnimation, ArborixModelAnimations.sprint_pivot_left, ageInTicks, 1.2F);
      this.animate(entity.callAnswerAnimation, ArborixModelAnimations.call_answer, ageInTicks);
      this.animate(entity.callRideMount1Animation, ArborixModelAnimations.call_ride_mount1, ageInTicks);
      this.animate(entity.callRideMount2Animation, ArborixModelAnimations.call_ride_mount2, ageInTicks);
      this.animate(entity.instantStopSprintAnimation, ArborixModelAnimations.instant_stop_sprint, ageInTicks);
      this.animate(entity.instantStopRunAnimation, ArborixModelAnimations.instant_stop_run, ageInTicks);
      this.animate(entity.mountStateChangeAnimation, ArborixModelAnimations.mount_state_change, ageInTicks);
      this.animate(entity.mountStateChange2Animation, ArborixModelAnimations.mount_state_change2, ageInTicks);
      this.animate(entity.instantStartAnimation, ArborixModelAnimations.instant_start, ageInTicks);
      this.animate(entity.breatheAnimation, ArborixModelAnimations.breath, ageInTicks);
      this.animate(entity.emote1Animation, ArborixModelAnimations.emote1, ageInTicks);
      this.animate(entity.emote2Animation, ArborixModelAnimations.emote2, ageInTicks);
      this.animate(entity.emote3Animation, ArborixModelAnimations.emote3, ageInTicks);
      this.animate(entity.emote4Animation, ArborixModelAnimations.emote4, ageInTicks);
      this.animate(entity.emote5Animation, ArborixModelAnimations.emote5, ageInTicks);
      this.animate(entity.emote6Animation, ArborixModelAnimations.emote6, ageInTicks);
      this.animate(entity.sitAnimation, ArborixModelAnimations.sit, ageInTicks);
      this.animate(entity.standAnimation, ArborixModelAnimations.stand, ageInTicks);
      this.animate(entity.startLookAnimation, ArborixModelAnimations.sit_look_start, ageInTicks);
      this.animate(entity.stopLookAnimation, ArborixModelAnimations.sit_look_end, ageInTicks);
      this.animate(entity.staggerLeftAnimation, ArborixModelAnimations.stagger_left, ageInTicks);
      this.animate(entity.staggerRightAnimation, ArborixModelAnimations.stagger_right, ageInTicks);
      this.animate(entity.eyeIdleAnimation, ArborixModelAnimations.eye_idle, ageInTicks);
      this.animate(entity.climbJumpAnimation, ArborixModelAnimations.climb_jump, ageInTicks);
      this.animate(entity.jumpAnimation, ArborixModelAnimations.jump, ageInTicks);
      this.animate(entity.fallAnimation, ArborixModelAnimations.fall, ageInTicks);
      this.animate(entity.fallToGlideAnimation, ArborixModelAnimations.fall_to_glide, ageInTicks);
      this.animate(entity.glideAnimation, ArborixModelAnimations.glide, ageInTicks);
      this.animate(entity.jumpToGlideAnimation, ArborixModelAnimations.jump_to_glide, ageInTicks);
      this.animate(entity.glideLandAnimation, ArborixModelAnimations.glide_land, ageInTicks);
      this.animate(entity.swimIdleAnimation, ArborixModelAnimations.swim_idle, ageInTicks, 1.0F);
      Map<ModelPart, BoneTransform> currentState = new HashMap<>();
      this.root().getAllParts().forEach(part -> currentState.put(part, BoneTransform.from(part)));
      AnimationBlender blender = animState.getGlobalBlender();
      float blendDuration = entity.isInstantStarting() ? 10.0F : 5.0F;
      blender.detectTransition(currentState, blendDuration, ageInTicks, this.frameAnimHash);
      blender.applyBlending(currentState, ageInTicks);
      if (!entity.isClimbJumping() && !entity.isInventoryRender) {
         this.applyProceduralLookAt(entity, ageInTicks);
         this.applyProceduralUpperBodyRotation(entity, ageInTicks);
         this.applyProceduralTailRotation(entity, ageInTicks);
         if (entity.getMountState() > 0
            && entity.getAerialState() != 4
            && entity.getAerialState() != 3
            && !entity.isSwim()
            && !entity.isClimbing()
            && !entity.isLedgeCresting()
            && !entity.isClimbJumping()
            && entity.getAerialState() != 1) {
            this.applyProceduralBodyRotation(entity, ageInTicks);
         }

         if (entity.getAerialState() == 0) {
            this.applyProceduralStepTorsoRotation(entity, ageInTicks);
         }

         this.applyProceduralGlidingBodyRotation(entity, ageInTicks);
         if (entity.isSwim()) {
            this.applyProceduralSwimming(entity, ageInTicks);
         }
      }
   }

   private void applyProceduralLookAt(ArborixEntity entity, float ageInTicks) {
      float STIFFNESS = 0.01F;
      float DAMPING = 0.65F;
      float[] yawWeights;
      float[] pitchWeights;
      float[] rollWeights;
      if (entity.getBehaviorState() != ArborixEntity.BehaviorState.SIT) {
         yawWeights = new float[]{0.1F, 0.2F, 0.3F, 0.4F};
         pitchWeights = new float[]{0.0F, 0.1F, 0.4F, 0.5F};
         rollWeights = new float[]{0.1F, 0.1F, 0.5F, 0.3F};
      } else {
         yawWeights = new float[]{0.0F, 0.2F, 0.3F, 0.4F};
         pitchWeights = new float[]{0.0F, 0.1F, 0.4F, 0.5F};
         rollWeights = new float[]{0.0F, 0.1F, 0.5F, 0.3F};
      }

      float targetYaw = 0.0F;
      float targetPitch = 0.0F;
      float targetRoll = 0.0F;
      if (entity.isLookingAt()) {
         Vec3 targetPos = entity.getLookAtPos();
         double dx = targetPos.x - entity.getX();
         double dy = targetPos.y - entity.getEyeY() - 1.0;
         double dz = targetPos.z - entity.getZ();
         double dist = Math.sqrt(dx * dx + dz * dz);
         float globalPitch = (float)(-(Math.atan2(dy, dist) * (180.0 / Math.PI)));
         float globalYaw = (float)(Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
         float localYaw = Mth.wrapDegrees(globalYaw - entity.yBodyRot);
         float localPitch = Mth.wrapDegrees(globalPitch - entity.getXRot());
         if (entity.getMountState() > 0) {
            float runPitchOffset = -20.0F;
            float runYawOffset = 0.0F;
            localPitch += runPitchOffset;
            localYaw += runYawOffset;
            float rollFactor = 0.8F;
            targetRoll = -localYaw * rollFactor;
         }

         float maxYaw = 100.0F;
         float maxPitch = 60.0F;
         targetYaw = Mth.clamp(localYaw, -maxYaw, maxYaw);
         targetPitch = Mth.clamp(localPitch, -maxPitch, maxPitch);
      }

      ModelPart[] parts = new ModelPart[]{this.chest, this.neck1, this.neck2, this.head};

      for (int i = 0; i < 4; i++) {
         entity.lookAtYawRotators[i].update(targetYaw * yawWeights[i], 0.01F, 0.65F);
         entity.lookAtPitchRotators[i].update(targetPitch * pitchWeights[i], 0.01F, 0.65F);
         entity.lookAtRollRotators[i].update(targetRoll * rollWeights[i], 0.01F, 0.65F);
         parts[i].yRot = parts[i].yRot + entity.lookAtYawRotators[i].getValue() * (float) (Math.PI / 180.0);
         parts[i].xRot = parts[i].xRot + entity.lookAtPitchRotators[i].getValue() * (float) (Math.PI / 180.0);
         parts[i].zRot = parts[i].zRot + entity.lookAtRollRotators[i].getValue() * (float) (Math.PI / 180.0);
      }
   }

   private void applyProceduralStepTorsoRotation(ArborixEntity entity, float ageInTicks) {
      float STIFFNESS = 0.001F;
      float DAMPING = 0.75F;
      float VERTICAL_BEND_FACTOR = -20.0F;
      float MAX_VERTICAL_VELOCITY = 5.0F;
      float verticalVelocity = (float)(entity.getY() - entity.yo);
      float clampedVerticalVelocity = Mth.clamp(verticalVelocity, -5.0F, 5.0F);
      float torsoVerticalBendAngle = clampedVerticalVelocity * -20.0F;
      entity.torsoRotator.update(torsoVerticalBendAngle, STIFFNESS, 0.75F);
      this.torso.xRot = this.torso.xRot + entity.torsoRotator.getValue() * (float) (Math.PI / 180.0);
   }

   private void applyProceduralUpperBodyRotation(ArborixEntity entity, float ageInTicks) {
      float STIFFNESS = 0.04F;
      float DAMPING = 0.7F;
      float BEND_FACTOR = 2.0F;
      float MAX_TURN_VELOCITY = 20.0F;
      if (entity.isEmotePlaying() || entity.isLookingAt()) {
         BEND_FACTOR = 0.0F;
      }

      if (entity.isPivoting()) {
         BEND_FACTOR *= 0.5F;
      }

      float[] bendDistribution = new float[]{entity.getAerialState() != 4 ? 0.15F : 2.0F, 0.35F, 0.5F, 0.9F};
      float turnVelocity = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -20.0F, 20.0F);

      for (int i = 0; i < entity.upperBodyRotators.length; i++) {
         float targetBendAngle = clampedTurnVelocity * BEND_FACTOR * bendDistribution[i];
         entity.upperBodyRotators[i].update(targetBendAngle, 0.04F, 0.7F);
      }

      this.chest.yRot = this.chest.yRot + entity.upperBodyRotators[0].getValue() * (float) (Math.PI / 180.0);
      this.neck1.yRot = this.neck1.yRot + entity.upperBodyRotators[1].getValue() * (float) (Math.PI / 180.0);
      this.neck2.yRot = this.neck2.yRot + entity.upperBodyRotators[2].getValue() * (float) (Math.PI / 180.0);
      this.head.yRot = this.head.yRot + entity.upperBodyRotators[3].getValue() * (float) (Math.PI / 180.0);
   }

   private void applyProceduralTailRotation(ArborixEntity entity, float ageInTicks) {
      float BASE_STIFFNESS = 0.03F;
      float TIP_STIFFNESS = 0.02F;
      float DAMPING = 0.65F;
      float BEND_FACTOR = -1.25F;
      float MAX_TURN_VELOCITY = 25.0F;
      float CHAIN_AMPLIFICATION = 1.2F;
      float turnVelocity = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -25.0F, 25.0F);
      float[] prevRotations = new float[entity.tailRotators.length];

      for (int k = 0; k < entity.tailRotators.length; k++) {
         prevRotations[k] = entity.tailRotators[k].getValue();
      }

      for (int i = 0; i < entity.tailRotators.length; i++) {
         float targetBendAngle;
         if (i == 0) {
            targetBendAngle = clampedTurnVelocity * -1.25F;
         } else {
            targetBendAngle = prevRotations[i - 1] * 1.2F;
         }

         float progress = (float)i / (float)(entity.tailRotators.length - 1);
         float currentStiffness = Mth.lerp(progress, 0.03F, 0.02F);
         float currentDamping = 0.65F + progress * 0.1F;
         entity.tailRotators[i].update(targetBendAngle, currentStiffness, currentDamping);
      }

      ModelPart[] tailParts = new ModelPart[]{this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6, this.tail7};

      for (int i = 0; i < tailParts.length && i < entity.tailRotators.length; i++) {
         float rotationRad = entity.tailRotators[i].getValue() * (float) (Math.PI / 180.0);
         tailParts[i].yRot += rotationRad;
         float tiltFactor = (float)(i + 1) * 0.05F;
         tailParts[i].xRot = tailParts[i].xRot + Math.abs(rotationRad) * tiltFactor;
         tailParts[i].zRot += rotationRad * 0.2F;
      }
   }

   private void applyProceduralBodyRotation(ArborixEntity entity, float ageInTicks) {
      float STIFFNESS = 0.01F;
      float DAMPING = 0.75F;
      float BEND_FACTOR = 0.75F;
      float VERTICAL_BEND_FACTOR = -20.0F;
      float MAX_TURN_VELOCITY = 20.0F;
      float MAX_VERTICAL_VELOCITY = 2.0F;
      if (entity.isPivoting()) {
         BEND_FACTOR = 0.0F;
         VERTICAL_BEND_FACTOR = 0.0F;
      }

      float verticalVelocity = (float)(entity.getY() - entity.yo);
      float clampedVerticalVelocity = Mth.clamp(verticalVelocity, -2.0F, 2.0F);
      float turnVelocity = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -20.0F, 20.0F);
      float mountInfluence = Math.min(entity.getMountStateGradient(), 1.0F);
      float bodyTurnBendAngle = clampedTurnVelocity * BEND_FACTOR * mountInfluence;
      float torsoVerticalBendAngle = clampedVerticalVelocity * VERTICAL_BEND_FACTOR;
      entity.bodyRotator.update(bodyTurnBendAngle * 2.0F, STIFFNESS * 0.75F, 0.75F);
      entity.torsoRotator.update(torsoVerticalBendAngle, STIFFNESS, 0.75F);
      this.torso.xRot = this.torso.xRot + entity.torsoRotator.getValue() * (float) (Math.PI / 180.0);
      this.body.zRot = this.body.zRot - entity.bodyRotator.getValue() * (float) (Math.PI / 180.0);
   }

   private void applyProceduralGlidingBodyRotation(ArborixEntity entity, float ageInTicks) {
      float STIFFNESS = 0.005F;
      float DAMPING = 0.75F;
      float BEND_FACTOR = 7.0F;
      float MAX_TURN_VELOCITY = 20.0F;
      if (entity.getAerialState() != 4 && entity.getAerialState() != 3) {
         BEND_FACTOR = 0.0F;
      }

      float turnVelocity = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
      float clampedTurnVelocity = Mth.clamp(turnVelocity, -20.0F, 20.0F);
      float targetBendAngle = clampedTurnVelocity * BEND_FACTOR;
      entity.bodyRotator.update(targetBendAngle, STIFFNESS, 0.75F);
      entity.leftArmRotator.update(targetBendAngle, STIFFNESS * 0.75F, 0.75F);
      entity.rightArmRotator.update(targetBendAngle, STIFFNESS * 0.75F, 0.75F);
      entity.rightLegRotator.update(-targetBendAngle, STIFFNESS, 0.75F);
      entity.leftLegRotator.update(-targetBendAngle, STIFFNESS, 0.75F);
      this.left_arm.zRot = this.left_arm.zRot - entity.leftArmRotator.getValue() * (float) (Math.PI / 180.0);
      this.right_arm.zRot = this.right_arm.zRot - entity.rightArmRotator.getValue() * (float) (Math.PI / 180.0);
      this.right_leg.zRot = this.right_leg.zRot - entity.rightLegRotator.getValue() * 1.2F * (float) (Math.PI / 180.0);
      this.left_leg.zRot = this.left_leg.zRot - entity.leftLegRotator.getValue() * 1.2F * (float) (Math.PI / 180.0);
      this.body.zRot = this.body.zRot - entity.bodyRotator.getValue() * (float) (Math.PI / 180.0);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.root;
   }

   public ModelPart getChest() {
      return this.chest;
   }

   private void applyProceduralSwimming(ArborixEntity entity, float ageInTicks) {
      float STIFFNESS = 0.04F;
      float DAMPING = 0.75F;
      float VERTICAL_BEND_FACTOR = -20.0F;
      float MAX_VERTICAL_VELOCITY = 4.0F;
      float[] segmentFollowFactors = new float[]{1.0F, 1.0F, 1.0F, 1.0F, 0.85F, 0.85F, 0.85F, 0.85F, 0.85F, 0.85F, 0.85F};
      ArborixAnimationState animState = entity.getAnimationState();
      SmoothRotator[] swimPitchRotators = animState.getSwimPitchRotators();
      float verticalVelocity = (float)(entity.getY() - entity.yo);
      float clampedVerticalVelocity = Mth.clamp(verticalVelocity, -4.0F, 4.0F);
      float targetPitchAngle = clampedVerticalVelocity * -20.0F;

      for (int i = 0; i < swimPitchRotators.length; i++) {
         float bonePitchTarget;
         if (i < 4) {
            bonePitchTarget = targetPitchAngle * (0.3F + (float)i * 0.3F);
         } else {
            bonePitchTarget = swimPitchRotators[i - 1].getValue() * segmentFollowFactors[i];
         }

         float segmentStiffness = 0.04F / (1.0F + (float)(i - 3) * 0.15F);
         float segmentDamping = 0.75F + (float)(i - 3) * 0.02F;
         swimPitchRotators[i].update(bonePitchTarget, segmentStiffness, segmentDamping);
      }

      float torsoRotationRad = swimPitchRotators[0].getValue() * 10.0F * (float) (Math.PI / 180.0);
      this.torso.xRot += torsoRotationRad;
      ModelPart[] upperBodyParts = new ModelPart[]{this.chest, this.neck1, this.neck2, this.head};

      for (int i = 0; i < upperBodyParts.length; i++) {
         float rotationRad = swimPitchRotators[i].getValue() * (float) (Math.PI / 180.0);
         upperBodyParts[i].xRot += rotationRad;
      }

      ModelPart[] tailParts = new ModelPart[]{this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6, this.tail7};

      for (int i = 0; i < tailParts.length; i++) {
         float rotationRad = swimPitchRotators[i + 4].getValue() * (float) (Math.PI / 180.0);
         tailParts[i].xRot += rotationRad;
      }
   }

   public Optional<ModelPart> getAnyDescendantWithName(String name) {
      return this.partCache.computeIfAbsent(name, x$0 -> super.getAnyDescendantWithName(x$0));
   }
}
