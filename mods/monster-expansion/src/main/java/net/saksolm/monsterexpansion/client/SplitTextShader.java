package net.saksolm.monsterexpansion.client;

import net.minecraft.client.renderer.ShaderInstance;

public final class SplitTextShader {
   public static ShaderInstance BEVEL_INSTANCE = null;

   private SplitTextShader() {
   }

   public static void setBevelUniforms(float splitY, int topColor, int bottomColor, int highlightColor, int shadowColor) {
      if (BEVEL_INSTANCE != null) {
         BEVEL_INSTANCE.safeGetUniform("SplitY").set(splitY);
         setBevelVec4("TopColor", topColor);
         setBevelVec4("BottomColor", bottomColor);
         setBevelVec4("HighlightColor", highlightColor);
         setBevelVec4("ShadowColor", shadowColor);
      }
   }

   private static void setBevelVec4(String name, int argb) {
      float a = (float)(argb >> 24 & 0xFF) / 255.0F;
      float r = (float)(argb >> 16 & 0xFF) / 255.0F;
      float g = (float)(argb >> 8 & 0xFF) / 255.0F;
      float b = (float)(argb & 0xFF) / 255.0F;
      if (a == 0.0F && (r > 0.0F || g > 0.0F || b > 0.0F)) {
         a = 1.0F;
      }

      BEVEL_INSTANCE.safeGetUniform(name).set(r, g, b, a);
   }
}
