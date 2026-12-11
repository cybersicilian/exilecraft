package net.saksolm.monsterexpansion.item.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.saksolm.monsterexpansion.item.CharcrawItem;
import net.saksolm.monsterexpansion.item.MonsterWeapons;

@OnlyIn(Dist.CLIENT)
public class CharcrawRenderer extends BlockEntityWithoutLevelRenderer {
   public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/item/charcraw.png");
   private final CharcrawModel model;
   private final AnimationState chargeState = new AnimationState();

   public CharcrawRenderer() {
      super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
      this.model = new CharcrawModel(Minecraft.getInstance().getEntityModels().bakeLayer(CharcrawModel.LAYER_LOCATION));
   }

   public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
      float ageInTicks = (float)(System.currentTimeMillis() % 3600000L) / 50.0F;
      LocalPlayer player = Minecraft.getInstance().player;
      boolean charging = player != null && player.isUsingItem() && MonsterWeapons.of(player.getUseItem()) instanceof CharcrawItem;
      if (charging) {
         this.chargeState.startIfStopped((int)ageInTicks);
      } else {
         this.chargeState.stop();
      }

      this.model.setupItemAnim(this.chargeState, ageInTicks);
      poseStack.pushPose();
      poseStack.translate(0.5, 0.0, 0.5);
      poseStack.scale(1.0F, -1.0F, -1.0F);
      VertexConsumer vertexConsumer = ItemRenderer.getFoilBufferDirect(buffer, RenderType.entityCutout(TEXTURE), false, stack.hasFoil());
      this.model.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay, -1);
      poseStack.popPose();
   }
}
