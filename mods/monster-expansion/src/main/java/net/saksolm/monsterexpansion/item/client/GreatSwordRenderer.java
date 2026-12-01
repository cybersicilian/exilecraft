package net.saksolm.monsterexpansion.item.client;

import net.minecraft.util.FastColor;
import java.util.Optional;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.client.ModRenderTypes;

@OnlyIn(Dist.CLIENT)
public class GreatSwordRenderer extends BlockEntityWithoutLevelRenderer {
   public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/item/test.png");
   private static final ResourceLocation CHARGE_AURA_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/charge_aura.png");
   private final GreatSwordModel model = new GreatSwordModel(Minecraft.getInstance().getEntityModels().bakeLayer(GreatSwordModel.LAYER_LOCATION));

   public GreatSwordRenderer() {
      super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
   }

   public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
      int chargeStage = 0;
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null && player.getMainHandItem() == stack) {
         chargeStage = Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).map(state -> state.getCustomData().getInt("ChargeStage")).orElse(0);
      }

      poseStack.pushPose();
      poseStack.translate(0.5, 0.0, 0.5);
      poseStack.scale(1.0F, -1.0F, -1.0F);
      VertexConsumer vertexConsumer = ItemRenderer.getFoilBufferDirect(buffer, RenderType.entityCutout(TEXTURE), false, false);
      this.model.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay, -1);
      if (chargeStage > 0) {
         float red;
         float green;
         float blue;
         float alpha;
         switch (chargeStage) {
            case 1:
               red = 1.0F;
               green = 1.0F;
               blue = 1.0F;
               alpha = 0.15F;
               break;
            case 2:
               red = 1.0F;
               green = 0.5F;
               blue = 0.0F;
               alpha = 0.15F;
               break;
            case 3:
               red = 1.0F;
               green = 0.0F;
               blue = 0.0F;
               alpha = 0.15F;
               break;
            case 4:
               red = 0.8F;
               green = 0.0F;
               blue = 0.0F;
               alpha = 0.05F;
               break;
            default:
               red = 1.0F;
               green = 1.0F;
               blue = 1.0F;
               alpha = 0.3F;
         }

         VertexConsumer glowConsumer = buffer.getBuffer(ModRenderTypes.getColoredEntityGlow(CHARGE_AURA_TEXTURE));
         int fullBright = 15728640;
         this.model.renderToBuffer(poseStack, glowConsumer, fullBright, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(alpha, red, green, blue));
      }

      poseStack.popPose();
   }
}
