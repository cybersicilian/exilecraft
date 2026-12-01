package net.saksolm.monsterexpansion.item.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.animation.AnimationChannel.Interpolations;
import net.minecraft.client.animation.AnimationChannel.Targets;
import net.minecraft.client.animation.AnimationDefinition.Builder;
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
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;

public class CharcrawModel<T extends Entity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "charcrawmodel"), "main");
   private final ModelPart root;
   private final ModelPart bottom_jaw;
   private final ModelPart top_jaw;
   public static final AnimationDefinition CHARGE = Builder.withLength(1.5F)
      .addAnimation(
         "top_jaw",
         new AnimationChannel(
            Targets.ROTATION,
            new Keyframe[]{
               new Keyframe(0.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.25F, KeyframeAnimations.degreeVec(-32.5F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.2917F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.75F, KeyframeAnimations.degreeVec(-32.5F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.7917F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(1.4583F, KeyframeAnimations.degreeVec(-32.5F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(1.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM)
            }
         )
      )
      .addAnimation(
         "bottom_jaw",
         new AnimationChannel(
            Targets.ROTATION,
            new Keyframe[]{
               new Keyframe(0.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.25F, KeyframeAnimations.degreeVec(30.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.2917F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.75F, KeyframeAnimations.degreeVec(30.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(0.7917F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(1.4583F, KeyframeAnimations.degreeVec(30.0F, 0.0F, 0.0F), Interpolations.CATMULLROM),
               new Keyframe(1.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), Interpolations.CATMULLROM)
            }
         )
      )
      .build();

   public CharcrawModel(ModelPart root) {
      this.root = root.getChild("root");
      this.bottom_jaw = this.root.getChild("bottom_jaw");
      this.top_jaw = this.root.getChild("top_jaw");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild(
         "root",
         CubeListBuilder.create()
            .texOffs(82, 54)
            .addBox(-4.0F, -1.0F, -2.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(42, 101)
            .addBox(-2.0F, -9.0F, 0.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(62, 31)
            .addBox(-5.0F, -2.0F, -3.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(29, 124)
            .addBox(-8.0F, -12.0F, -3.0F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(29, 124)
            .addBox(-8.0F, -12.0F, 4.0F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(24, 118)
            .addBox(2.0F, -12.0F, -6.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(24, 118)
            .addBox(-5.0F, -12.0F, -6.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(29, 124)
            .addBox(3.0F, -12.0F, -3.0F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(24, 118)
            .addBox(-5.0F, -12.0F, 5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(24, 118)
            .addBox(2.0F, -12.0F, 5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(29, 124)
            .addBox(3.0F, -12.0F, 4.0F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(71, 83)
            .addBox(-5.0F, -10.0F, -8.0F, 8.0F, 1.0F, 18.0F, new CubeDeformation(0.0F))
            .texOffs(76, 119)
            .addBox(-10.0F, -10.0F, -3.0F, 18.0F, 1.0F, 8.0F, new CubeDeformation(0.01F))
            .texOffs(104, 62)
            .addBox(-5.0F, -9.0F, 6.0F, 8.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(68, 72)
            .addBox(-2.0F, -8.0F, 7.5F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offset(1.0F, 7.0F, -1.0F)
      );
      PartDefinition cube_r1 = root.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(78, 67)
            .addBox(-1.0F, 0.0F, -8.0F, 2.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(78, 67)
            .mirror()
            .addBox(15.0F, 0.0F, -8.0F, 2.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-9.0F, -9.0F, 5.0F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r2 = root.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(104, 68).addBox(-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, 9.5F, -0.5672F, 0.0F, 0.0F)
      );
      PartDefinition cube_r3 = root.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(116, 43).addBox(-1.5F, -2.5F, -1.5F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.9F, 28.5F, 1.0F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r4 = root.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(22, 109).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.0F, -67.0F, 2.0F, 0.0F, 0.0F, 0.7854F)
      );
      PartDefinition cube_r5 = root.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(116, 37).addBox(-2.0F, -1.0F, -1.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -67.0F, 3.8F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition cube_r6 = root.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(116, 37).addBox(-2.0F, -1.0F, -1.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -67.0F, -1.8F, 2.3562F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r7 = root.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(22, 109).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-3.0F, -67.0F, 1.0F, 3.1416F, 0.0F, 2.3562F)
      );
      PartDefinition cube_r8 = root.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(109, 10).addBox(-3.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -44.0F, -2.4F, 2.3562F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r9 = root.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(52, 93).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0F, -44.0F, 0.5F, 0.0F, 0.0F, -0.7854F)
      );
      PartDefinition cube_r10 = root.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(52, 93).addBox(-1.0F, -1.0F, -3.5F, 2.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.0F, -44.0F, 1.0F, -3.1416F, 0.0F, -2.3562F)
      );
      PartDefinition cube_r11 = root.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(109, 10).addBox(-3.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -44.0F, 4.4F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition cube_r12 = root.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(43, 103).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, -21.0F, 1.0F, 0.0F, 0.0F, -0.7854F)
      );
      PartDefinition cube_r13 = root.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(43, 103).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, -21.0F, 1.0F, 3.1416F, 0.0F, -2.3562F)
      );
      PartDefinition cube_r14 = root.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(85, 103).addBox(-4.0F, -1.0F, -1.0F, 8.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -21.0F, 5.0F, -2.3562F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r15 = root.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(85, 103).addBox(-4.0F, -1.0F, -1.0F, 8.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -21.0F, -3.0F, 0.7854F, 0.0F, 0.0F)
      );
      PartDefinition cube_r16 = root.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(53, 115).addBox(0.0F, -2.0F, -4.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, -9.0F, 5.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r17 = root.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create().texOffs(116, 32).addBox(0.0F, -2.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, -9.0F, 0.0F, 0.0F, 0.0F, 0.3927F)
      );
      PartDefinition cube_r18 = root.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(44, 118).addBox(0.0F, -2.0F, 0.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, -9.0F, -3.0F, -0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r19 = root.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create().texOffs(116, 27).addBox(-4.0F, -2.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, -9.0F, 0.0F, 0.0F, 0.0F, -0.3927F)
      );
      PartDefinition cube_r20 = root.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create().texOffs(35, 115).addBox(0.0F, 0.0F, -4.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, -2.0F, 5.0F, -0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r21 = root.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create().texOffs(109, 15).addBox(0.0F, 0.0F, 0.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.0F, -2.0F, -3.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r22 = root.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create().texOffs(0, 118).addBox(-4.0F, 0.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, -2.0F, 0.0F, 0.0F, 0.0F, 0.3927F)
      );
      PartDefinition cube_r23 = root.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create().texOffs(109, 22).addBox(0.0F, 0.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, -2.0F, 0.0F, 0.0F, 0.0F, -0.3927F)
      );
      PartDefinition cube_r24 = root.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(49, 0)
            .addBox(-2.0F, -70.0F, -1.0F, 2.0F, 44.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(62, 0)
            .addBox(-2.0F, -26.0F, -1.0F, 2.0F, 26.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(3.0F, -22.0F, 0.0F, 0.0F, -0.0019F, -0.0436F)
      );
      PartDefinition cube_r25 = root.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create()
            .texOffs(36, 0)
            .addBox(0.0F, -70.0F, -1.0F, 2.0F, 44.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(0, 62)
            .addBox(0.0F, -26.0F, -1.0F, 2.0F, 26.0F, 4.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-5.0F, -22.0F, 0.0F, 0.0F, 0.0019F, 0.0436F)
      );
      PartDefinition cube_r26 = root.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(27, 0).addBox(0.0F, -59.0F, 0.0F, 2.0F, 59.0F, 2.0F, new CubeDeformation(0.005F)),
         PartPose.offsetAndRotation(-5.0F, -22.0F, -3.0F, -0.0262F, 0.0011F, 0.0436F)
      );
      PartDefinition cube_r27 = root.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create().texOffs(18, 0).addBox(-2.0F, -59.0F, 0.0F, 2.0F, 59.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, -22.0F, -3.0F, -0.0262F, -0.0011F, -0.0436F)
      );
      PartDefinition cube_r28 = root.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create()
            .texOffs(19, 94)
            .addBox(0.0F, -44.0F, 0.0F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(35, 71)
            .addBox(-1.0F, -26.0F, 0.0F, 4.0F, 26.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-2.0F, -22.0F, -3.0F, -0.0261F, 0.0F, 0.0F)
      );
      PartDefinition cube_r29 = root.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create()
            .texOffs(69, 41)
            .addBox(-1.0F, -26.0F, -2.0F, 4.0F, 26.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(59, 71)
            .addBox(0.0F, -44.0F, -2.0F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-2.0F, -22.0F, 5.0F, 0.0261F, 0.0F, 0.0F)
      );
      PartDefinition cube_r30 = root.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create().texOffs(9, 0).addBox(0.0F, -59.0F, -2.0F, 2.0F, 59.0F, 2.0F, new CubeDeformation(0.005F)),
         PartPose.offsetAndRotation(-5.0F, -22.0F, 5.0F, 0.0262F, -0.0011F, 0.0436F)
      );
      PartDefinition cube_r31 = root.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -59.0F, -2.0F, 2.0F, 59.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.0F, -22.0F, 5.0F, 0.0262F, 0.0011F, -0.0436F)
      );
      PartDefinition cube_r32 = root.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create().texOffs(64, 103).addBox(-4.0F, -6.5F, -1.0F, 8.0F, 13.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-1.0F, -15.6121F, 6.5636F, 2.7489F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r33 = root.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create().texOffs(106, 79).addBox(0.0F, 0.0F, -3.0F, 2.0F, 13.0F, 8.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-5.0F, -22.0F, 0.0F, 0.0F, 0.0F, 0.3927F)
      );
      PartDefinition cube_r34 = root.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create().texOffs(106, 79).addBox(-1.0F, -6.5F, -4.0F, 2.0F, 13.0F, 8.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(4.5636F, -15.6121F, 1.0F, -3.1416F, 0.0F, 2.7489F)
      );
      PartDefinition cube_r35 = root.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create().texOffs(91, 29).addBox(-0.4F, -0.5F, -8.1F, 5.0F, 1.0F, 7.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(5.5F, -9.5F, 1.0F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r36 = root.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create()
            .texOffs(0, 93)
            .addBox(-5.1F, -0.5F, -0.1F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(5, 94)
            .addBox(-5.1F, 2.5F, -0.5F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(0, 100)
            .addBox(-5.1F, 5.5F, -1.6F, 3.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.5F, -17.5F, 7.5F, 0.0F, -0.7854F, 0.0F)
      );
      PartDefinition cube_r37 = root.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create()
            .texOffs(99, 12)
            .addBox(-4.1F, -10.1F, -0.5F, 3.0F, 8.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(99, 12)
            .addBox(-4.1F, -10.1F, -7.5F, 3.0F, 8.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.0F, -10.0F, 4.5F, 0.0F, 0.0F, -0.3927F)
      );
      PartDefinition cube_r38 = root.addOrReplaceChild(
         "cube_r38",
         CubeListBuilder.create()
            .texOffs(99, 0)
            .addBox(-0.5F, -10.1F, -4.1F, 1.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(99, 0)
            .addBox(-7.5F, -10.1F, -4.1F, 1.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.5F, -10.0F, 10.0F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r39 = root.addOrReplaceChild(
         "cube_r39",
         CubeListBuilder.create()
            .texOffs(99, 0)
            .addBox(-0.5F, -10.1F, 1.1F, 1.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(99, 0)
            .addBox(6.5F, -10.1F, 1.1F, 1.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.5F, -10.0F, -8.0F, -0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r40 = root.addOrReplaceChild(
         "cube_r40",
         CubeListBuilder.create()
            .texOffs(99, 12)
            .addBox(1.1F, -10.1F, -0.5F, 3.0F, 8.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(99, 12)
            .addBox(1.1F, -10.1F, -7.5F, 3.0F, 8.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.0F, -10.0F, 4.5F, 0.0F, 0.0F, 0.3927F)
      );
      PartDefinition cube_r41 = root.addOrReplaceChild(
         "cube_r41",
         CubeListBuilder.create().texOffs(91, 29).addBox(-0.4F, -0.5F, 1.1F, 5.0F, 2.0F, 7.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(5.5F, -9.5F, 1.0F, 0.0F, -0.7854F, 0.0F)
      );
      PartDefinition cube_r42 = root.addOrReplaceChild(
         "cube_r42",
         CubeListBuilder.create().texOffs(91, 29).addBox(-4.6F, -0.5F, -8.1F, 5.0F, 1.0F, 7.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(-7.5F, -9.5F, 1.0F, 0.0F, -0.7854F, 0.0F)
      );
      PartDefinition cube_r43 = root.addOrReplaceChild(
         "cube_r43",
         CubeListBuilder.create().texOffs(91, 29).addBox(-4.6F, -0.5F, 1.1F, 5.0F, 2.0F, 7.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(-7.5F, -9.5F, 1.0F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r44 = root.addOrReplaceChild(
         "cube_r44",
         CubeListBuilder.create()
            .texOffs(0, 100)
            .addBox(-5.1F, 5.5F, -4.4F, 3.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(5, 94)
            .addBox(-5.1F, 2.5F, -3.5F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(0, 93)
            .addBox(-5.1F, -0.5F, -2.9F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.5F, -17.5F, -5.5F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r45 = root.addOrReplaceChild(
         "cube_r45",
         CubeListBuilder.create()
            .texOffs(0, 100)
            .addBox(2.1F, 5.5F, -1.6F, 3.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(5, 94)
            .addBox(3.1F, 2.5F, -0.5F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(0, 93)
            .addBox(4.1F, -0.5F, -0.1F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.5F, -17.5F, 7.5F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r46 = root.addOrReplaceChild(
         "cube_r46",
         CubeListBuilder.create()
            .texOffs(0, 93)
            .addBox(4.1F, -0.5F, -2.9F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(5, 94)
            .addBox(3.1F, 2.5F, -3.5F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(0, 100)
            .addBox(2.1F, 5.5F, -4.4F, 3.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.5F, -17.5F, -5.5F, 0.0F, -0.7854F, 0.0F)
      );
      PartDefinition cube_r47 = root.addOrReplaceChild(
         "cube_r47",
         CubeListBuilder.create().texOffs(64, 103).addBox(-5.0F, 0.0F, 0.0F, 8.0F, 13.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(0.0F, -22.0F, -3.0F, -0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r48 = root.addOrReplaceChild(
         "cube_r48",
         CubeListBuilder.create().texOffs(24, 62).addBox(-1.0F, 0.0F, -2.0F, 1.0F, 27.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.1777F, -0.9743F, 1.0F, 0.0F, 0.0F, 0.0873F)
      );
      PartDefinition cube_r49 = root.addOrReplaceChild(
         "cube_r49",
         CubeListBuilder.create().texOffs(75, 0).addBox(-2.0F, 0.0F, -1.0F, 4.0F, 27.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -0.9743F, 4.1777F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r50 = root.addOrReplaceChild(
         "cube_r50",
         CubeListBuilder.create().texOffs(13, 62).addBox(0.0F, 0.0F, -2.0F, 1.0F, 27.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.1777F, -0.9743F, 1.0F, 0.0F, 0.0F, -0.0873F)
      );
      PartDefinition cube_r51 = root.addOrReplaceChild(
         "cube_r51",
         CubeListBuilder.create().texOffs(48, 71).addBox(-2.0F, 0.0F, 0.0F, 4.0F, 27.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, -0.9743F, -2.1777F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition bottom_jaw = root.addOrReplaceChild("bottom_jaw", CubeListBuilder.create(), PartPose.offset(-1.0F, -80.9756F, -1.3132F));
      PartDefinition cube_r52 = bottom_jaw.addOrReplaceChild(
         "cube_r52",
         CubeListBuilder.create().texOffs(102, 104).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.2526F, 1.1076F, 0.6346F, -0.678F, -0.4326F)
      );
      PartDefinition cube_r53 = bottom_jaw.addOrReplaceChild(
         "cube_r53",
         CubeListBuilder.create().texOffs(0, 108).addBox(-2.0F, -66.0F, 0.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(4.0F, 58.9756F, -1.6868F, -0.0262F, -0.0011F, -0.0436F)
      );
      PartDefinition cube_r54 = bottom_jaw.addOrReplaceChild(
         "cube_r54",
         CubeListBuilder.create().texOffs(9, 108).addBox(0.0F, -66.0F, 0.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.005F)),
         PartPose.offsetAndRotation(-4.0F, 58.9756F, -1.6868F, -0.0262F, 0.0011F, 0.0436F)
      );
      PartDefinition top_jaw = root.addOrReplaceChild("top_jaw", CubeListBuilder.create(), PartPose.offset(-1.0044F, -79.9972F, 3.3604F));
      PartDefinition cube_r55 = top_jaw.addOrReplaceChild(
         "cube_r55",
         CubeListBuilder.create().texOffs(33, 100).addBox(0.0F, -11.0F, -2.5F, 1.0F, 11.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.4656F, 0.0854F, -0.377F, 0.026F, 0.0034F, -0.1309F)
      );
      PartDefinition cube_r56 = top_jaw.addOrReplaceChild(
         "cube_r56",
         CubeListBuilder.create().texOffs(107, 53).addBox(-1.0F, -67.0F, -3.0F, 4.0F, 5.0F, 3.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(-0.9956F, 57.9972F, 1.6396F, 0.0261F, 0.0019F, -1.0E-4F)
      );
      PartDefinition cube_r57 = top_jaw.addOrReplaceChild(
         "cube_r57",
         CubeListBuilder.create().texOffs(109, 0).addBox(0.0F, -63.0F, -4.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.9956F, 57.9972F, 1.6396F, 0.0261F, 0.0F, 0.0F)
      );
      PartDefinition cube_r58 = top_jaw.addOrReplaceChild(
         "cube_r58",
         CubeListBuilder.create().texOffs(107, 38).addBox(-1.0F, -11.0F, -2.5F, 1.0F, 11.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.4745F, 0.0854F, -0.377F, 0.026F, -0.0034F, 0.1309F)
      );
      PartDefinition cube_r59 = top_jaw.addOrReplaceChild(
         "cube_r59",
         CubeListBuilder.create().texOffs(82, 41).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0044F, -11.3101F, -0.9933F, 2.4844F, -0.5484F, 2.5474F)
      );
      return LayerDefinition.create(meshdefinition, 128, 128);
   }

   public void setupItemAnim(AnimationState chargeState, float ageInTicks) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(chargeState, CHARGE, ageInTicks, 1.0F);
   }

   public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root().render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.root;
   }
}
