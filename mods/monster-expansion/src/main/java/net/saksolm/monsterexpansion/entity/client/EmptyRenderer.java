package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public class EmptyRenderer extends EntityRenderer<Entity> {
   public EmptyRenderer(Context pContext) {
      super(pContext);
      this.shadowRadius = 0.0F;
   }

   public void render(Entity pEntity, float pEntityYaw, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
   }

   public boolean shouldRender(Entity pEntity, Frustum pCamera, double pCamX, double pCamY, double pCamZ) {
      boolean showHitboxes = Minecraft.getInstance().getEntityRenderDispatcher().shouldRenderHitBoxes();
      return !showHitboxes ? false : super.shouldRender(pEntity, pCamera, pCamX, pCamY, pCamZ);
   }

   public ResourceLocation getTextureLocation(Entity pEntity) {
      return null;
   }
}
