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
import net.saksolm.monsterexpansion.entity.animations.SkrytheAnimationState;
import net.saksolm.monsterexpansion.entity.animations.skrythe.SkrytheModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.BoneTransform;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class SkrytheModel<T extends SkrytheEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "skrythemodel"), "main");
   private long frameAnimHash = 0L;
   private long frameAnimHashHi = 0L;
   private int frameAnimBit = 0;
   private final ModelPart Skrythe;
   private final ModelPart torso;
   private final ModelPart right_wing;
   private final ModelPart right_wing1;
   private final ModelPart right_wing2;
   private final ModelPart right_wing_part4;
   private final ModelPart right_wing_part1;
   private final ModelPart right_wing_part2;
   private final ModelPart right_wing_part3;
   private final ModelPart left_wing;
   private final ModelPart left_wing1;
   private final ModelPart left_wing2;
   private final ModelPart left_wing_part4;
   private final ModelPart left_wing_part1;
   private final ModelPart left_wing_part2;
   private final ModelPart left_wing_part3;
   private final ModelPart left_leg;
   private final ModelPart left_knee;
   private final ModelPart left_foot;
   private final ModelPart left_toes;
   private final ModelPart right_leg;
   private final ModelPart right_knee;
   private final ModelPart right_foot;
   private final ModelPart right_toes;
   private final ModelPart tail;
   private final ModelPart tail1;
   private final ModelPart tail2;
   private final ModelPart tail3;
   private final ModelPart tail4;
   private final ModelPart tail5;
   private final ModelPart tail6;
   private final ModelPart tail7;
   private final ModelPart neck;
   private final ModelPart neck1;
   private final ModelPart head;
   private final ModelPart jaw;
   private final ModelPart right_headthings;
   private final ModelPart right_headthing;
   private final ModelPart right_headthing2;
   private final ModelPart left_headthings;
   private final ModelPart left_headthing;
   private final ModelPart left_headthing2;
   private final ModelPart[] spineBones;
   private final Map<String, Optional<ModelPart>> partCache = new HashMap<>();

   public SkrytheModel(ModelPart root) {
      this.Skrythe = root.getChild("Skrythe");
      this.torso = this.Skrythe.getChild("torso");
      this.right_wing = this.torso.getChild("right_wing");
      this.right_wing1 = this.right_wing.getChild("right_wing1");
      this.right_wing2 = this.right_wing1.getChild("right_wing2");
      this.right_wing_part4 = this.right_wing2.getChild("right_wing_part4");
      this.right_wing_part1 = this.right_wing2.getChild("right_wing_part1");
      this.right_wing_part2 = this.right_wing2.getChild("right_wing_part2");
      this.right_wing_part3 = this.right_wing2.getChild("right_wing_part3");
      this.left_wing = this.torso.getChild("left_wing");
      this.left_wing1 = this.left_wing.getChild("left_wing1");
      this.left_wing2 = this.left_wing1.getChild("left_wing2");
      this.left_wing_part4 = this.left_wing2.getChild("left_wing_part4");
      this.left_wing_part1 = this.left_wing2.getChild("left_wing_part1");
      this.left_wing_part2 = this.left_wing2.getChild("left_wing_part2");
      this.left_wing_part3 = this.left_wing2.getChild("left_wing_part3");
      this.left_leg = this.torso.getChild("left_leg");
      this.left_knee = this.left_leg.getChild("left_knee");
      this.left_foot = this.left_knee.getChild("left_foot");
      this.left_toes = this.left_foot.getChild("left_toes");
      this.right_leg = this.torso.getChild("right_leg");
      this.right_knee = this.right_leg.getChild("right_knee");
      this.right_foot = this.right_knee.getChild("right_foot");
      this.right_toes = this.right_foot.getChild("right_toes");
      this.tail = this.torso.getChild("tail");
      this.tail1 = this.tail.getChild("tail1");
      this.tail2 = this.tail1.getChild("tail2");
      this.tail3 = this.tail2.getChild("tail3");
      this.tail4 = this.tail3.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
      this.tail7 = this.tail6.getChild("tail7");
      this.neck = this.torso.getChild("neck");
      this.neck1 = this.neck.getChild("neck1");
      this.head = this.neck1.getChild("head");
      this.jaw = this.head.getChild("jaw");
      this.right_headthings = this.head.getChild("right_headthings");
      this.right_headthing = this.right_headthings.getChild("right_headthing");
      this.right_headthing2 = this.right_headthings.getChild("right_headthing2");
      this.left_headthings = this.head.getChild("left_headthings");
      this.left_headthing = this.left_headthings.getChild("left_headthing");
      this.left_headthing2 = this.left_headthings.getChild("left_headthing2");
      this.spineBones = new ModelPart[]{this.neck, this.neck1, this.tail, this.tail1, this.tail2, this.tail3, this.tail4, this.tail5, this.tail6, this.tail7};
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition Skrythe = partdefinition.addOrReplaceChild("Skrythe", CubeListBuilder.create(), PartPose.offset(0.0F, -36.0F, -23.0F));
      PartDefinition torso = Skrythe.addOrReplaceChild("torso", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -10.0F, 22.0F, 0.0436F, 0.0F, 0.0F));
      PartDefinition hip_r1 = torso.addOrReplaceChild(
         "hip_r1",
         CubeListBuilder.create().texOffs(167, 111).addBox(-1.0F, -19.168F, -14.96F, 0.0F, 14.0F, 32.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, 5.0404F, 19.0209F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition hip_r2 = torso.addOrReplaceChild(
         "hip_r2",
         CubeListBuilder.create().texOffs(224, 197).addBox(-12.0F, -11.168F, -1.96F, 24.0F, 23.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 5.0404F, 14.0209F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition abdomen_r1 = torso.addOrReplaceChild(
         "abdomen_r1",
         CubeListBuilder.create().texOffs(204, 158).addBox(-12.0F, -9.6042F, -8.9695F, 24.0F, 22.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 5.0404F, 4.0209F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition chest_r1 = torso.addOrReplaceChild(
         "chest_r1",
         CubeListBuilder.create().texOffs(90, 88).addBox(-12.0F, -12.084F, -17.98F, 24.0F, 25.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 5.0404F, -6.9791F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition torso_r1 = torso.addOrReplaceChild(
         "torso_r1",
         CubeListBuilder.create().texOffs(222, 59).addBox(-1.0F, -19.8199F, -21.7756F, 0.0F, 16.0F, 58.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(1.0F, 2.0404F, -12.9791F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition right_wing = torso.addOrReplaceChild(
         "right_wing", CubeListBuilder.create(), PartPose.offsetAndRotation(-10.9913F, -3.1164F, -20.2941F, 0.0715F, 0.05F, -0.6091F)
      );
      PartDefinition torso_r2 = right_wing.addOrReplaceChild(
         "torso_r2",
         CubeListBuilder.create().texOffs(222, 50).addBox(-4.0F, -1.8199F, 4.2244F, 0.0F, 19.0F, 48.0F, new CubeDeformation(0.1F)),
         PartPose.offsetAndRotation(11.9913F, 5.1567F, -1.685F, -0.6549F, -0.153F, 1.9555F)
      );
      PartDefinition torso_r3 = right_wing.addOrReplaceChild(
         "torso_r3",
         CubeListBuilder.create().texOffs(168, 243).addBox(-2.2937F, -1.3688F, -3.6892F, 9.0F, 11.0F, 48.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0087F, -5.8433F, -5.685F, 0.2419F, -0.6784F, 0.1797F)
      );
      PartDefinition right_wing1 = right_wing.addOrReplaceChild(
         "right_wing1", CubeListBuilder.create(), PartPose.offsetAndRotation(-24.5708F, -17.7829F, 28.3821F, 0.4309F, -0.2909F, 0.0658F)
      );
      PartDefinition torso_r4 = right_wing1.addOrReplaceChild(
         "torso_r4",
         CubeListBuilder.create().texOffs(286, 41).addBox(-1.2937F, -9.3688F, 13.3108F, 3.0F, 5.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-66.4292F, -9.2171F, -62.3821F, 2.0053F, -0.7731F, -2.622F)
      );
      PartDefinition torso_r5 = right_wing1.addOrReplaceChild(
         "torso_r5",
         CubeListBuilder.create().texOffs(294, 251).addBox(-3.2937F, -4.3688F, -2.6892F, 7.0F, 9.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-66.4292F, -9.2171F, -62.3821F, 2.4417F, -0.7731F, -2.622F)
      );
      PartDefinition torso_r6 = right_wing1.addOrReplaceChild(
         "torso_r6",
         CubeListBuilder.create()
            .texOffs(-92, 140)
            .addBox(-4.2937F, 0.6312F, -89.6892F, 74.0F, 0.0F, 92.0F, new CubeDeformation(0.0F))
            .texOffs(56, 140)
            .addBox(-4.2937F, -5.3688F, -89.6892F, 9.0F, 11.0F, 92.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-65.0F, -9.0F, -61.0F, 2.878F, -0.7731F, -2.622F)
      );
      PartDefinition right_wing2 = right_wing1.addOrReplaceChild(
         "right_wing2", CubeListBuilder.create(), PartPose.offsetAndRotation(-65.0F, -9.0F, -61.0F, -0.4088F, -0.3235F, 0.062F)
      );
      PartDefinition right_wing_part4 = right_wing2.addOrReplaceChild(
         "right_wing_part4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.4835F, 0.9335F, 0.0324F)
      );
      PartDefinition torso_r7 = right_wing_part4.addOrReplaceChild(
         "torso_r7",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .addBox(-40.2937F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .texOffs(90, 11)
            .addBox(-0.2937F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.6409F, 1.1717F, 3.0079F)
      );
      PartDefinition right_wing_part1 = right_wing2.addOrReplaceChild(
         "right_wing_part1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.4156F, -0.2397F, -0.6876F)
      );
      PartDefinition torso_r8 = right_wing_part1.addOrReplaceChild(
         "torso_r8",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .addBox(-40.2937F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .texOffs(90, 11)
            .addBox(-0.2937F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.8976F, -0.6886F, -2.6515F)
      );
      PartDefinition right_wing_part2 = right_wing2.addOrReplaceChild(
         "right_wing_part2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1845F, -0.0608F, -0.2849F)
      );
      PartDefinition torso_r9 = right_wing_part2.addOrReplaceChild(
         "torso_r9",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .addBox(-40.2937F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .texOffs(90, 11)
            .addBox(-0.2937F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.9419F, -0.3478F, -2.7394F)
      );
      PartDefinition right_wing_part3 = right_wing2.addOrReplaceChild(
         "right_wing_part3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.215F, 0.3669F, 0.0687F)
      );
      PartDefinition torso_r10 = right_wing_part3.addOrReplaceChild(
         "torso_r10",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .addBox(-40.2937F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .texOffs(90, 11)
            .addBox(-0.2937F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.9426F, 0.3375F, -2.875F)
      );
      PartDefinition left_wing = torso.addOrReplaceChild(
         "left_wing", CubeListBuilder.create(), PartPose.offsetAndRotation(10.9913F, -3.1164F, -20.2941F, 0.0715F, -0.05F, 0.6091F)
      );
      PartDefinition torso_r11 = left_wing.addOrReplaceChild(
         "torso_r11",
         CubeListBuilder.create().texOffs(222, 50).addBox(4.0F, -1.8199F, 4.2244F, 0.0F, 19.0F, 48.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-11.9913F, 5.1567F, -1.685F, -0.6549F, 0.153F, -1.9555F)
      );
      PartDefinition torso_r12 = left_wing.addOrReplaceChild(
         "torso_r12",
         CubeListBuilder.create().texOffs(168, 243).addBox(-6.7063F, -1.3688F, -3.6892F, 9.0F, 11.0F, 48.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0087F, -5.8433F, -5.685F, 0.2419F, 0.6784F, -0.1797F)
      );
      PartDefinition left_wing1 = left_wing.addOrReplaceChild(
         "left_wing1", CubeListBuilder.create(), PartPose.offsetAndRotation(24.5708F, -17.7829F, 28.3821F, 0.4309F, 0.2909F, -0.0658F)
      );
      PartDefinition torso_r13 = left_wing1.addOrReplaceChild(
         "torso_r13",
         CubeListBuilder.create().texOffs(286, 41).addBox(-1.7063F, -9.3688F, 13.3108F, 3.0F, 5.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(66.4292F, -9.2171F, -62.3821F, 2.0053F, 0.7731F, 2.622F)
      );
      PartDefinition torso_r14 = left_wing1.addOrReplaceChild(
         "torso_r14",
         CubeListBuilder.create().texOffs(294, 251).addBox(-3.7063F, -4.3688F, -2.6892F, 7.0F, 9.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(66.4292F, -9.2171F, -62.3821F, 2.4417F, 0.7731F, 2.622F)
      );
      PartDefinition torso_r15 = left_wing1.addOrReplaceChild(
         "torso_r15",
         CubeListBuilder.create()
            .texOffs(-92, 140)
            .mirror()
            .addBox(-69.7063F, 0.6312F, -89.6892F, 74.0F, 0.0F, 92.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(56, 140)
            .addBox(-4.7063F, -5.3688F, -89.6892F, 9.0F, 11.0F, 92.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(65.0F, -9.0F, -61.0F, 2.878F, 0.7731F, 2.622F)
      );
      PartDefinition left_wing2 = left_wing1.addOrReplaceChild(
         "left_wing2", CubeListBuilder.create(), PartPose.offsetAndRotation(65.0F, -9.0F, -61.0F, -0.4088F, 0.3235F, -0.062F)
      );
      PartDefinition left_wing_part4 = left_wing2.addOrReplaceChild(
         "left_wing_part4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.4835F, -0.9335F, -0.0324F)
      );
      PartDefinition torso_r16 = left_wing_part4.addOrReplaceChild(
         "torso_r16",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .mirror()
            .addBox(-4.7063F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(90, 11)
            .addBox(-4.7063F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.6409F, -1.1717F, -3.0079F)
      );
      PartDefinition left_wing_part1 = left_wing2.addOrReplaceChild(
         "left_wing_part1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.3462F, 0.17F, 0.5568F)
      );
      PartDefinition torso_r17 = left_wing_part1.addOrReplaceChild(
         "torso_r17",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .mirror()
            .addBox(-4.7063F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(90, 11)
            .addBox(-4.7063F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.8976F, 0.6886F, 2.6515F)
      );
      PartDefinition left_wing_part2 = left_wing2.addOrReplaceChild(
         "left_wing_part2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1845F, 0.0608F, 0.2849F)
      );
      PartDefinition torso_r18 = left_wing_part2.addOrReplaceChild(
         "torso_r18",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .mirror()
            .addBox(-4.7063F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(90, 11)
            .addBox(-4.7063F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.9419F, 0.3478F, 2.7394F)
      );
      PartDefinition left_wing_part3 = left_wing2.addOrReplaceChild(
         "left_wing_part3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.215F, -0.3669F, -0.0687F)
      );
      PartDefinition torso_r19 = left_wing_part3.addOrReplaceChild(
         "torso_r19",
         CubeListBuilder.create()
            .texOffs(-140, 0)
            .mirror()
            .addBox(-4.7063F, 0.6312F, -137.6892F, 45.0F, 0.0F, 140.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(90, 11)
            .addBox(-4.7063F, -3.3688F, -119.6892F, 5.0F, 7.0F, 122.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.9426F, -0.3375F, 2.875F)
      );
      PartDefinition left_leg = torso.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(11.0F, 5.0404F, 13.0209F));
      PartDefinition left_lower_leg_r1 = left_leg.addOrReplaceChild(
         "left_lower_leg_r1",
         CubeListBuilder.create()
            .texOffs(50, 291)
            .addBox(-2.0F, 13.7884F, -6.961F, 9.0F, 16.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(166, 186)
            .addBox(-2.0F, -12.2116F, -8.961F, 9.0F, 26.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, -0.5672F, 0.0F, 0.0F)
      );
      PartDefinition left_knee = left_leg.addOrReplaceChild(
         "left_knee", CubeListBuilder.create(), PartPose.offsetAndRotation(3.0F, 25.0F, -15.0F, -0.2664F, -0.2595F, 0.035F)
      );
      PartDefinition left_upper_foot_r1 = left_knee.addOrReplaceChild(
         "left_upper_foot_r1",
         CubeListBuilder.create().texOffs(249, 196).addBox(-1.0F, 28.7884F, -6.961F, 7.0F, 8.0F, 47.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, -25.0F, 15.0F, -0.5672F, 0.0F, 0.0F)
      );
      PartDefinition left_foot = left_knee.addOrReplaceChild("left_foot", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 25.0F, 30.0F, 0.2618F, 0.0F, 0.0F));
      PartDefinition left_lower_feet_r1 = left_foot.addOrReplaceChild(
         "left_lower_feet_r1",
         CubeListBuilder.create().texOffs(222, 15).addBox(-2.0F, -0.9476F, 11.2555F, 9.0F, 5.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 7.0F, -30.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition left_toes = left_foot.addOrReplaceChild("left_toes", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 4.0F, -20.0F, -0.4363F, 0.0F, 0.0F));
      PartDefinition left_lower_feet_r2 = left_toes.addOrReplaceChild(
         "left_lower_feet_r2",
         CubeListBuilder.create()
            .texOffs(166, 157)
            .addBox(-2.0F, -0.9476F, 3.2555F, 9.0F, 5.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(172, 74)
            .addBox(1.0F, 1.0524F, -7.7445F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(178, 120)
            .addBox(0.0F, 0.0524F, -5.7445F, 5.0F, 4.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, 3.0F, -10.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition left_nail3_r1 = left_toes.addOrReplaceChild(
         "left_nail3_r1",
         CubeListBuilder.create()
            .texOffs(172, 74)
            .addBox(-5.0F, 1.0524F, -7.7445F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(310, 222)
            .addBox(-6.0F, 0.0524F, -5.7445F, 5.0F, 4.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, 3.0F, -10.0F, 0.3237F, 0.3323F, 0.109F)
      );
      PartDefinition left_nail1_r1 = left_toes.addOrReplaceChild(
         "left_nail1_r1",
         CubeListBuilder.create()
            .texOffs(172, 74)
            .addBox(2.0F, 1.0524F, -7.7445F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(310, 222)
            .addBox(1.0F, 0.0524F, -5.7445F, 5.0F, 4.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.0F, 3.0F, -10.0F, 0.3237F, -0.3323F, -0.109F)
      );
      PartDefinition right_leg = torso.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-11.0F, 5.0404F, 13.0209F));
      PartDefinition right_lower_leg_r1 = right_leg.addOrReplaceChild(
         "right_lower_leg_r1",
         CubeListBuilder.create()
            .texOffs(50, 291)
            .addBox(-7.0F, 13.7884F, -6.961F, 9.0F, 16.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(166, 186)
            .addBox(-7.0F, -12.2116F, -8.961F, 9.0F, 26.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, -0.5672F, 0.0F, 0.0F)
      );
      PartDefinition right_knee = right_leg.addOrReplaceChild(
         "right_knee", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.0F, 25.0F, -15.0F, -0.2664F, 0.2595F, -0.035F)
      );
      PartDefinition right_upper_foot_r1 = right_knee.addOrReplaceChild(
         "right_upper_foot_r1",
         CubeListBuilder.create().texOffs(249, 196).addBox(-6.0F, 28.7884F, -6.961F, 7.0F, 8.0F, 47.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, -25.0F, 15.0F, -0.5672F, 0.0F, 0.0F)
      );
      PartDefinition right_foot = right_knee.addOrReplaceChild("right_foot", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 25.0F, 30.0F, 0.2618F, 0.0F, 0.0F));
      PartDefinition right_lower_feet_r1 = right_foot.addOrReplaceChild(
         "right_lower_feet_r1",
         CubeListBuilder.create().texOffs(222, 15).addBox(-7.0F, -0.9476F, 11.2555F, 9.0F, 5.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, 7.0F, -30.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition right_toes = right_foot.addOrReplaceChild("right_toes", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 4.0F, -20.0F, -0.4363F, 0.0F, 0.0F));
      PartDefinition right_lower_feet_r2 = right_toes.addOrReplaceChild(
         "right_lower_feet_r2",
         CubeListBuilder.create()
            .texOffs(166, 157)
            .addBox(-7.0F, -0.9476F, 3.2555F, 9.0F, 5.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(172, 74)
            .addBox(-4.0F, 1.0524F, -7.7445F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(178, 120)
            .addBox(-5.0F, 0.0524F, -5.7445F, 5.0F, 4.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, 3.0F, -10.0F, 0.3054F, 0.0F, 0.0F)
      );
      PartDefinition right_nail3_r1 = right_toes.addOrReplaceChild(
         "right_nail3_r1",
         CubeListBuilder.create()
            .texOffs(172, 74)
            .addBox(2.0F, 1.0524F, -7.7445F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(310, 222)
            .addBox(1.0F, 0.0524F, -5.7445F, 5.0F, 4.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, 3.0F, -10.0F, 0.3237F, -0.3323F, -0.109F)
      );
      PartDefinition right_nail1_r1 = right_toes.addOrReplaceChild(
         "right_nail1_r1",
         CubeListBuilder.create()
            .texOffs(172, 74)
            .addBox(-5.0F, 1.0524F, -7.7445F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(310, 222)
            .addBox(-6.0F, 0.0524F, -5.7445F, 5.0F, 4.0F, 17.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0F, 3.0F, -10.0F, 0.3237F, 0.3323F, 0.109F)
      );
      PartDefinition tail = torso.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -5.9596F, 24.0209F, -0.3491F, 0.0F, 0.0F));
      PartDefinition tail0_r1 = tail.addOrReplaceChild(
         "tail0_r1",
         CubeListBuilder.create().texOffs(234, 255).addBox(-8.0F, 0.2577F, 0.5293F, 16.0F, 22.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail1 = tail.addOrReplaceChild("tail1", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 2.0F, 15.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail1_r1 = tail1.addOrReplaceChild(
         "tail1_r1",
         CubeListBuilder.create().texOffs(90, 42).addBox(-7.0F, -1.0861F, -0.5437F, 14.0F, 19.0F, 27.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 27.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail2_r1 = tail2.addOrReplaceChild(
         "tail2_r1",
         CubeListBuilder.create().texOffs(134, 246).addBox(-6.0F, -0.3445F, -0.5275F, 12.0F, 16.0F, 29.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.0F, 29.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail3_r1 = tail3.addOrReplaceChild(
         "tail3_r1",
         CubeListBuilder.create().texOffs(286, 12).addBox(-5.0F, -0.6021F, -0.5549F, 10.0F, 13.0F, 16.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 16.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail4_r1 = tail4.addOrReplaceChild(
         "tail4_r1",
         CubeListBuilder.create().texOffs(269, 143).addBox(-4.0F, 0.0958F, -0.5397F, 8.0F, 9.0F, 15.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild("tail5", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.0F, 14.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail7_r1 = tail5.addOrReplaceChild(
         "tail7_r1",
         CubeListBuilder.create().texOffs(120, 43).addBox(-9.0F, 2.9776F, -51.6077F, 18.0F, 0.0F, 25.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 2.0F, 52.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail5_r1 = tail5.addOrReplaceChild(
         "tail5_r1",
         CubeListBuilder.create().texOffs(299, 66).addBox(-3.0F, -0.2925F, 0.43F, 6.0F, 7.0F, 25.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild("tail6", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.0F, 25.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail7_r2 = tail6.addOrReplaceChild(
         "tail7_r2",
         CubeListBuilder.create().texOffs(146, 82).addBox(-9.0F, 2.9776F, -26.6077F, 18.0F, 0.0F, 26.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.0F, 27.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail6_r1 = tail6.addOrReplaceChild(
         "tail6_r1",
         CubeListBuilder.create().texOffs(100, 265).addBox(-2.0F, -0.2011F, 0.4102F, 4.0F, 6.0F, 26.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail7 = tail6.addOrReplaceChild("tail7", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 1.0F, 27.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail7_r3 = tail7.addOrReplaceChild(
         "tail7_r3",
         CubeListBuilder.create()
            .texOffs(276, 68)
            .addBox(-6.0F, -1.0224F, -0.6077F, 12.0F, 8.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(-19, 243)
            .addBox(-15.0F, 2.9776F, -0.6077F, 30.0F, 0.0F, 19.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition neck = torso.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -3.9596F, -21.9791F, 0.48F, 0.0F, 0.0F));
      PartDefinition torso_r20 = neck.addOrReplaceChild(
         "torso_r20",
         CubeListBuilder.create().texOffs(46, 248).addBox(-13.0F, -6.8673F, -11.3427F, 26.0F, 29.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 1.0F, 0.0F, -0.2182F, 0.0F, 0.0F)
      );
      PartDefinition neck1 = neck.addOrReplaceChild("neck1", CubeListBuilder.create(), PartPose.offset(0.0F, 4.0F, -11.0F));
      PartDefinition head_r1 = neck1.addOrReplaceChild(
         "head_r1",
         CubeListBuilder.create().texOffs(222, 57).addBox(0.0F, -5.9877F, -9.2051F, 0.0F, 10.0F, 31.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -15.0F, -18.0F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition lower_neck_r1 = neck1.addOrReplaceChild(
         "lower_neck_r1",
         CubeListBuilder.create().texOffs(310, 189).addBox(-9.0F, -6.7265F, -8.8938F, 18.0F, 21.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -1.0F, -0.3491F, 0.0F, 0.0F)
      );
      PartDefinition upper_neck_r1 = neck1.addOrReplaceChild(
         "upper_neck_r1",
         CubeListBuilder.create().texOffs(287, 140).addBox(-6.0F, -5.9573F, -23.5389F, 12.0F, 15.0F, 28.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, -10.0F, -0.7418F, 0.0F, 0.0F)
      );
      PartDefinition head = neck1.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -15.0F, -28.0F, -0.2618F, 0.0F, 0.0F));
      PartDefinition head_r2 = head.addOrReplaceChild(
         "head_r2",
         CubeListBuilder.create()
            .texOffs(222, 65)
            .addBox(-6.0F, -8.0587F, -24.1341F, 12.0F, 8.0F, 15.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(5.0F, -0.0587F, -23.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(5.0F, -0.0587F, -20.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(5.0F, -0.0587F, -17.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(5.0F, -0.0587F, -14.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(5.0F, -0.0587F, -11.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-5.0F, -0.0587F, -11.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-5.0F, -0.0587F, -14.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-5.0F, -0.0587F, -17.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-5.0F, -0.0587F, -20.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-5.0F, -0.0587F, -23.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(222, 57)
            .addBox(0.0F, -13.0587F, -24.1341F, 0.0F, 10.0F, 31.0F, new CubeDeformation(0.0F))
            .texOffs(369, 108)
            .mirror()
            .addBox(7.0F, -11.0587F, -11.1341F, 0.0F, 13.0F, 14.0F, new CubeDeformation(0.1F))
            .mirror(false)
            .texOffs(369, 108)
            .addBox(-7.0F, -11.0587F, -11.1341F, 0.0F, 13.0F, 14.0F, new CubeDeformation(0.1F))
            .texOffs(222, 39)
            .addBox(-7.0F, -8.0587F, -9.1341F, 14.0F, 9.0F, 16.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition head_r3 = head.addOrReplaceChild(
         "head_r3",
         CubeListBuilder.create()
            .texOffs(106, 105)
            .addBox(-1.0F, -1.0F, -7.0F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-1.0F, -1.0F, -9.0F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-1.0F, -1.0F, -4.0F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-1.0F, -1.0F, -2.0F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, 6.0F, -22.0F, 1.5708F, -1.309F, -1.5708F)
      );
      PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
      PartDefinition lower_jaw_r1 = jaw.addOrReplaceChild(
         "lower_jaw_r1",
         CubeListBuilder.create()
            .texOffs(6, 271)
            .addBox(-5.0F, -0.0587F, -13.1341F, 10.0F, 6.0F, 20.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(4.0F, -2.0587F, -7.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(4.0F, -2.0587F, -10.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(2.0F, -3.0587F, -16.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(4.0F, -2.0587F, -13.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(2.0F, -3.0587F, -19.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(2.0F, -3.0587F, -22.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-4.0F, -2.0587F, -7.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-4.0F, -2.0587F, -10.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-4.0F, -2.0587F, -13.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-2.0F, -3.0587F, -16.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-2.0F, -3.0587F, -19.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(106, 105)
            .addBox(-2.0F, -3.0587F, -22.1341F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(166, 170)
            .addBox(-3.0F, -1.0587F, -23.1341F, 6.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.2618F, 0.0F, 0.0F)
      );
      PartDefinition right_headthings = head.addOrReplaceChild("right_headthings", CubeListBuilder.create(), PartPose.offset(-7.0F, -8.0F, 3.0F));
      PartDefinition right_headthing = right_headthings.addOrReplaceChild("right_headthing", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition head_r4 = right_headthing.addOrReplaceChild(
         "head_r4",
         CubeListBuilder.create()
            .texOffs(91, -31)
            .addBox(-0.3015F, -0.4403F, -4.2611F, 0.0F, 24.0F, 49.0F, new CubeDeformation(0.001F))
            .texOffs(237, 19)
            .addBox(-1.3015F, -0.4403F, -0.2611F, 2.0F, 1.0F, 45.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.3128F, -0.1685F, -0.0456F)
      );
      PartDefinition right_headthing2 = right_headthings.addOrReplaceChild(
         "right_headthing2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7586F, 0.3658F, -2.828F)
      );
      PartDefinition head_r5 = right_headthing2.addOrReplaceChild(
         "head_r5",
         CubeListBuilder.create()
            .texOffs(91, -31)
            .addBox(-0.3015F, -0.4403F, -4.2611F, 0.0F, 24.0F, 49.0F, new CubeDeformation(0.0F))
            .texOffs(237, 19)
            .addBox(-1.3015F, -0.4403F, -0.2611F, 2.0F, 1.0F, 45.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.3128F, -0.1685F, -0.0456F)
      );
      PartDefinition left_headthings = head.addOrReplaceChild("left_headthings", CubeListBuilder.create(), PartPose.offset(7.0F, -8.0F, 3.0F));
      PartDefinition left_headthing = left_headthings.addOrReplaceChild("left_headthing", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition head_r6 = left_headthing.addOrReplaceChild(
         "head_r6",
         CubeListBuilder.create()
            .texOffs(91, -31)
            .addBox(0.3015F, -0.4403F, -4.2611F, 0.0F, 24.0F, 49.0F, new CubeDeformation(0.001F))
            .texOffs(237, 19)
            .addBox(-0.6985F, -0.4403F, -0.2611F, 2.0F, 1.0F, 45.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.3128F, 0.1685F, 0.0456F)
      );
      PartDefinition left_headthing2 = left_headthings.addOrReplaceChild(
         "left_headthing2", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7586F, -0.3658F, 2.828F)
      );
      PartDefinition head_r7 = left_headthing2.addOrReplaceChild(
         "head_r7",
         CubeListBuilder.create()
            .texOffs(91, -31)
            .addBox(0.3015F, -0.4403F, -4.2611F, 0.0F, 24.0F, 49.0F, new CubeDeformation(0.0F))
            .texOffs(237, 19)
            .addBox(-0.6985F, -0.4403F, -0.2611F, 2.0F, 1.0F, 45.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.3128F, 0.1685F, 0.0456F)
      );
      return LayerDefinition.create(meshdefinition, 512, 512);
   }

   protected void animate(AnimationState pState, AnimationDefinition pDefinition, float pAgeInTicks, float pSpeed) {
      super.animate(pState, pDefinition, pAgeInTicks, pSpeed);
      if (pState.isStarted()) {
         if (this.frameAnimBit < 64) {
            this.frameAnimHash = this.frameAnimHash | 1L << this.frameAnimBit;
         } else if (this.frameAnimBit < 128) {
            this.frameAnimHashHi = this.frameAnimHashHi | 1L << this.frameAnimBit - 64;
         }
      }

      this.frameAnimBit++;
   }

   public void setupAnim(SkrytheEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.frameAnimHash = 0L;
      this.frameAnimHashHi = 0L;
      this.frameAnimBit = 0;
      boolean isCut = !entity.isTailCut();
      this.tail7.visible = isCut;
      this.tail6.visible = isCut;
      this.tail5.visible = isCut;
      this.tail4.visible = isCut;
      float partialTicks = ageInTicks - (float)entity.tickCount;
      float interpolatedHeadYaw = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.getYHeadRot());
      float interpolatedPitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
      float interpolatedBodyYaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
      SkrytheAnimationState animState = entity.getAnimationState();
      int historyIndex = animState.getAndIncrementHistoryIndex();
      Vec3[] bodyPositionHistory = animState.getBodyPositionHistory();
      float[] bodyHeadYawHistory = animState.getBodyHeadYawHistory();
      float[] bodyPitchHistory = animState.getBodyPitchHistory();
      float[] bodyBodyYawHistory = animState.getBodyBodyYawHistory();
      bodyPositionHistory[historyIndex] = entity.getPosition(partialTicks);
      bodyHeadYawHistory[historyIndex] = interpolatedHeadYaw;
      bodyPitchHistory[historyIndex] = interpolatedPitch;
      bodyBodyYawHistory[historyIndex] = interpolatedBodyYaw;
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.applyHeadRotation(entity, netHeadYaw, headPitch, ageInTicks);
      this.animateWalk(SkrytheModelAnimations.walk, limbSwing, limbSwingAmount, 2.5F, 5.0F);
      this.animate(entity.idleAnimation, SkrytheModelAnimations.idle, ageInTicks, 1.0F);
      this.animate(entity.startFlyingAnimation, SkrytheModelAnimations.start_flying, ageInTicks, 1.0F);
      this.animate(entity.flyAnimation, SkrytheModelAnimations.fly, ageInTicks, 1.0F);
      this.animate(entity.hoverAnimation, SkrytheModelAnimations.hover, ageInTicks, 1.0F);
      this.animate(entity.flappingAnimation, SkrytheModelAnimations.flapping, ageInTicks, 1.5F);
      this.animate(entity.stopFlyingAnimation, SkrytheModelAnimations.stop_flying, ageInTicks, 1.0F);
      this.animate(entity.flyingToHoverAnimation, SkrytheModelAnimations.flying_to_hover, ageInTicks, 1.0F);
      this.animate(entity.hoverToFlyingAnimation, SkrytheModelAnimations.hover_to_flying, ageInTicks, 1.0F);
      this.animate(entity.roarRightAnimation, SkrytheModelAnimations.roar_right, ageInTicks, 1.0F);
      this.animate(entity.roarLeftAnimation, SkrytheModelAnimations.roar_left, ageInTicks, 1.0F);
      this.animate(entity.roarFrontAnimation, SkrytheModelAnimations.roar_front, ageInTicks, 1.0F);
      this.animate(entity.tailswipeAnimation, SkrytheModelAnimations.tailswipe, ageInTicks, 1.0F);
      this.animate(entity.airRoarAnimation, SkrytheModelAnimations.air_roar, ageInTicks, 1.0F);
      this.animate(entity.wingSlapAnimation, SkrytheModelAnimations.wing_slap, ageInTicks, 1.0F);
      this.animate(entity.tailSlamAnimation, SkrytheModelAnimations.tail_slam, ageInTicks, 1.0F);
      this.animate(entity.frontBiteAnimation, SkrytheModelAnimations.front_bite, ageInTicks, 1.0F);
      this.animate(entity.chargeAnimation, SkrytheModelAnimations.charge, ageInTicks, 1.2F);
      this.animate(entity.chargeEndAnimation, SkrytheModelAnimations.charge_end, ageInTicks, 1.0F);
      this.animate(entity.chargeStartAnimation, SkrytheModelAnimations.charge_start, ageInTicks, 1.0F);
      this.animate(entity.frontFlinchAnimation, SkrytheModelAnimations.front_flinch, ageInTicks, 1.0F);
      this.animate(entity.groundStaggerAnimation, SkrytheModelAnimations.ground_stagger, ageInTicks, 0.8F);
      this.animate(entity.stompStartAnimation, SkrytheModelAnimations.stomp_start, ageInTicks, 1.0F);
      this.animate(entity.stompEndAnimation, SkrytheModelAnimations.stomp_end, ageInTicks, 1.0F);
      this.animate(entity.stompAnimation, SkrytheModelAnimations.stomp, ageInTicks, 1.0F);
      this.animate(entity.legStompAnimation, SkrytheModelAnimations.leg_stomp, ageInTicks, 1.3F);
      this.animate(entity.airTailswipeAnimation, SkrytheModelAnimations.air_tailswipe, ageInTicks, 1.0F);
      this.animate(entity.airBiteAnimation, SkrytheModelAnimations.air_bite, ageInTicks, 1.0F);
      this.animate(entity.airEnrageAnimation, SkrytheModelAnimations.air_enrage, ageInTicks, 0.8F);
      this.animate(entity.groundEnrageAnimation, SkrytheModelAnimations.ground_enrage, ageInTicks, 0.8F);
      this.animate(entity.rushAnimation, SkrytheModelAnimations.rush, ageInTicks, 0.8F);
      this.animate(entity.enragedFrontBiteBaseAnimation, SkrytheModelAnimations.enraged_front_bite_base, ageInTicks, 1.0F);
      this.animate(entity.enragedFrontBiteSuccessAnimation, SkrytheModelAnimations.enraged_front_bite_success, ageInTicks, 1.0F);
      this.animate(entity.enragedFrontBiteFailAnimation, SkrytheModelAnimations.enraged_front_bite_fail, ageInTicks, 1.0F);
      this.animate(entity.enragedRushBaseAnimation, SkrytheModelAnimations.enraged_rush_base, ageInTicks, 0.8F);
      this.animate(entity.enragedRushSlideAnimation, SkrytheModelAnimations.enraged_rush_slide, ageInTicks, 1.0F);
      this.animate(entity.enragedRushTurnAnimation, SkrytheModelAnimations.enraged_rush_turn, ageInTicks, 1.0F);
      this.animate(entity.enragedRushReRushAnimation, SkrytheModelAnimations.enraged_rush_rerush, ageInTicks, 1.0F);
      this.animate(entity.enragedRushEndAnimation, SkrytheModelAnimations.enraged_rush_end, ageInTicks, 1.0F);
      this.animate(entity.airKickAnimation, SkrytheModelAnimations.air_kick, ageInTicks, 0.8F);
      this.animate(entity.airOrbAnimation, SkrytheModelAnimations.air_orb, ageInTicks, 0.8F);
      this.animate(entity.groundOrbAnimation, SkrytheModelAnimations.ground_orb, ageInTicks, 0.8F);
      this.animate(entity.enragedAirOrbAnimation, SkrytheModelAnimations.enraged_air_orb, ageInTicks, 0.8F);
      this.animate(entity.aerialAssaultRiseAnimation, SkrytheModelAnimations.aerial_assault_rise, ageInTicks, 1.0F);
      this.animate(entity.aerialAssaultTransitionAnimation, SkrytheModelAnimations.aerial_assault_transition, ageInTicks, 1.0F);
      this.animate(entity.aerialAssaultDiveAnimation, SkrytheModelAnimations.aerial_assault_dive, ageInTicks, 1.0F);
      this.animate(entity.aerialAssaultCrashAnimation, SkrytheModelAnimations.aerial_assault_crash, ageInTicks, 1.0F);
      this.animate(entity.seismicRoarAnimation, SkrytheModelAnimations.seismic_roar, ageInTicks, 1.0F);
      this.animate(entity.airStaggerAnimation, SkrytheModelAnimations.air_stagger, ageInTicks, 0.8F);
      this.animate(entity.groundToppleAnimation, SkrytheModelAnimations.ground_topple, ageInTicks, 0.8F);
      this.animate(entity.airToppleFallAnimation, SkrytheModelAnimations.air_topple_fall, ageInTicks, 1.0F);
      this.animate(entity.airToppleCrashAnimation, SkrytheModelAnimations.air_topple_crash, ageInTicks, 0.8F);
      this.animate(entity.airToppleStartAnimation, SkrytheModelAnimations.air_topple_start, ageInTicks, 1.0F);
      this.animate(entity.turnRightAnimation, SkrytheModelAnimations.turn_right, ageInTicks, 1.0F);
      this.animate(entity.turnLeftAnimation, SkrytheModelAnimations.turn_left, ageInTicks, 1.0F);
      this.animate(entity.deathAnimation, SkrytheModelAnimations.death, ageInTicks, 0.8F);
      this.animate(entity.groundTailCutAnimation, SkrytheModelAnimations.ground_tail_cut, ageInTicks, 1.0F);
      this.animate(entity.airTailCutStartAnimation, SkrytheModelAnimations.air_tail_cut_start, ageInTicks, 1.0F);
      this.animate(entity.airTailCutFallAnimation, SkrytheModelAnimations.air_tail_cut_fall, ageInTicks, 1.0F);
      this.animate(entity.airTailCutCrashAnimation, SkrytheModelAnimations.air_tail_cut_crash, ageInTicks, 1.0F);
      this.animate(entity.groundRightWingBreakAnimation, SkrytheModelAnimations.ground_right_wing_break, ageInTicks, 0.8F);
      this.animate(entity.groundLeftWingBreakAnimation, SkrytheModelAnimations.ground_left_wing_break, ageInTicks, 0.8F);
      this.animate(entity.airRightWingBreakAnimation, SkrytheModelAnimations.air_right_wing_break, ageInTicks, 0.8F);
      this.animate(entity.airLeftWingBreakAnimation, SkrytheModelAnimations.air_left_wing_break, ageInTicks, 0.8F);
      this.animate(entity.orbFlyAnimation, SkrytheModelAnimations.orb_fly, ageInTicks, 1.0F);
      this.animate(entity.airDashTurnLeftAnimation, SkrytheModelAnimations.air_dash_turn_left, ageInTicks, 1.0F);
      this.animate(entity.airDashTurnRightAnimation, SkrytheModelAnimations.air_dash_turn_right, ageInTicks, 1.0F);
      this.animate(entity.airDashStopLeftAnimation, SkrytheModelAnimations.air_dash_stop_left, ageInTicks, 1.0F);
      this.animate(entity.airDashStopRightAnimation, SkrytheModelAnimations.air_dash_stop_right, ageInTicks, 1.0F);
      this.animate(entity.airDashMoveAnimation, SkrytheModelAnimations.air_dash_move, ageInTicks, 1.0F);
      this.animate(entity.airClawAnimation, SkrytheModelAnimations.air_claw, ageInTicks, 1.0F);
      this.animate(entity.airHaltAnimation, SkrytheModelAnimations.air_halt, ageInTicks, 1.0F);
      this.animate(entity.groundHaltAnimation, SkrytheModelAnimations.ground_halt, ageInTicks, 1.2F);
      this.animate(entity.airTailSlamAnimation, SkrytheModelAnimations.air_tail_slam, ageInTicks, 0.8F);
      this.animate(entity.startFlyFailAnimation, SkrytheModelAnimations.start_fly_fail, ageInTicks, 0.8F);
      this.animate(entity.walkBiteAnimation, SkrytheModelAnimations.walk_bite, ageInTicks, 1.0F);
      this.animate(entity.walkBiteEndAnimation, SkrytheModelAnimations.walk_bite_end, ageInTicks, 1.0F);
      this.animate(entity.frontBiteEndAnimation, SkrytheModelAnimations.front_bite_end, ageInTicks, 1.0F);
      this.animate(entity.rightFlinchAnimation, SkrytheModelAnimations.right_flinch, ageInTicks, 1.0F);
      this.animate(entity.leftFlinchAnimation, SkrytheModelAnimations.left_flinch, ageInTicks, 1.0F);
      this.animate(entity.bodyFlinchAnimation, SkrytheModelAnimations.body_flinch, ageInTicks, 1.0F);
      this.animate(entity.sitAnimation, SkrytheModelAnimations.sit, ageInTicks, 1.0F);
      this.animate(entity.sitStartAnimation, SkrytheModelAnimations.start_sit, ageInTicks, 1.0F);
      this.animate(entity.sitEndAnimation, SkrytheModelAnimations.end_sit, ageInTicks, 1.0F);
      Map<ModelPart, BoneTransform> currentState = new HashMap<>();
      this.root().getAllParts().forEach(part -> currentState.put(part, BoneTransform.from(part)));
      AnimationBlender blender = animState.getGlobalBlender();
      blender.detectTransition(currentState, 5.0F, ageInTicks, this.frameAnimHash, this.frameAnimHashHi);
      blender.applyBlending(currentState, ageInTicks);
      this.applyProceduralTurning(entity, ageInTicks, animState.getYawRotators(), animState.getPitchRotators());
   }

   private void applyHeadRotation(SkrytheEntity entity, float pNetHeadYaw, float pHeadPitch, float pAgeInTicks) {
      pNetHeadYaw = Mth.clamp(pNetHeadYaw, -30.0F, 30.0F);
      pHeadPitch = Mth.clamp(pHeadPitch, -25.0F, 45.0F);
      this.neck1.yRot = pNetHeadYaw * (float) (Math.PI / 180.0);
      this.neck1.xRot = pHeadPitch * (float) (Math.PI / 180.0);
   }

   private void applyProceduralTurning(SkrytheEntity entity, float ageInTicks, SmoothRotator[] yawRotators, SmoothRotator[] pitchRotators) {
      float stiffness = 0.05F;
      float damping = 0.65F;
      float bendFactor = 2.0F;
      float MAX_TURN_VELOCITY = 15.0F;
      float[] bendDistribution = new float[]{1.0F, 1.0F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F, -0.8F};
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
         pitchRotators[i].update(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot()), 0.05F, 0.65F);
      }

      for (int i = 0; i < this.spineBones.length; i++) {
         ModelPart bone = this.spineBones[i];
         bone.yRot = bone.yRot + yawRotators[i].getValue() * (float) (Math.PI / 180.0);
      }
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root().render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.Skrythe;
   }

   public Optional<ModelPart> getAnyDescendantWithName(String name) {
      return this.partCache.computeIfAbsent(name, x$0 -> super.getAnyDescendantWithName(x$0));
   }
}
