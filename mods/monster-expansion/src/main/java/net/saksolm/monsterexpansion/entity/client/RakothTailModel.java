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
import net.saksolm.monsterexpansion.entity.animations.RakothTailModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.RakothTailEntity;

public class RakothTailModel<T extends RakothTailEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "rakothtailmodel"), "main");
   private final ModelPart root;
   private final ModelPart tail6;
   private final ModelPart tail7;
   private final ModelPart tail8;

   public RakothTailModel(ModelPart root) {
      this.root = root.getChild("root");
      this.tail6 = this.root.getChild("tail6");
      this.tail7 = this.tail6.getChild("tail7");
      this.tail8 = this.tail7.getChild("tail8");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
      PartDefinition tail6 = root.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create().texOffs(194, 55).addBox(-11.0F, 4.2516F, -32.6163F, 22.0F, 14.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -19.79F, -1.3121F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r1 = tail6.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(348, 386)
            .mirror()
            .addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0F, 9.9346F, -14.146F, 0.5354F, -0.0309F, 1.5969F)
      );
      PartDefinition cube_r2 = tail6.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(395, 222)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, 1.9346F, -18.146F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r3 = tail6.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(223, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, 1.9346F, -18.146F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r4 = tail6.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(348, 386).addBox(-3.0F, -3.5777F, -12.0024F, 6.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.0F, 9.9346F, -14.146F, 0.5354F, 0.0309F, -1.5969F)
      );
      PartDefinition cube_r5 = tail6.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, 1.9346F, -18.146F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r6 = tail6.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, 1.9346F, -18.146F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition tail7 = tail6.addOrReplaceChild(
         "tail7",
         CubeListBuilder.create().texOffs(190, 171).addBox(-13.0F, -4.0F, 0.0F, 26.0F, 13.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 8.2516F, -10.6163F, 0.1745F, 0.0F, 0.0F)
      );
      PartDefinition cube_r7 = tail7.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create()
            .texOffs(397, 81)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r8 = tail7.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create()
            .texOffs(287, 157)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r9 = tail7.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(395, 222)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r10 = tail7.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(223, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r11 = tail7.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(397, 81).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r12 = tail7.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(287, 157).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r13 = tail7.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r14 = tail7.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r15 = tail7.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r16 = tail7.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 0.6981F, 0.0F, 0.0F)
      );
      PartDefinition tail8 = tail7.addOrReplaceChild(
         "tail8",
         CubeListBuilder.create().texOffs(192, 121).addBox(-13.0F, -4.0F, 0.0F, 26.0F, 13.0F, 22.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -3.8203F, 21.6658F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition cube_r17 = tail8.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(397, 198)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -0.317F, 22.4702F, 0.2695F, -0.1231F, 1.534F)
      );
      PartDefinition cube_r18 = tail8.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create()
            .texOffs(291, 0)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(8.0F, -0.317F, 22.4702F, -0.0796F, -0.1231F, 1.534F)
      );
      PartDefinition cube_r19 = tail8.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create()
            .texOffs(397, 130)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r20 = tail8.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(289, 121)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, 1.3963F)
      );
      PartDefinition cube_r21 = tail8.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(395, 222)
            .mirror()
            .addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r22 = tail8.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create()
            .texOffs(223, 286)
            .mirror()
            .addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F))
            .mirror(false),
         PartPose.offsetAndRotation(9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, 0.2618F)
      );
      PartDefinition cube_r23 = tail8.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create().texOffs(397, 198).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.0F, -0.317F, 22.4702F, 0.2695F, 0.1231F, -1.534F)
      );
      PartDefinition cube_r24 = tail8.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create().texOffs(291, 0).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-8.0F, -0.317F, 22.4702F, -0.0796F, 0.1231F, -1.534F)
      );
      PartDefinition cube_r25 = tail8.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(397, 130).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 1.0472F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r26 = tail8.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(289, 121).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-16.0F, -0.317F, 15.4702F, 0.6981F, 0.0F, -1.3963F)
      );
      PartDefinition cube_r27 = tail8.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 1.0472F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r28 = tail8.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.05F)),
         PartPose.offsetAndRotation(-9.0F, -8.317F, 15.4702F, 0.6981F, 0.0F, -0.2618F)
      );
      PartDefinition cube_r29 = tail8.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create().texOffs(395, 222).addBox(-3.0F, -4.1143F, -2.7556F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 1.0472F, 0.0F, 0.0F)
      );
      PartDefinition cube_r30 = tail8.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create().texOffs(223, 286).addBox(-3.0F, -5.5777F, -12.0024F, 6.0F, 10.0F, 22.0F, new CubeDeformation(0.051F)),
         PartPose.offsetAndRotation(0.0F, -8.317F, 11.4702F, 0.6981F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 512, 512);
   }

   public void setupAnim(RakothTailEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(entity.fallAnimation, RakothTailModelAnimations.fall, ageInTicks, 1.0F);
      this.animate(entity.flingAnimation, RakothTailModelAnimations.fling, ageInTicks, 1.0F);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.root;
   }
}
