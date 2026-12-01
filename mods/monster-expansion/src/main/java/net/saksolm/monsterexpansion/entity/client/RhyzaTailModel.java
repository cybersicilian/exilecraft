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
import net.saksolm.monsterexpansion.entity.animations.RhyzaTailModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.RhyzaTailEntity;

public class RhyzaTailModel<T extends RhyzaTailEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "rhyzatailmodel"), "main");
   private final ModelPart tail;
   private final ModelPart right_tail_3;
   private final ModelPart right_tail_4;

   public RhyzaTailModel(ModelPart root) {
      this.tail = root.getChild("tail");
      this.right_tail_3 = this.tail.getChild("right_tail_3");
      this.right_tail_4 = this.right_tail_3.getChild("right_tail_4");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition tail = partdefinition.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(-1.0F, 21.4618F, 1.113F));
      PartDefinition right_tail_3 = tail.addOrReplaceChild("right_tail_3", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.3927F, 0.0F, 0.0F));
      PartDefinition cube_r1 = right_tail_3.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(140, 10)
            .mirror()
            .addBox(-6.0F, -9.0F, 38.0F, 3.0F, 3.0F, 14.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 28.7403F, -45.8582F, 0.3927F, 0.0F, 0.0F)
      );
      PartDefinition right_tail_4 = right_tail_3.addOrReplaceChild("right_tail_4", CubeListBuilder.create(), PartPose.offset(0.0F, 0.7403F, -0.8582F));
      PartDefinition cube_r2 = right_tail_4.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(117, 10)
            .mirror()
            .addBox(-5.5F, -9.0F, 52.0F, 2.0F, 2.0F, 18.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(118, 19)
            .mirror()
            .addBox(-6.5F, -10.0F, 70.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.0F, 28.0F, -45.0F, 0.3927F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root().render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.tail;
   }

   public void setupAnim(RhyzaTailEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(entity.fallAnimation, RhyzaTailModelAnimations.fall, ageInTicks, 1.0F);
      this.animate(entity.flingAnimation, RhyzaTailModelAnimations.fling, ageInTicks, 1.0F);
   }
}
