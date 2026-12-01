package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.custom.SoundMineEntity;

public class SoundMineRenderer extends EntityRenderer<SoundMineEntity> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/distortion_orb.png");

   public SoundMineRenderer(Context pContext) {
      super(pContext);
   }

   public void render(SoundMineEntity pEntity, float pEntityYaw, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
      super.render(pEntity, pEntityYaw, pPartialTick, pPoseStack, pBuffer, pPackedLight);
   }

   public ResourceLocation getTextureLocation(SoundMineEntity pEntity) {
      return TEXTURE;
   }
}
