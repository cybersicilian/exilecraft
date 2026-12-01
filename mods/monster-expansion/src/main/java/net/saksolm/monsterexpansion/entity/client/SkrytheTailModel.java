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
import net.saksolm.monsterexpansion.entity.animations.SkrytheTailModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.SkrytheTailEntity;

public class SkrytheTailModel<T extends SkrytheTailEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "skrythetailmodel"), "main");
   private final ModelPart tail;
   private final ModelPart tail4;
   private final ModelPart tail5;
   private final ModelPart tail6;
   private final ModelPart tail7;

   public SkrytheTailModel(ModelPart root) {
      this.tail = root.getChild("tail");
      this.tail4 = this.tail.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
      this.tail7 = this.tail6.getChild("tail7");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition tail = partdefinition.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0F, 15.0404F, 0.0209F));
      PartDefinition tail4 = tail.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F));
      PartDefinition tail4_r1 = tail4.addOrReplaceChild(
         "tail4_r1",
         CubeListBuilder.create().texOffs(269, 143).addBox(-4.0F, 0.0958F, -0.5397F, 8.0F, 9.0F, 15.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -6.3348F, -38.3128F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild("tail5", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -5.3348F, -24.3128F, -0.0436F, 0.0F, 0.0F));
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
      return LayerDefinition.create(meshdefinition, 512, 512);
   }

   public void setupAnim(SkrytheTailEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(entity.fallAnimation, SkrytheTailModelAnimations.fall, ageInTicks, 1.0F);
      this.animate(entity.flingAnimation, SkrytheTailModelAnimations.fling, ageInTicks, 1.0F);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.tail.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.tail;
   }
}
