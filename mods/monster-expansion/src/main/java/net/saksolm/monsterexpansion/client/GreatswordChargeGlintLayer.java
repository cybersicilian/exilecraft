package net.saksolm.monsterexpansion.client;

import net.minecraft.util.FastColor;
import java.util.Optional;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.item.ActionWeaponItem;
import net.saksolm.monsterexpansion.item.MonsterWeapons;

@OnlyIn(Dist.CLIENT)
public class GreatswordChargeGlintLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static final ResourceLocation CHARGE_AURA_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/charge_aura.png");

   public GreatswordChargeGlintLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pRenderer) {
      super(pRenderer);
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      AbstractClientPlayer player,
      float limbSwing,
      float limbSwingAmount,
      float partialTicks,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      if (MonsterWeapons.of(player.getMainHandItem()) instanceof ActionWeaponItem) {
         int chargeStage = Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).map(state -> state.getCustomData().getInt("ChargeStage")).orElse(0);
         if (chargeStage != 0) {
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
                  return;
            }

            VertexConsumer vertexConsumer = buffer.getBuffer(ModRenderTypes.getColoredEntityGlow(CHARGE_AURA_TEXTURE));
            int fullBright = 15728640;
            ((PlayerModel)this.getParentModel()).renderToBuffer(poseStack, vertexConsumer, fullBright, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(alpha, red, green, blue));
         }
      }
   }
}
