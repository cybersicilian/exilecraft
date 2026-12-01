package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

public final class QuestRippleShader {
   public static ShaderInstance RIPPLE_INSTANCE = null;

   private QuestRippleShader() {
   }

   public static void setRippleUniforms(float edgeProgress, float aspect) {
      if (RIPPLE_INSTANCE != null) {
         RIPPLE_INSTANCE.safeGetUniform("EdgeProgress").set(edgeProgress);
         RIPPLE_INSTANCE.safeGetUniform("Aspect").set(aspect);
      }
   }

   public static void blit(ResourceLocation texture, float sx, float sy, float quadW, float quadH, PoseStack pose) {
      QuestBannerQuad.draw(RIPPLE_INSTANCE, texture, sx, sy, quadW, quadH, pose);
   }
}
