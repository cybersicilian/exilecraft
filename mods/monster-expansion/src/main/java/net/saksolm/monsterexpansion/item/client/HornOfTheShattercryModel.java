package net.saksolm.monsterexpansion.item.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public class HornOfTheShattercryModel<T extends Entity> extends EntityModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
      new ResourceLocation("monsterexpansion", "horn_of_the_shattercry_model"), "main"
   );
   private final ModelPart bb_main;

   public HornOfTheShattercryModel(ModelPart root) {
      this.bb_main = root.getChild("bb_main");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition bb_main = partdefinition.addOrReplaceChild(
         "bb_main",
         CubeListBuilder.create()
            .texOffs(0, 77)
            .addBox(-3.0F, -45.0F, -5.0F, 6.0F, 15.0F, 5.0F, new CubeDeformation(0.0F))
            .texOffs(47, 33)
            .addBox(-5.0F, -65.3397F, -3.7155F, 10.0F, 12.0F, 11.0F, new CubeDeformation(0.0F))
            .texOffs(90, 0)
            .addBox(-2.0F, -66.3397F, 7.2845F, 4.0F, 13.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(55, 22)
            .addBox(-2.0F, -58.4475F, -12.2817F, 4.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(49, 58)
            .addBox(-1.6F, -30.0F, -4.0F, 3.0F, 29.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(42, 90)
            .addBox(-3.6F, -1.0F, -6.0F, 7.0F, 12.0F, 7.0F, new CubeDeformation(0.0F))
            .texOffs(83, 110)
            .addBox(-1.6F, -30.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -27.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -24.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -21.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -18.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -15.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -9.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -12.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -6.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F))
            .texOffs(83, 110)
            .addBox(-1.6F, -3.0F, -4.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.2F)),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      PartDefinition cube_r1 = bb_main.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(70, 22).addBox(-2.5F, -2.0F, -1.5F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(10.3025F, -71.2168F, -10.1779F, 0.9549F, -0.3526F, 2.6876F)
      );
      PartDefinition cube_r2 = bb_main.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(90, 16).addBox(-2.0F, 0.0F, 0.0F, 4.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -46.749F, -10.5716F, 0.829F, 0.0F, 0.0F)
      );
      PartDefinition cube_r3 = bb_main.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(66, 57)
            .addBox(-9.0F, -1.0F, -3.9F, 18.0F, 12.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(66, 57)
            .addBox(-9.0F, -1.0F, -11.9F, 18.0F, 12.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 62)
            .addBox(-9.0F, -1.0F, -7.9F, 18.0F, 12.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(66, 72)
            .addBox(-2.0F, -2.0F, -12.9F, 4.0F, 2.0F, 14.0F, new CubeDeformation(0.01F))
            .texOffs(0, 33)
            .addBox(-9.0F, -2.0F, -17.9F, 18.0F, 23.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(0, 0)
            .addBox(-7.0F, 0.0F, -12.9F, 14.0F, 19.0F, 13.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -65.3497F, 6.8455F, -0.8727F, 0.0F, 0.0F)
      );
      PartDefinition cube_r4 = bb_main.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(93, 89).addBox(-1.0F, 0.0F, 0.0F, 2.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -51.4475F, -12.2817F, 0.3491F, 0.0F, 0.0F)
      );
      PartDefinition cube_r5 = bb_main.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(70, 22).addBox(-2.5F, -2.0F, -1.5F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.9403F, -79.3301F, -0.638F, 0.0F, 0.3054F, 1.5708F)
      );
      PartDefinition cube_r6 = bb_main.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(90, 46).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.9403F, -81.8955F, -0.8137F, 0.0F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r7 = bb_main.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(90, 28).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(3.9403F, -81.8312F, -0.8903F, 0.0F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r8 = bb_main.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(90, 36).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.9403F, -84.1936F, -2.742F, 0.0F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r9 = bb_main.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(90, 36).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0597F, -84.1936F, -2.742F, 0.0F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r10 = bb_main.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(90, 28).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-4.0597F, -81.8312F, -0.8903F, 0.0F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r11 = bb_main.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(90, 46).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0597F, -81.8955F, -0.8137F, 0.0F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r12 = bb_main.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(70, 22).addBox(-2.5F, -2.0F, -1.5F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0597F, -79.3301F, -0.638F, 0.0F, 0.3054F, 1.5708F)
      );
      PartDefinition cube_r13 = bb_main.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create()
            .texOffs(90, 36)
            .addBox(-3.5391F, -2.5F, -1.2428F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(90, 28)
            .addBox(-1.5391F, -2.0F, -0.8428F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(90, 46)
            .addBox(-0.5391F, -2.5F, -1.2428F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.9403F, -64.3619F, -22.31F, -3.1416F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r14 = bb_main.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(70, 22).addBox(-0.4971F, -2.0F, 0.2346F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.9403F, -64.3619F, -22.31F, 0.0F, -1.4399F, -1.5708F)
      );
      PartDefinition cube_r15 = bb_main.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create()
            .texOffs(90, 36)
            .addBox(-3.5391F, -2.5F, -1.2428F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(90, 28)
            .addBox(-1.5391F, -2.0F, -0.8428F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(90, 46)
            .addBox(-0.5391F, -2.5F, -1.2428F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0597F, -64.3619F, -22.31F, -3.1416F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r16 = bb_main.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(70, 22).addBox(-0.4971F, -2.0F, 0.2346F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.0597F, -64.3619F, -22.31F, 0.0F, -1.4399F, -1.5708F)
      );
      PartDefinition cube_r17 = bb_main.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(90, 36)
            .addBox(-6.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(90, 28)
            .addBox(-4.0F, -2.0F, -3.0F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(90, 46)
            .addBox(-3.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.217F, -71.2767F, -10.2281F, -1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r18 = bb_main.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(70, 22).addBox(-5.0F, -2.0F, -3.0F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -69.2187F, -8.5013F, -0.9549F, -0.3526F, 0.454F)
      );
      PartDefinition cube_r19 = bb_main.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create()
            .texOffs(90, 36)
            .addBox(-6.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(90, 28)
            .addBox(-4.0F, -2.0F, -3.0F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(90, 46)
            .addBox(-3.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.217F, -77.2767F, -3.2281F, -1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r20 = bb_main.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create().texOffs(70, 22).addBox(-5.0F, -2.0F, -3.0F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -75.2187F, -1.5013F, -0.9549F, -0.3526F, 0.454F)
      );
      PartDefinition cube_r21 = bb_main.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(90, 36)
            .addBox(-6.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(90, 28)
            .addBox(-4.0F, -2.0F, -3.0F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(90, 46)
            .addBox(-3.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.217F, -65.0767F, -17.7281F, -1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r22 = bb_main.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create().texOffs(70, 22).addBox(-5.0F, -2.0F, -3.0F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-9.0F, -63.0187F, -16.0013F, -0.9549F, -0.3526F, 0.454F)
      );
      PartDefinition cube_r23 = bb_main.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create().texOffs(90, 46).addBox(1.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.217F, -71.2767F, -10.2281F, -1.5708F, 0.6981F, -1.5708F)
      );
      PartDefinition cube_r24 = bb_main.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create().texOffs(90, 28).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(11.717F, -72.8088F, -11.5137F, 1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r25 = bb_main.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(90, 36).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(11.817F, -75.1069F, -13.4421F, 1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r26 = bb_main.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(90, 36).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(11.817F, -81.1069F, -6.4421F, 1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r27 = bb_main.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create().texOffs(90, 28).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(11.717F, -78.8088F, -4.5137F, 1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r28 = bb_main.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create().texOffs(90, 46).addBox(1.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.217F, -77.2767F, -3.2281F, -1.5708F, 0.6981F, -1.5708F)
      );
      PartDefinition cube_r29 = bb_main.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create().texOffs(70, 22).addBox(-2.5F, -2.0F, -1.5F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(10.3025F, -77.2168F, -3.1779F, 0.9549F, -0.3526F, 2.6876F)
      );
      PartDefinition cube_r30 = bb_main.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create().texOffs(90, 46).addBox(1.0F, -2.5F, -3.4F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(13.217F, -65.0767F, -17.7281F, -1.5708F, 0.6981F, -1.5708F)
      );
      PartDefinition cube_r31 = bb_main.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create().texOffs(90, 36).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(11.817F, -68.9069F, -20.9421F, 1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r32 = bb_main.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create().texOffs(90, 28).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(11.717F, -66.6088F, -19.0137F, 1.5708F, -0.6981F, 1.5708F)
      );
      PartDefinition cube_r33 = bb_main.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create().texOffs(70, 22).addBox(-2.5F, -2.0F, -1.5F, 5.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(10.3025F, -65.0168F, -17.6779F, 0.9549F, -0.3526F, 2.6876F)
      );
      PartDefinition cube_r34 = bb_main.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create().texOffs(55, 0).addBox(-4.0F, -12.0F, -2.0F, 8.0F, 12.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -44.0F, -3.0F, -0.3054F, 0.0F, 0.0F)
      );
      PartDefinition cube_r35 = bb_main.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create().texOffs(23, 77).addBox(-3.0F, -14.0F, -4.0F, 7.0F, 14.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.5F, -30.0F, 0.0F, -0.2618F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 128, 128);
   }

   public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.bb_main.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}
