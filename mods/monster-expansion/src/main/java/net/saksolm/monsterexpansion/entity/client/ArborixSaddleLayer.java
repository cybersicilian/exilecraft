package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixSaddleLayer extends RenderLayer<ArborixEntity, ArborixModel<ArborixEntity>> {
   private static final ResourceLocation SADDLE_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/arborix_saddle.png");
   private final ArborixSaddleModel<ArborixEntity> saddleModel;

   public ArborixSaddleLayer(RenderLayerParent<ArborixEntity, ArborixModel<ArborixEntity>> pRenderer, Context context) {
      super(pRenderer);
      this.saddleModel = new ArborixSaddleModel<>(context.bakeLayer(ArborixSaddleModel.LAYER_LOCATION));
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      ArborixEntity entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      if (entity.isSaddled()) {
         this.copyBoneAnimations((ArborixModel<ArborixEntity>)this.getParentModel(), this.saddleModel);
         renderColoredCutoutModel(this.saddleModel, SADDLE_TEXTURE, poseStack, buffer, packedLight, entity, -1);
      }
   }

   private void copyBoneAnimations(ArborixModel<ArborixEntity> from, ArborixSaddleModel<ArborixEntity> to) {
      to.torso.copyFrom(from.torso);
      to.body.copyFrom(from.body);
      to.root.copyFrom(from.root);
      to.stomach.copyFrom(from.stomach);
      to.chest.copyFrom(from.chest);
      to.hip.copyFrom(from.hip);
      to.head.copyFrom(from.head);
      to.jaw.copyFrom(from.jaw);
      to.neck1.copyFrom(from.neck1);
      to.neck2.copyFrom(from.neck2);
      to.right_arm.copyFrom(from.right_arm);
      to.left_arm.copyFrom(from.left_arm);
      to.right_leg.copyFrom(from.right_leg);
      to.left_leg.copyFrom(from.left_leg);
      to.tail1.copyFrom(from.tail1);
      to.tail2.copyFrom(from.tail2);
      to.tail3.copyFrom(from.tail3);
      to.tail4.copyFrom(from.tail4);
      to.tail5.copyFrom(from.tail5);
   }
}
