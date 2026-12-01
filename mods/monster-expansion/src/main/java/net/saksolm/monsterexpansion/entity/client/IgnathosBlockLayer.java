package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

@OnlyIn(Dist.CLIENT)
public class IgnathosBlockLayer extends RenderLayer<IgnathosEntity, IgnathosModel<IgnathosEntity>> {
   public IgnathosBlockLayer(RenderLayerParent<IgnathosEntity, IgnathosModel<IgnathosEntity>> parent) {
      super(parent);
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      IgnathosEntity entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      BlockState state = entity.getHeldBlockState();
      if (state != null && !state.isAir()) {
         poseStack.pushPose();
         ((IgnathosModel)this.getParentModel()).translateToBlock(poseStack);
         poseStack.translate(-0.5, -0.5, -0.5);
         Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
         poseStack.popPose();
      }
   }
}
