package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.client.ModRenderTypes;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheEnrageLayer<T extends SkrytheEntity, M extends SkrytheModel<T>> extends RenderLayer<T, M> {
   private static final ResourceLocation ENRAGED_EYES = new ResourceLocation("monsterexpansion", "textures/entity/skrythe_enrage_layer.png");

   public SkrytheEnrageLayer(RenderLayerParent<T, M> pRenderer) {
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
      if (entity.isEnraged()) {
         VertexConsumer vertexConsumer = buffer.getBuffer(ModRenderTypes.getGlowingTranslucent(ENRAGED_EYES));
         int fullBright = 15728640;
         ((SkrytheModel)this.getParentModel()).renderToBuffer(poseStack, vertexConsumer, fullBright, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
      }
   }
}
