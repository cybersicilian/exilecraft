package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

public final class TextFboRenderer {
   private static TextureTarget fbo = null;
   private static int fboW = 0;
   private static int fboH = 0;

   private TextFboRenderer() {
   }

   private static TextureTarget acquireFbo(int w, int h) {
      if (fbo == null || fboW != w || fboH != h) {
         if (fbo != null) {
            fbo.destroyBuffers();
         }

         fbo = new TextureTarget(w, h, false, Minecraft.ON_OSX);
         fboW = w;
         fboH = h;
      }

      fbo.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
      fbo.clear(Minecraft.ON_OSX);
      return fbo;
   }

   public static void destroy() {
      if (fbo != null) {
         fbo.destroyBuffers();
         fbo = null;
         fboW = 0;
         fboH = 0;
      }
   }

   private static int renderToFboWith(int w, int h, Consumer<BufferSource> drawCall) {
      RenderSystem.assertOnRenderThread();
      TextureTarget target = acquireFbo(w, h);
      target.bindWrite(true);
      Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
      RenderSystem.setProjectionMatrix(new Matrix4f().ortho(0.0F, (float)w, (float)h, 0.0F, -1000.0F, 1000.0F), VertexSorting.ORTHOGRAPHIC_Z);
      RenderSystem.getModelViewStack().pushMatrix();
      RenderSystem.getModelViewStack().identity();
      RenderSystem.applyModelViewMatrix();
      try (ByteBufferBuilder bytes = new ByteBufferBuilder(4096)) {
         BufferSource src = MultiBufferSource.immediate(bytes);
         drawCall.accept(src);
         src.endBatch();
      }
      RenderSystem.getModelViewStack().popMatrix();
      RenderSystem.applyModelViewMatrix();
      RenderSystem.setProjectionMatrix(savedProj, VertexSorting.ORTHOGRAPHIC_Z);
      Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
      return target.getColorTextureId();
   }

   public static int renderToFbo(Font font, String text, int color, int w, int h, int textX, int textY) {
      Matrix4f identity = new Matrix4f();
      return renderToFboWith(w, h, src -> font.drawInBatch(text, (float)textX, (float)textY, color, false, identity, src, DisplayMode.NORMAL, 0, 15728880));
   }

   public static int renderToFbo(Font font, FormattedCharSequence text, int color, int w, int h, int textX, int textY) {
      Matrix4f identity = new Matrix4f();
      return renderToFboWith(w, h, src -> font.drawInBatch(text, (float)textX, (float)textY, color, false, identity, src, DisplayMode.NORMAL, 0, 15728880));
   }

   public static void blitWithBevelShader(int fboTexId, float sx, float sy, float quadW, float quadH, PoseStack pose) {
      RenderSystem.assertOnRenderThread();
      if (SplitTextShader.BEVEL_INSTANCE != null) {
         RenderSystem.setShader(() -> SplitTextShader.BEVEL_INSTANCE);
         RenderSystem.setShaderTexture(0, fboTexId);
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableDepthTest();
         Matrix4f m = pose.last().pose();
         float x1 = sx + quadW;
         float y1 = sy + quadH;
         BufferBuilder bb = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
         bb.addVertex(m, sx, sy, 0.0F).setUv(0.0F, 1.0F);
         bb.addVertex(m, sx, y1, 0.0F).setUv(0.0F, 0.0F);
         bb.addVertex(m, x1, y1, 0.0F).setUv(1.0F, 0.0F);
         bb.addVertex(m, x1, sy, 0.0F).setUv(1.0F, 1.0F);
         BufferUploader.drawWithShader(bb.buildOrThrow());
         RenderSystem.enableDepthTest();
         RenderSystem.disableBlend();
      }
   }
}
