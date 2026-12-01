package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

public final class QuestCompletedShader {
   public static ShaderInstance COMPLETED_INSTANCE = null;

   private QuestCompletedShader() {
   }

   public static void setCompletedUniforms(float edgeProgress, float aspect) {
      if (COMPLETED_INSTANCE != null) {
         COMPLETED_INSTANCE.safeGetUniform("EdgeProgress").set(edgeProgress);
         COMPLETED_INSTANCE.safeGetUniform("Aspect").set(aspect);
      }
   }

   public static void blit(ResourceLocation texture, float sx, float sy, float quadW, float quadH, PoseStack pose) {
      QuestBannerQuad.draw(COMPLETED_INSTANCE, texture, sx, sy, quadW, quadH, pose);
   }
}
