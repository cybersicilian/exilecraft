package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosTailCutLayer<T extends IgnathosEntity, M extends IgnathosModel<T>> extends RenderLayer<T, M> {
   private static final ResourceLocation TAILCUT_LAYER = new ResourceLocation("monsterexpansion", "textures/entity/ignathos_tailcut_layer.png");

   public IgnathosTailCutLayer(RenderLayerParent<T, M> pRenderer) {
      super(pRenderer);
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      T entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTicks,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      if (entity.isTailCut()) {
         VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityTranslucent(TAILCUT_LAYER));
         int fullBright = 15728640;
         ((IgnathosModel)this.getParentModel()).renderToBuffer(poseStack, vertexConsumer, fullBright, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
      }
   }
}
