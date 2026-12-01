package net.saksolm.monsterexpansion.item.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SpireShellBulwarkRenderer extends BlockEntityWithoutLevelRenderer {
   public static final ResourceLocation TEXTURE = new ResourceLocation("monsterexpansion", "textures/item/spire_shell_bulwark.png");
   private final SpireShellBulwarkModel model = new SpireShellBulwarkModel(Minecraft.getInstance().getEntityModels().bakeLayer(SpireShellBulwarkModel.LAYER_LOCATION));

   public SpireShellBulwarkRenderer() {
      super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
   }

   public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
      poseStack.pushPose();
      poseStack.translate(0.5, 0.0, 0.5);
      poseStack.scale(1.0F, -1.0F, -1.0F);
      VertexConsumer vertexConsumer = ItemRenderer.getFoilBufferDirect(buffer, RenderType.entityCutout(TEXTURE), false, stack.hasFoil());
      this.model.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
      poseStack.popPose();
   }
}
