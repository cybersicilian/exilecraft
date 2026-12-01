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
import net.saksolm.monsterexpansion.entity.animations.IgnathosTailModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.IgnathosTailEntity;

public class IgnathosTailModel<T extends IgnathosTailEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "ignathostailmodel"), "main");
   private final ModelPart root;
   private final ModelPart tail4;
   private final ModelPart tail5;
   private final ModelPart tail6;

   public IgnathosTailModel(ModelPart root) {
      this.root = root.getChild("root");
      this.tail4 = this.root.getChild("tail4");
      this.tail5 = this.tail4.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 15.1381F, -23.9031F));
      PartDefinition tail4 = root.addOrReplaceChild(
         "tail4",
         CubeListBuilder.create()
            .texOffs(192, 39)
            .addBox(-3.0F, -1.9512F, -24.0644F, 6.0F, 6.0F, 18.0F, new CubeDeformation(0.0F))
            .texOffs(117, -16)
            .addBox(0.0F, -5.9512F, -25.0644F, 0.0F, 5.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 2.0F, 24.0F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail5 = tail4.addOrReplaceChild(
         "tail5",
         CubeListBuilder.create()
            .texOffs(165, 57)
            .addBox(-2.0F, -1.0F, 0.0F, 4.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
            .texOffs(117, -20)
            .addBox(0.0F, -3.0F, -1.0F, 0.0F, 3.0F, 20.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -0.9512F, -6.0644F, -0.0436F, 0.0F, 0.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create().texOffs(192, 64).addBox(-1.0F, 0.0F, 0.0F, 2.0F, 4.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, 18.0F, -0.0873F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   public void setupAnim(IgnathosTailEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(entity.fallAnimation, IgnathosTailModelAnimations.fall, ageInTicks, 1.0F);
      this.animate(entity.flingAnimation, IgnathosTailModelAnimations.fling, ageInTicks, 1.0F);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.root;
   }
}
