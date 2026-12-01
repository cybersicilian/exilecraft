package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoWeaponLayer extends RenderLayer<KobekoEntity, KobekoModel<KobekoEntity>> {
   private final ItemInHandRenderer itemInHandRenderer;

   public KobekoWeaponLayer(RenderLayerParent<KobekoEntity, KobekoModel<KobekoEntity>> pRenderer, ItemInHandRenderer itemInHandRenderer) {
      super(pRenderer);
      this.itemInHandRenderer = itemInHandRenderer;
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      KobekoEntity entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      ItemStack weapon = entity.getHeldItemStack();
      if (!weapon.isEmpty()) {
         if (entity.isHoldingWeapon()) {
            poseStack.pushPose();
            KobekoModel<KobekoEntity> model = (KobekoModel<KobekoEntity>)this.getParentModel();
            model.Kobeko.translateAndRotate(poseStack);
            model.torso.translateAndRotate(poseStack);
            model.upper.translateAndRotate(poseStack);
            model.right_arm.translateAndRotate(poseStack);
            model.weapon.translateAndRotate(poseStack);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(-180.0F));
            poseStack.translate(0.0, 0.1, -0.1);
            this.itemInHandRenderer.renderItem(entity, weapon, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, poseStack, buffer, packedLight);
            poseStack.popPose();
         }
      }
   }
}
