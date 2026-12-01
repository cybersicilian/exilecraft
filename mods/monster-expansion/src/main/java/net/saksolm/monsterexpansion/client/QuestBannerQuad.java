package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

final class QuestBannerQuad {
   private QuestBannerQuad() {
   }

   static void draw(ShaderInstance shader, ResourceLocation texture, float sx, float sy, float quadW, float quadH, PoseStack pose) {
      RenderSystem.assertOnRenderThread();
      if (shader != null) {
         RenderSystem.setShader(() -> shader);
         RenderSystem.setShaderTexture(0, texture);
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableDepthTest();
         Matrix4f m = pose.last().pose();
         float x1 = sx + quadW;
         float y1 = sy + quadH;
         BufferBuilder bb = Tesselator.getInstance().getBuilder();
         bb.begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
         bb.vertex(m, sx, sy, 0.0F).uv(0.0F, 0.0F).endVertex();
         bb.vertex(m, sx, y1, 0.0F).uv(0.0F, 1.0F).endVertex();
         bb.vertex(m, x1, y1, 0.0F).uv(1.0F, 1.0F).endVertex();
         bb.vertex(m, x1, sy, 0.0F).uv(1.0F, 0.0F).endVertex();
         BufferUploader.drawWithShader(bb.end());
         RenderSystem.enableDepthTest();
         RenderSystem.disableBlend();
      }
   }
}
