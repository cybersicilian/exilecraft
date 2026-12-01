package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.animations.IgnathosModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.BoneTransform;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class IgnathosModel<T extends IgnathosEntity> extends HierarchicalModel<T> {
   private static final Vector3f TEMP_ANIMATION_VECTOR = new Vector3f();
   private long frameAnimHash = 0L;
   private int frameAnimBit = 0;
   private final ModelPart root;
   private final ModelPart torso;
   private final ModelPart stomach;
   private final ModelPart chest;
   private final ModelPart lower_neck;
   private final ModelPart upper_neck;
   private final ModelPart head;
   private final ModelPart feather4;
   private final ModelPart feather5;
   private final ModelPart feather12;
   private final ModelPart feather6;
   private final ModelPart jaw;
   private final ModelPart left_pupil;
   private final ModelPart left_eyelid;
   private final ModelPart feather2;
   private final ModelPart feather3;
   private final ModelPart feather7;
   private final ModelPart feather8;
   private final ModelPart right_eyelid;
   private final ModelPart right_pupil;
   private final ModelPart right_arm;
   private final ModelPart right_forearm;
   private final ModelPart right_finger_1;
   private final ModelPart right_finger_3;
   private final ModelPart right_finger_2;
   private final ModelPart left_arm;
   private final ModelPart left_forearm;
   private final ModelPart left_finger_1;
   private final ModelPart left_finger_3;
   private final ModelPart left_finger_2;
   private final ModelPart block;
   private final ModelPart hip;
   private final ModelPart tail1;
   private final ModelPart tail2;
   private final ModelPart tail3;
   private final ModelPart tail4;
   private final ModelPart tail5;
   private final ModelPart tail6;
   private final ModelPart right_leg;
   private final ModelPart right_knee;
   private final ModelPart right_ankle;
   private final ModelPart right_foot;
   private final ModelPart right_toe_2;
   private final ModelPart right_toe_3;
   private final ModelPart right_toe_1;
   private final ModelPart left_leg;
   private final ModelPart left_knee;
   private final ModelPart left_ankle;
   private final ModelPart left_foot;
   private final ModelPart left_toe_2;
   private final ModelPart left_toe_3;
   private final ModelPart left_toe_1;
   private static final float F_SPRING = 0.7F;
   private static final float F_DAMP = 0.1F;
   private static final float F_MAX = 0.5F;
   private static final float F_YAW_BODY = 0.35F;
   private static final float F_YAW_ANIM = 0.45F;
   private static final float F_PIT_ANIM = 0.45F;
   private static final float F_FWD = 0.2F;
   private static final float F_LAT = 0.15F;
   private static final float F_VERT = 0.1F;
   private static final HashMap<UUID, IgnathosModel.FeatherPhysics> featherPhysicsMap = new HashMap<>();
   private final Map<String, Optional<ModelPart>> partCache = new HashMap<>();

   public IgnathosModel(ModelPart root) {
      this.root = root.getChild("root");
      this.torso = this.root.getChild("torso");
      this.stomach = this.torso.getChild("stomach");
      this.chest = this.stomach.getChild("chest");
      this.lower_neck = this.chest.getChild("lower_neck");
      this.upper_neck = this.lower_neck.getChild("upper_neck");
      this.head = this.upper_neck.getChild("head");
      this.feather4 = this.head.getChild("feather4");
      this.feather5 = this.head.getChild("feather5");
      this.feather12 = this.head.getChild("feather12");
      this.feather6 = this.head.getChild("feather6");
      this.jaw = this.head.getChild("jaw");
      this.left_pupil = this.head.getChild("left_pupil");
      this.left_eyelid = this.head.getChild("left_eyelid");
      this.feather2 = this.head.getChild("feather2");
      this.feather3 = this.head.getChild("feather3");
      this.feather7 = this.head.getChild("feather7");
      this.feather8 = this.head.getChild("feather8");
      this.right_eyelid = this.head.getChild("right_eyelid");
      this.right_pupil = this.head.getChild("right_pupil");
      this.right_arm = this.chest.getChild("right_arm");
      this.right_forearm = this.right_arm.getChild("right_forearm");
      this.right_finger_1 = this.right_forearm.getChild("right_finger_1");
      this.right_finger_3 = this.right_forearm.getChild("right_finger_3");
      this.right_finger_2 = this.right_forearm.getChild("right_finger_2");
      this.left_arm = this.chest.getChild("left_arm");
      this.left_forearm = this.left_arm.getChild("left_forearm");
      this.left_finger_1 = this.left_forearm.getChild("left_finger_1");
      this.left_finger_3 = this.left_forearm.getChild("left_finger_3");
      this.left_finger_2 = this.left_forearm.getChild("left_finger_2");
      this.block = this.left_forearm.getChild("block");
      this.hip = this.torso.getChild("hip");
      this.tail1 = this.hip.getChild("tail1");
      this.tail2 = this.tail1.getChild("tail2");
      this.tail3 = this.tail2.getChild("tail3");
      this.tail4 = this.tail3.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
      this.right_leg = this.hip.getChild("right_leg");
      this.right_knee = this.right_leg.getChild("right_knee");
      this.right_ankle = this.right_knee.getChild("right_ankle");
      this.right_foot = this.right_ankle.getChild("right_foot");
      this.right_toe_2 = this.right_foot.getChild("right_toe_2");
      this.right_toe_3 = this.right_foot.getChild("right_toe_3");
      this.right_toe_1 = this.right_foot.getChild("right_toe_1");
      this.left_leg = this.hip.getChild("left_leg");
      this.left_knee = this.left_leg.getChild("left_knee");
      this.left_ankle = this.left_knee.getChild("left_ankle");
      this.left_foot = this.left_ankle.getChild("left_foot");
      this.left_toe_2 = this.left_foot.getChild("left_toe_2");
      this.left_toe_3 = this.left_foot.getChild("left_toe_3");
      this.left_toe_1 = this.left_foot.getChild("left_toe_1");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, -14.0F, -12.0F));
      PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.0F, 0.0F, 0.2618F, 0.0F, 0.0F));
      PartDefinition stomach = torso.addOrReplaceChild(
         "stomach",
         CubeListBuilder.create().texOffs(53, 65).addBox(-4.0F, -3.5F, -17.5F, 8.0F, 16.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, -3.5F, 8.5F)
      );
      PartDefinition chest = stomach.addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.0F, -15.0F, 0.1745F, 0.0F, 0.0F));
      PartDefinition cube_r1 = chest.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(24, 55).addBox(-5.0F, -12.5F, -12.5F, 10.0F, 16.0F, 15.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 8.0F, -2.0F, -0.6981F, 0.0F, 0.0F)
      );
      PartDefinition lower_neck = chest.addOrReplaceChild("lower_neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -4.3562F, -5.9586F, 0.0873F, 0.0F, 0.0F));
      PartDefinition cube_r2 = lower_neck.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(50, 32).addBox(-4.0F, -11.5F, -10.5F, 8.0F, 10.0F, 12.0F, new CubeDeformation(0.1F)),
         PartPose.offsetAndRotation(0.0F, 4.0F, -6.0F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition upper_neck = lower_neck.addOrReplaceChild(
         "upper_neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -8.2255F, -5.5389F, -1.0908F, 0.0F, 0.0F)
      );
      PartDefinition cube_r3 = upper_neck.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(0, 53)
            .addBox(-3.0F, 4.0F, -4.5F, 6.0F, 3.0F, 13.0F, new CubeDeformation(0.0F))
            .texOffs(116, 16)
            .addBox(0.0F, -6.0F, -8.5F, 0.0F, 7.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(0, 33)
            .addBox(-4.0F, -1.0F, -7.5F, 8.0F, 5.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -5.8251F, -0.4805F, -0.829F, 0.0F, 0.0F)
      );
      PartDefinition head = upper_neck.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(31, 26)
            .addBox(-3.0F, -4.0F, -6.0F, 6.0F, 8.0F, 9.0F, new CubeDeformation(0.01F))
            .texOffs(116, 4)
            .addBox(0.0F, -10.0F, -7.0F, 0.0F, 14.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.6174F, -7.8718F, 0.5672F, 0.0F, 0.0F)
      );
      PartDefinition cube_r4 = head.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create()
            .texOffs(16, 0)
            .mirror()
            .addBox(-2.233F, -1.4232F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.5F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.4F, -0.0642F, -5.2365F, 1.5708F, 1.0472F, 0.0F)
      );
      PartDefinition cube_r5 = head.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(20, 8).mirror().addBox(-1.0F, -1.5F, -9.0F, 3.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-2.0F, 1.5F, -6.0F, 0.0F, -0.1309F, 0.0017F)
      );
      PartDefinition cube_r6 = head.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create()
            .texOffs(51, 0)
            .mirror()
            .addBox(-2.0F, 0.0F, -9.0F, 2.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(67, 7)
            .mirror()
            .addBox(-2.0F, 3.0F, -7.0F, 2.0F, 2.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-3.0F, -4.0F, 3.0F, 0.0F, -0.1309F, 0.0F)
      );
      PartDefinition cube_r7 = head.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(34, 8).mirror().addBox(0.0F, -1.5F, 0.0F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-2.7304F, 1.5F, -8.1134F, 0.0F, 0.0873F, 0.0F)
      );
      PartDefinition cube_r8 = head.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create()
            .texOffs(23, 20)
            .mirror()
            .addBox(0.0F, 1.0F, 3.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(49, 13)
            .mirror()
            .addBox(0.0F, -2.0F, 0.0F, 2.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-3.8081F, 2.9F, -6.1841F, 0.0F, -0.0873F, 0.0F)
      );
      PartDefinition cube_r9 = head.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(20, 8).addBox(-2.0F, -1.5F, -9.0F, 3.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, 1.5F, -6.0F, 0.0F, 0.1309F, -0.0017F)
      );
      PartDefinition cube_r10 = head.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(51, 0)
            .addBox(0.0F, 0.0F, -9.0F, 2.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
            .texOffs(66, 6)
            .addBox(0.0F, 3.0F, -7.0F, 2.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, -4.0F, 3.0F, 0.0F, 0.1309F, 0.0F)
      );
      PartDefinition cube_r11 = head.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(16, 0).addBox(-0.767F, -1.4232F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.5F)),
         PartPose.offsetAndRotation(2.4F, -0.0642F, -5.2365F, 1.5708F, -1.0472F, 0.0F)
      );
      PartDefinition cube_r12 = head.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create()
            .texOffs(41, 0)
            .addBox(-3.0F, 0.0F, -3.0F, 6.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(27, 0)
            .addBox(-2.5F, 0.0F, -5.0F, 5.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -4.0F, -6.0F, 1.0908F, 0.0F, 0.0F)
      );
      PartDefinition cube_r13 = head.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(34, 8).addBox(-3.0F, -1.5F, 0.0F, 3.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.7304F, 1.5F, -8.1134F, 0.0F, -0.0873F, 0.0F)
      );
      PartDefinition cube_r14 = head.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(0, 2).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 2.2F, -14.9F, -0.3185F, 0.3035F, 0.7363F)
      );
      PartDefinition cube_r15 = head.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create()
            .texOffs(23, 20)
            .addBox(-2.0F, 1.0F, 3.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(49, 13)
            .addBox(-2.0F, -2.0F, 0.0F, 2.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.8081F, 2.9F, -6.1841F, 0.0F, 0.0873F, 0.0F)
      );
      PartDefinition feather4 = head.addOrReplaceChild(
         "feather4",
         CubeListBuilder.create().texOffs(79, 0).addBox(-3.0F, -13.0F, 0.0F, 5.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, -4.0F, -6.0F, -0.546F, 0.1623F, 0.2599F)
      );
      PartDefinition feather5 = head.addOrReplaceChild(
         "feather5",
         CubeListBuilder.create().texOffs(90, 0).addBox(-2.0F, -11.0F, 0.0F, 4.0F, 11.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, -4.0F, -3.0F, -0.7078F, 0.2195F, 0.3271F)
      );
      PartDefinition feather12 = head.addOrReplaceChild(
         "feather12",
         CubeListBuilder.create().texOffs(108, 0).addBox(0.0F, -9.0F, 0.75F, 4.0F, 9.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.3041F, -1.8453F, -1.3327F, -0.8454F, -0.1671F, 1.2101F)
      );
      PartDefinition feather6 = head.addOrReplaceChild(
         "feather6",
         CubeListBuilder.create().texOffs(99, 0).addBox(-2.0F, -9.0F, 0.0F, 4.0F, 9.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, -4.0F, 1.0F, -0.9646F, 0.4561F, 0.4587F)
      );
      PartDefinition jaw = head.addOrReplaceChild(
         "jaw",
         CubeListBuilder.create().texOffs(0, 26).addBox(0.0F, -0.5F, -3.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offset(-3.0F, 4.5F, -3.0F)
      );
      PartDefinition cube_r16 = jaw.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(38, 19).mirror().addBox(0.0F, 1.0F, 0.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-0.8081F, -1.6F, -3.1841F, 0.0F, -0.0873F, 0.0F)
      );
      PartDefinition cube_r17 = jaw.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create().texOffs(4, 13).mirror().addBox(0.0F, -1.5F, -9.0F, 3.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0F, 1.0F, -3.0F, 0.0F, -0.1745F, -0.0017F)
      );
      PartDefinition cube_r18 = jaw.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(38, 19).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(6.8081F, -1.6F, -3.1841F, 0.0F, 0.0873F, 0.0F)
      );
      PartDefinition cube_r19 = jaw.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create().texOffs(0, 13).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, 1.0142F, -11.0F, 0.2519F, 0.2443F, -0.7543F)
      );
      PartDefinition cube_r20 = jaw.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create().texOffs(4, 13).addBox(-3.0F, -1.5F, -9.0F, 3.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(6.0F, 1.0F, -3.0F, 0.0F, 0.1745F, 0.0017F)
      );
      PartDefinition left_pupil = head.addOrReplaceChild(
         "left_pupil", CubeListBuilder.create(), PartPose.offsetAndRotation(3.6026F, -0.0642F, -5.1999F, 0.0F, 0.5236F, 0.0F)
      );
      PartDefinition cube_r21 = left_pupil.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create().texOffs(20, 8).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.0866F, 0.0F, 0.05F, 0.0F, -1.5708F, 1.5708F)
      );
      PartDefinition left_eyelid = head.addOrReplaceChild("left_eyelid", CubeListBuilder.create(), PartPose.offset(3.1196F, -1.0642F, -4.8633F));
      PartDefinition cube_r22 = left_eyelid.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create().texOffs(3, 71).addBox(-1.5F, -1.6F, -1.5F, 3.0F, 2.0F, 2.0F, new CubeDeformation(-0.48F)),
         PartPose.offsetAndRotation(-0.5196F, 0.0F, 0.3F, 1.5708F, -1.0472F, 0.0F)
      );
      PartDefinition feather2 = head.addOrReplaceChild(
         "feather2",
         CubeListBuilder.create().texOffs(79, 0).mirror().addBox(-2.0F, -13.0F, 0.0F, 5.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-2.0F, -4.0F, -6.0F, -0.546F, -0.1623F, -0.2599F)
      );
      PartDefinition feather3 = head.addOrReplaceChild(
         "feather3",
         CubeListBuilder.create().texOffs(90, 0).mirror().addBox(-2.0F, -11.0F, 0.0F, 4.0F, 11.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-2.0F, -4.0F, -3.0F, -0.7078F, -0.2195F, -0.3271F)
      );
      PartDefinition feather7 = head.addOrReplaceChild(
         "feather7",
         CubeListBuilder.create().texOffs(108, 0).mirror().addBox(-4.0F, -9.0F, 0.75F, 4.0F, 9.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-4.3041F, -1.8453F, -1.3327F, -0.8454F, 0.1671F, -1.2101F)
      );
      PartDefinition feather8 = head.addOrReplaceChild(
         "feather8",
         CubeListBuilder.create().texOffs(99, 0).mirror().addBox(-2.0F, -9.0F, 0.0F, 4.0F, 9.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(-2.0F, -4.0F, 1.0F, -0.9646F, -0.4561F, -0.4587F)
      );
      PartDefinition right_eyelid = head.addOrReplaceChild("right_eyelid", CubeListBuilder.create(), PartPose.offset(-2.7F, -1.0642F, -4.5633F));
      PartDefinition cube_r23 = right_eyelid.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create()
            .texOffs(3, 71)
            .mirror()
            .addBox(-2.233F, -1.4232F, -0.5F, 3.0F, 2.0F, 2.0F, new CubeDeformation(-0.48F))
            .mirror(false),
         PartPose.offsetAndRotation(0.3F, 1.0F, -0.6732F, 1.5708F, 1.0472F, 0.0F)
      );
      PartDefinition right_pupil = head.addOrReplaceChild(
         "right_pupil", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.6026F, -0.0642F, -5.1999F, 0.0F, -0.5236F, 0.0F)
      );
      PartDefinition cube_r24 = right_pupil.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create().texOffs(20, 8).mirror().addBox(-0.5F, 0.0F, -0.5F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0866F, 0.0F, 0.05F, 0.0F, 1.5708F, -1.5708F)
      );
      PartDefinition right_arm = chest.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create().texOffs(91, 38).addBox(-2.5F, -4.0F, -2.0F, 4.0F, 16.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(6.5F, 2.5F, -4.5F, -0.3611F, 0.4F, -0.2727F)
      );
      PartDefinition right_forearm = right_arm.addOrReplaceChild(
         "right_forearm",
         CubeListBuilder.create()
            .texOffs(79, 25)
            .addBox(-2.0F, -4.0F, -1.0F, 3.0F, 13.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(69, 21)
            .addBox(-1.0F, 9.0F, -1.0F, 2.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.5F, 12.0F, -2.0F, -1.0257F, 0.2909F, -0.4418F)
      );
      PartDefinition right_finger_1 = right_forearm.addOrReplaceChild(
         "right_finger_1",
         CubeListBuilder.create()
            .texOffs(107, 24)
            .addBox(-1.25F, -0.75F, -2.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(109, 17)
            .addBox(-1.25F, 6.25F, -1.0F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.25F, 11.75F, 4.0F, 0.6199F, 0.1824F, 0.5521F)
      );
      PartDefinition right_finger_3 = right_forearm.addOrReplaceChild(
         "right_finger_3",
         CubeListBuilder.create()
            .texOffs(98, 24)
            .addBox(-1.25F, -0.75F, -2.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(102, 17)
            .addBox(-1.25F, 6.25F, -1.0F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.25F, 11.75F, 2.0F, 0.2182F, 0.0F, 0.7418F)
      );
      PartDefinition right_finger_2 = right_forearm.addOrReplaceChild(
         "right_finger_2",
         CubeListBuilder.create()
            .texOffs(107, 24)
            .addBox(-1.25F, -0.75F, 0.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(109, 17)
            .addBox(-1.25F, 6.25F, 1.0F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.25F, 11.75F, -2.0F, -0.1549F, 0.5328F, 0.9229F)
      );
      PartDefinition left_arm = chest.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create()
            .texOffs(91, 38)
            .mirror()
            .addBox(-1.5F, -4.0F, -2.0F, 4.0F, 16.0F, 6.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-6.5F, 2.5F, -4.5F, -0.3611F, -0.4F, 0.2727F)
      );
      PartDefinition left_forearm = left_arm.addOrReplaceChild(
         "left_forearm",
         CubeListBuilder.create()
            .texOffs(79, 25)
            .mirror()
            .addBox(-1.0F, -4.0F, -1.0F, 3.0F, 13.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(69, 21)
            .mirror()
            .addBox(-1.0F, 9.0F, -1.0F, 2.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.5F, 12.0F, -2.0F, -1.0257F, -0.2909F, 0.4418F)
      );
      PartDefinition left_finger_1 = left_forearm.addOrReplaceChild(
         "left_finger_1",
         CubeListBuilder.create()
            .texOffs(107, 24)
            .mirror()
            .addBox(-0.75F, -0.75F, -2.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(109, 17)
            .mirror()
            .addBox(-1.75F, 6.25F, -1.0F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-1.25F, 11.75F, 4.0F, 0.6199F, -0.1824F, -0.5521F)
      );
      PartDefinition left_finger_3 = left_forearm.addOrReplaceChild(
         "left_finger_3",
         CubeListBuilder.create()
            .texOffs(98, 24)
            .mirror()
            .addBox(-0.75F, -0.75F, -2.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(102, 17)
            .mirror()
            .addBox(-1.75F, 6.25F, -1.0F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-1.25F, 11.75F, 2.0F, 0.2182F, 0.0F, -0.7418F)
      );
      PartDefinition left_finger_2 = left_forearm.addOrReplaceChild(
         "left_finger_2",
         CubeListBuilder.create()
            .texOffs(107, 24)
            .mirror()
            .addBox(-0.75F, -0.75F, 0.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(109, 17)
            .mirror()
            .addBox(-1.75F, 6.25F, 1.0F, 3.0F, 6.0F, 0.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-1.25F, 11.75F, -2.0F, -0.1549F, -0.5328F, -0.9229F)
      );
      PartDefinition block = left_forearm.addOrReplaceChild("block", CubeListBuilder.create(), PartPose.offset(0.0F, 10.0F, 0.0F));
      PartDefinition hip = torso.addOrReplaceChild("hip", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -3.5F, 8.5F, -0.3927F, 0.0F, 0.0F));
      PartDefinition cube_r25 = hip.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(17, 89).addBox(-5.0F, -8.5F, -7.5F, 10.0F, 19.0F, 15.0F, new CubeDeformation(0.02F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, 5.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition tail1 = hip.addOrReplaceChild(
         "tail1",
         CubeListBuilder.create()
            .texOffs(92, 61)
            .addBox(-5.0F, -2.0F, -1.0F, 10.0F, 15.0F, 10.0F, new CubeDeformation(0.01F))
            .texOffs(90, -2)
            .addBox(0.0F, -4.0F, -3.0F, 0.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -5.3619F, 10.5969F, 0.1309F, 0.0F, 0.0F)
      );
      PartDefinition tail2 = tail1.addOrReplaceChild(
         "tail2",
         CubeListBuilder.create()
            .texOffs(123, 44)
            .addBox(-5.0F, -1.0F, 0.0F, 10.0F, 11.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(119, -7)
            .addBox(0.0F, -5.0F, -1.0F, 0.0F, 5.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, 9.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail3 = tail2.addOrReplaceChild(
         "tail3",
         CubeListBuilder.create()
            .texOffs(159, 31)
            .addBox(-4.0F, -1.0F, 0.0F, 8.0F, 8.0F, 17.0F, new CubeDeformation(0.0F))
            .texOffs(154, -9)
            .addBox(0.0F, -6.0F, -1.0F, 0.0F, 6.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 15.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail4 = tail3.addOrReplaceChild(
         "tail4",
         CubeListBuilder.create()
            .texOffs(192, 39)
            .addBox(-3.0F, -1.0F, 0.0F, 6.0F, 6.0F, 18.0F, new CubeDeformation(0.0F))
            .texOffs(117, -16)
            .addBox(0.0F, -5.0F, -1.0F, 0.0F, 5.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 17.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild(
         "tail5",
         CubeListBuilder.create()
            .texOffs(165, 57)
            .addBox(-2.0F, -1.0F, 0.0F, 4.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
            .texOffs(117, -20)
            .addBox(0.0F, -3.0F, -1.0F, 0.0F, 3.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 18.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create().texOffs(192, 64).addBox(-1.0F, 0.0F, 0.0F, 2.0F, 4.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, 18.0F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition right_leg = hip.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(60, 124)
            .addBox(-3.65F, -6.0F, -7.5F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(83, 107)
            .addBox(-3.65F, 0.0F, -7.5F, 6.0F, 16.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.25F, 7.6381F, 8.0969F, -0.3922F, -0.0865F, -0.0114F)
      );
      PartDefinition right_knee = right_leg.addOrReplaceChild(
         "right_knee",
         CubeListBuilder.create()
            .texOffs(108, 99)
            .addBox(-3.0F, -4.3986F, -4.5445F, 5.0F, 11.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(128, 118)
            .addBox(-3.0F, 6.6014F, -3.5445F, 5.0F, 9.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.25F, 13.0F, -1.232F, 1.4835F, 0.0F, 0.0F)
      );
      PartDefinition right_ankle = right_knee.addOrReplaceChild(
         "right_ankle",
         CubeListBuilder.create().texOffs(135, 101).addBox(-2.5F, -2.9491F, -2.2976F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 15.6014F, -0.5445F, -1.2222F, -0.0368F, 0.0235F)
      );
      PartDefinition right_foot = right_ankle.addOrReplaceChild("right_foot", CubeListBuilder.create(), PartPose.offset(-0.5F, 8.5782F, -0.2041F));
      PartDefinition cube_r26 = right_foot.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(114, 87).addBox(0.0F, -5.0F, -5.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 3.2235F, 3.8978F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition right_toe_2 = right_foot.addOrReplaceChild(
         "right_toe_2",
         CubeListBuilder.create()
            .texOffs(131, 87)
            .addBox(-0.6014F, -1.9074F, -2.0F, 2.0F, 10.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(144, 72)
            .addBox(0.3986F, 5.0926F, -4.0F, 0.0F, 9.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 5.0F, 1.0F, -1.2969F, 0.2947F, 0.0814F)
      );
      PartDefinition right_toe_3 = right_foot.addOrReplaceChild(
         "right_toe_3",
         CubeListBuilder.create()
            .texOffs(142, 87)
            .addBox(-2.0F, -2.0F, -2.0F, 2.0F, 10.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(133, 72)
            .addBox(-1.0F, 5.0F, -4.0F, 0.0F, 9.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, 5.0F, 1.0F, -1.309F, 0.0F, 0.0F)
      );
      PartDefinition right_toe_1 = right_foot.addOrReplaceChild(
         "right_toe_1",
         CubeListBuilder.create()
            .texOffs(131, 87)
            .addBox(-1.3986F, -1.9074F, -2.0F, 2.0F, 10.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(144, 72)
            .addBox(-0.3986F, 5.0926F, -4.0F, 0.0F, 9.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, 5.0F, 1.0F, -1.2969F, -0.2947F, -0.0814F)
      );
      PartDefinition left_leg = hip.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(83, 107)
            .mirror()
            .addBox(-2.35F, 0.0F, -7.5F, 6.0F, 16.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(60, 124)
            .mirror()
            .addBox(-1.35F, -6.0F, -7.5F, 5.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-7.25F, 7.6381F, 8.0969F, -0.3922F, 0.0865F, 0.0114F)
      );
      PartDefinition left_knee = left_leg.addOrReplaceChild(
         "left_knee",
         CubeListBuilder.create()
            .texOffs(108, 99)
            .mirror()
            .addBox(-2.0F, -4.3986F, -4.5445F, 5.0F, 11.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(128, 118)
            .mirror()
            .addBox(-2.0F, 6.6014F, -3.5445F, 5.0F, 9.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.25F, 13.0F, -1.232F, 1.4835F, 0.0F, 0.0F)
      );
      PartDefinition left_ankle = left_knee.addOrReplaceChild(
         "left_ankle",
         CubeListBuilder.create()
            .texOffs(135, 101)
            .mirror()
            .addBox(-1.5F, -2.9491F, -2.2976F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, 15.6014F, -0.5445F, -1.2222F, 0.0368F, -0.0235F)
      );
      PartDefinition left_foot = left_ankle.addOrReplaceChild("left_foot", CubeListBuilder.create(), PartPose.offset(0.5F, 8.5782F, -0.2041F));
      PartDefinition cube_r27 = left_foot.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create()
            .texOffs(114, 87)
            .mirror()
            .addBox(-4.0F, -5.0F, -5.0F, 4.0F, 7.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.0F, 3.2235F, 3.8978F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition left_toe_2 = left_foot.addOrReplaceChild(
         "left_toe_2",
         CubeListBuilder.create()
            .texOffs(131, 87)
            .mirror()
            .addBox(-1.3986F, -1.9074F, -2.0F, 2.0F, 10.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(144, 72)
            .mirror()
            .addBox(-0.3986F, 5.0926F, -4.0F, 0.0F, 9.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(2.0F, 5.0F, 1.0F, -1.2969F, -0.2947F, -0.0814F)
      );
      PartDefinition left_toe_3 = left_foot.addOrReplaceChild(
         "left_toe_3",
         CubeListBuilder.create()
            .texOffs(142, 87)
            .mirror()
            .addBox(0.0F, -2.0F, -2.0F, 2.0F, 10.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(133, 72)
            .mirror()
            .addBox(1.0F, 5.0F, -4.0F, 0.0F, 9.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-1.0F, 5.0F, 1.0F, -1.309F, 0.0F, 0.0F)
      );
      PartDefinition left_toe_1 = left_foot.addOrReplaceChild(
         "left_toe_1",
         CubeListBuilder.create()
            .texOffs(131, 87)
            .mirror()
            .addBox(-0.6014F, -1.9074F, -2.0F, 2.0F, 10.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(144, 72)
            .mirror()
            .addBox(0.3986F, 5.0926F, -4.0F, 0.0F, 9.0F, 5.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-2.0F, 5.0F, 1.0F, -1.2969F, 0.2947F, 0.0814F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   public void setupAnim(IgnathosEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.frameAnimHash = 0L;
      this.frameAnimBit = 0;
      this.root().getAllParts().forEach(ModelPart::resetPose);
      boolean isTailIntact = !entity.isTailCut();
      this.tail6.visible = isTailIntact;
      this.tail5.visible = isTailIntact;
      this.tail4.visible = isTailIntact;
      float gradient = entity.getRunGradient();
      float clampedSwing = Math.min(limbSwingAmount, 1.0F);
      float walkLen = IgnathosModelAnimations.walk.lengthInSeconds();
      float runLen = IgnathosModelAnimations.run.lengthInSeconds();
      float syncFactor = runLen / walkLen;
      this.animateWalk(IgnathosModelAnimations.walk, limbSwing, limbSwingAmount, 1.5F, 1.0F - gradient);
      this.animateWalk(IgnathosModelAnimations.run, limbSwing, limbSwingAmount, 2.0F * syncFactor, gradient);
      this.animate(entity.rightSwipeAnimation, IgnathosModelAnimations.swipe, ageInTicks, 1.0F);
      this.animate(entity.turnLeftAnimation, IgnathosModelAnimations.turn_left, ageInTicks, 1.0F);
      this.animate(entity.turnRightAnimation, IgnathosModelAnimations.turn_right, ageInTicks, 1.0F);
      this.animate(entity.turnRightEndAnimation, IgnathosModelAnimations.turn_right_end, ageInTicks, 1.0F);
      this.animate(entity.turnLeftEndAnimation, IgnathosModelAnimations.turn_left_end, ageInTicks, 1.0F);
      this.animate(entity.dashRightAnimation, IgnathosModelAnimations.dash_right, ageInTicks, 1.0F);
      this.animate(entity.dashLeftAnimation, IgnathosModelAnimations.dash_left, ageInTicks, 1.0F);
      this.animate(entity.dashLeftEndAnimation, IgnathosModelAnimations.dash_left_end, ageInTicks, 1.0F);
      this.animate(entity.dashRightEndAnimation, IgnathosModelAnimations.dash_right_end, ageInTicks, 1.0F);
      this.animate(entity.stompAnimation, IgnathosModelAnimations.stomp, ageInTicks, 1.0F);
      this.animate(entity.leftSwipeAnimation, IgnathosModelAnimations.left_swipe, ageInTicks, 1.0F);
      this.animate(entity.legSwipesAnimation, IgnathosModelAnimations.leg_swipes, ageInTicks, 1.0F);
      this.animate(entity.biteAnimation, IgnathosModelAnimations.bite, ageInTicks, 1.0F);
      this.animate(entity.tailSwipeAnimation, IgnathosModelAnimations.tailswipe, ageInTicks, 1.0F);
      this.animate(entity.fuelHeight1Animation, IgnathosModelAnimations.fuel_height1, ageInTicks, 1.0F);
      this.animate(entity.fuelLookAnimation, IgnathosModelAnimations.fuel_look, ageInTicks, 1.0F);
      this.animate(entity.fuelEatAnimation, IgnathosModelAnimations.fuel_eat, ageInTicks, 1.0F);
      this.animate(entity.fuelHeight2Animation, IgnathosModelAnimations.fuel_height2, ageInTicks, 1.0F);
      this.animate(entity.fuelHeight0Animation, IgnathosModelAnimations.fuel_height0, ageInTicks, 1.0F);
      this.animate(entity.roarAnimation, IgnathosModelAnimations.roar, ageInTicks, 1.0F);
      this.animate(entity.igniteAnimation, IgnathosModelAnimations.ignite, ageInTicks, 1.0F);
      this.animate(entity.spitAnimation, IgnathosModelAnimations.spit, ageInTicks, 1.0F);
      this.animate(entity.chargeAnimation, IgnathosModelAnimations.charge, ageInTicks, 1.0F);
      this.animate(entity.chargeSlideAnimation, IgnathosModelAnimations.charge_slide, ageInTicks, 1.0F);
      this.animate(entity.repositionFrontAnimation, IgnathosModelAnimations.reposition_front, ageInTicks, 1.0F);
      this.animate(entity.repositionRightAnimation, IgnathosModelAnimations.reposition_right, ageInTicks, 1.0F);
      this.animate(entity.repositionLeftAnimation, IgnathosModelAnimations.reposition_left, ageInTicks, 1.0F);
      this.animate(entity.repositionRightEndAnimation, IgnathosModelAnimations.reposition_rightend, ageInTicks, 1.0F);
      this.animate(entity.repositionLeftEndAnimation, IgnathosModelAnimations.reposition_leftend, ageInTicks, 1.0F);
      this.animate(entity.multiSpitEndAnimation, IgnathosModelAnimations.multi_spit_end, ageInTicks, 1.0F);
      this.animate(entity.multiSpitStartAnimation, IgnathosModelAnimations.multi_spit_start, ageInTicks, 1.0F);
      this.animate(entity.multiSpitRightAnimation, IgnathosModelAnimations.multi_spit_right, ageInTicks, 1.0F);
      this.animate(entity.multiSpitLeftAnimation, IgnathosModelAnimations.multi_spit_left, ageInTicks, 1.0F);
      this.animate(entity.multiSpitRight2Animation, IgnathosModelAnimations.multi_spit_right, ageInTicks, 1.0F);
      this.animate(entity.multiSpitLeft2Animation, IgnathosModelAnimations.multi_spit_left, ageInTicks, 1.0F);
      this.animate(entity.multiSpitFrontAnimation, IgnathosModelAnimations.multi_spit_front, ageInTicks, 1.0F);
      this.animate(entity.multiSpitFront2Animation, IgnathosModelAnimations.multi_spit_front, ageInTicks, 1.0F);
      this.animate(entity.multiSpitMegaFrontAnimation, IgnathosModelAnimations.multi_spit_mega_front, ageInTicks, 1.0F);
      this.animate(entity.multiSpitMegaRightAnimation, IgnathosModelAnimations.multi_spit_mega_right, ageInTicks, 1.0F);
      this.animate(entity.multiSpitMegaLeftAnimation, IgnathosModelAnimations.multi_spit_mega_left, ageInTicks, 1.0F);
      this.animate(entity.megaSpitAnimation, IgnathosModelAnimations.mega_spit, ageInTicks, 1.0F);
      this.animate(entity.enrageAnimation, IgnathosModelAnimations.enrage, ageInTicks, 1.0F);
      this.animate(entity.peckBigAnimation, IgnathosModelAnimations.peck_big, ageInTicks, 1.0F);
      this.animate(entity.peckStillAnimation, IgnathosModelAnimations.peck_still, ageInTicks, 1.0F);
      this.animate(entity.peckLeapAnimation, IgnathosModelAnimations.peck_leap, ageInTicks, 1.0F);
      this.animate(entity.peckEndAnimation, IgnathosModelAnimations.peck_end, ageInTicks, 1.0F);
      this.animate(entity.staggerAnimation, IgnathosModelAnimations.stagger, ageInTicks, 1.0F);
      this.animate(entity.toppleAnimation, IgnathosModelAnimations.topple, ageInTicks, 1.0F);
      this.animate(entity.tailCutAnimation, IgnathosModelAnimations.tail_cut, ageInTicks, 1.0F);
      this.animate(entity.rightClawBreakAnimation, IgnathosModelAnimations.right_claw_break, ageInTicks, 1.0F);
      this.animate(entity.leftClawBreakAnimation, IgnathosModelAnimations.left_claw_break, ageInTicks, 1.0F);
      this.animate(entity.frontFlinchAnimation, IgnathosModelAnimations.front_flinch, ageInTicks, 1.0F);
      this.animate(entity.leftFlinchAnimation, IgnathosModelAnimations.left_flinch, ageInTicks, 1.0F);
      this.animate(entity.rightFlinchAnimation, IgnathosModelAnimations.right_flinch, ageInTicks, 1.0F);
      this.animate(entity.bodyFlinchAnimation, IgnathosModelAnimations.body_flinch, ageInTicks, 1.0F);
      this.animate(entity.chargeTurnAnimation, IgnathosModelAnimations.charge_turn, ageInTicks, 1.0F);
      this.animate(entity.chargeStartAnimation, IgnathosModelAnimations.charge_start, ageInTicks, 1.0F);
      this.animate(entity.chargeTurnEndAnimation, IgnathosModelAnimations.charge_turn_end, ageInTicks, 1.0F);
      this.animate(entity.pivotLeftAnimation, IgnathosModelAnimations.turn_left, ageInTicks, 1.0F);
      this.animate(entity.pivotRightAnimation, IgnathosModelAnimations.turn_right, ageInTicks, 1.0F);
      this.animate(entity.eyeIdleAnimation, IgnathosModelAnimations.eye_idle, ageInTicks, 1.0F);
      this.animate(entity.idleAnimation, IgnathosModelAnimations.idle, ageInTicks, 1.0F);
      Map<ModelPart, BoneTransform> currentState = new HashMap<>();
      this.root().getAllParts().forEach(part -> currentState.put(part, BoneTransform.from(part)));
      AnimationBlender blender = entity.getAnimationState().getGlobalBlender();
      float blendDuration = 5.0F;
      if (entity.getCurrentAbility() == IgnathosEntity.Ability.MULTI_SPIT) {
         blendDuration = 5.0F;
      }

      blender.detectTransition(currentState, blendDuration, ageInTicks, this.frameAnimHash);
      blender.applyBlending(currentState, ageInTicks);
      this.applyProceduralUpperBodyRotation(entity, ageInTicks);
      this.applyProceduralTailRotation(entity, ageInTicks);
      this.applyProceduralLookAt(entity, ageInTicks);
      this.applyProceduralFeatherPhysics(entity, ageInTicks);
   }

   protected void animateWalk(AnimationDefinition pAnimationDefinition, float pLimbSwing, float pLimbSwingAmount, float pMaxAnimationSpeed, float pBlendWeight) {
      long time = (long)(pLimbSwing * 50.0F * pMaxAnimationSpeed);
      float clampedSwing = Math.min(pLimbSwingAmount, 1.0F);
      float finalScale = clampedSwing * pBlendWeight;
      KeyframeAnimations.animate(this, pAnimationDefinition, time, finalScale, TEMP_ANIMATION_VECTOR);
   }

   protected void animate(AnimationState pState, AnimationDefinition pDefinition, float pAgeInTicks, float pSpeed) {
      super.animate(pState, pDefinition, pAgeInTicks, pSpeed);
      if (pState.isStarted() && this.frameAnimBit < 64) {
         this.frameAnimHash = this.frameAnimHash | 1L << this.frameAnimBit;
      }

      this.frameAnimBit++;
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   private void applyProceduralUpperBodyRotation(IgnathosEntity entity, float ageInTicks) {
      float partialTick = ageInTicks - (float)entity.tickCount;
      ModelPart[] parts = new ModelPart[]{this.lower_neck, this.upper_neck, this.head};

      for (int i = 0; i < parts.length; i++) {
         parts[i].yRot = parts[i].yRot + entity.upperBodyRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
      }
   }

   private void applyProceduralTailRotation(IgnathosEntity entity, float ageInTicks) {
      float partialTick = ageInTicks - (float)entity.tickCount;
      ModelPart[] tailParts = new ModelPart[]{this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6};

      for (int i = 0; i < tailParts.length; i++) {
         float rotRad = entity.tailRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
         tailParts[i].yRot += rotRad;
         float tiltFactor = (float)(i + 1) * 0.05F;
         tailParts[i].xRot = tailParts[i].xRot + Math.abs(rotRad) * tiltFactor;
         tailParts[i].zRot += rotRad * 0.2F;
      }
   }

   private void applyProceduralLookAt(IgnathosEntity entity, float ageInTicks) {
      float partialTick = ageInTicks - (float)entity.tickCount;
      ModelPart[] parts = new ModelPart[]{this.chest, this.lower_neck, this.upper_neck, this.head};
      Quaternionf globalRot = new Quaternionf().rotationZYX(this.torso.zRot, this.torso.yRot, this.torso.xRot);

      for (int i = 0; i < 4; i++) {
         ModelPart part = parts[i];
         float procX = entity.lookAtPitchRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
         float procY = entity.lookAtYawRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
         float procZ = entity.lookAtRollRotators[i].getInterpolated(partialTick) * (float) (Math.PI / 180.0);
         Quaternionf localRot = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
         Quaternionf rEntity = new Quaternionf().rotationYXZ(procY, procX, procZ);
         Quaternionf globalInv = new Quaternionf(globalRot).invert();
         Quaternionf rLocal = globalInv.mul(rEntity).mul(globalRot);
         localRot = rLocal.mul(localRot);
         Vector3f euler = localRot.getEulerAnglesZYX(new Vector3f());
         part.zRot = euler.z;
         part.yRot = euler.y;
         part.xRot = euler.x;
         globalRot.mul(localRot);
      }
   }

   private void applyProceduralFeatherPhysics(IgnathosEntity entity, float ageInTicks) {
      IgnathosModel.FeatherPhysics s = featherPhysicsMap.computeIfAbsent(entity.getUUID(), id -> new IgnathosModel.FeatherPhysics());
      if (featherPhysicsMap.size() > 64) {
         featherPhysicsMap.entrySet().removeIf(e -> ageInTicks - e.getValue().prevAge > 100.0F && e.getValue().prevAge > 0.0F);
      }

      float dt = ageInTicks - s.prevAge;
      float curHeadYRot = this.head.yRot;
      float curHeadXRot = this.head.xRot;
      ModelPart[] F = new ModelPart[]{this.feather2, this.feather3, this.feather4, this.feather5, this.feather6, this.feather7, this.feather8, this.feather12};
      if (!Float.isInfinite(s.prevAge) && !(dt > 2.5F)) {
         if (dt > 0.0F) {
            float pt = ageInTicks - (float)entity.tickCount;
            float interpYaw = Mth.lerp(pt, entity.yBodyRotO, entity.yBodyRot);
            float bodyYawDelta = Mth.wrapDegrees(interpYaw - s.prevBodyYaw) * (float) (Math.PI / 180.0);
            float bodyYawRate = bodyYawDelta / dt;
            float dYRot = curHeadYRot - s.prevHeadYRot;
            float dXRot = curHeadXRot - s.prevHeadXRot;

            while (dYRot > (float) Math.PI) {
               dYRot -= (float) (Math.PI * 2);
            }

            while (dYRot < (float) -Math.PI) {
               dYRot += (float) (Math.PI * 2);
            }

            while (dXRot > (float) Math.PI) {
               dXRot -= (float) (Math.PI * 2);
            }

            while (dXRot < (float) -Math.PI) {
               dXRot += (float) (Math.PI * 2);
            }

            float headYawRate = dYRot / dt;
            float headPitRate = dXRot / dt;
            Vec3 mv = entity.getDeltaMovement();
            float yr = entity.yBodyRot * (float) (Math.PI / 180.0);
            float fwdVel = (float)(-mv.x * (double)Mth.sin(yr) + mv.z * (double)Mth.cos(yr));
            float latVel = (float)(-mv.x * (double)Mth.cos(yr) - mv.z * (double)Mth.sin(yr));
            float vtVel = (float)mv.y;
            float yawForce = -(bodyYawRate * 0.35F + headYawRate * 0.45F);
            float pitForce = -(fwdVel * 0.2F + vtVel * 0.1F + headPitRate * 0.45F);
            float latForce = -(latVel * 0.15F);
            float[] SIZE = new float[]{1.0F, 0.85F, 1.0F, 0.85F, 0.7F, 0.7F, 0.7F, 0.7F};

            for (int i = 0; i < 8; i++) {
               float m = SIZE[i];
               float yAcc = -0.7F * s.yawAng[i] - 0.1F * s.yawVel[i] + yawForce * m;
               float pAcc = -0.7F * s.pitAng[i] - 0.1F * s.pitVel[i] + pitForce * m;
               float lAcc = -0.7F * s.latAng[i] - 0.1F * s.latVel[i] + latForce * m;
               s.yawVel[i] = s.yawVel[i] + yAcc * dt;
               s.yawAng[i] = s.yawAng[i] + s.yawVel[i] * dt;
               s.pitVel[i] = s.pitVel[i] + pAcc * dt;
               s.pitAng[i] = s.pitAng[i] + s.pitVel[i] * dt;
               s.latVel[i] = s.latVel[i] + lAcc * dt;
               s.latAng[i] = s.latAng[i] + s.latVel[i] * dt;
               s.yawAng[i] = Mth.clamp(s.yawAng[i], -0.5F, 0.5F);
               s.pitAng[i] = Mth.clamp(s.pitAng[i], -0.5F, 0.5F);
               s.latAng[i] = Mth.clamp(s.latAng[i], -0.5F, 0.5F);
            }

            s.prevAge = ageInTicks;
            s.prevBodyYaw = Mth.lerp(ageInTicks - (float)entity.tickCount, entity.yBodyRotO, entity.yBodyRot);
            s.prevHeadYRot = curHeadYRot;
            s.prevHeadXRot = curHeadXRot;
         }

         for (int i = 0; i < 8; i++) {
            F[i].yRot = F[i].yRot + s.yawAng[i];
            F[i].xRot = F[i].xRot + s.pitAng[i];
            F[i].zRot = F[i].zRot + s.latAng[i];
         }
      } else {
         s.prevAge = ageInTicks;
         s.prevBodyYaw = entity.yBodyRot;
         s.prevHeadYRot = curHeadYRot;
         s.prevHeadXRot = curHeadXRot;
      }
   }

   public ModelPart root() {
      return this.root;
   }

   public Optional<ModelPart> getAnyDescendantWithName(String name) {
      return this.partCache.computeIfAbsent(name, x$0 -> super.getAnyDescendantWithName(x$0));
   }

   public void translateToBlock(PoseStack poseStack) {
      this.root.translateAndRotate(poseStack);
      this.torso.translateAndRotate(poseStack);
      this.stomach.translateAndRotate(poseStack);
      this.chest.translateAndRotate(poseStack);
      this.left_arm.translateAndRotate(poseStack);
      this.left_forearm.translateAndRotate(poseStack);
      this.block.translateAndRotate(poseStack);
   }

   public void translateToJaw(PoseStack poseStack) {
      this.root.translateAndRotate(poseStack);
      this.torso.translateAndRotate(poseStack);
      this.stomach.translateAndRotate(poseStack);
      this.chest.translateAndRotate(poseStack);
      this.lower_neck.translateAndRotate(poseStack);
      this.upper_neck.translateAndRotate(poseStack);
      this.head.translateAndRotate(poseStack);
      this.jaw.translateAndRotate(poseStack);
   }

   private static final class FeatherPhysics {
      final float[] yawAng = new float[8];
      final float[] yawVel = new float[8];
      final float[] pitAng = new float[8];
      final float[] pitVel = new float[8];
      final float[] latAng = new float[8];
      final float[] latVel = new float[8];
      float prevAge = Float.NEGATIVE_INFINITY;
      float prevBodyYaw = 0.0F;
      float prevHeadYRot = 0.0F;
      float prevHeadXRot = 0.0F;
   }
}
