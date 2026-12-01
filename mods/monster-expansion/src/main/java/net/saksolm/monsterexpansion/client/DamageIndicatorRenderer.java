package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent.Post;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE,
   value = {Dist.CLIENT}
)
public class DamageIndicatorRenderer {
   private static final float HZ_RANGE = 0.70000005F;
   private static final float T_TENDER = 0.57142854F;
   private static final float T_VULNERABLE = 0.7142856F;
   private static final float T_FRAGILE = 0.8571428F;
   private static final int FULL_BRIGHT_LIGHT = 15728880;
   private static final float SHIMMER_SIGMA = 0.33F;
   private static Matrix4f cachedProjection = null;
   private static Matrix4f cachedModelView = null;

   @SubscribeEvent
   public static void onRenderLevel(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_PARTICLES) {
         cachedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
         cachedModelView = new Matrix4f(event.getPoseStack().last().pose());
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && !mc.isPaused()) {
            DamageIndicatorManager.tick();
         }
      }
   }

   @SubscribeEvent
   public static void onRenderGuiOverlay(Post event) {
      if (cachedProjection != null && cachedModelView != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            List<DamageIndicatorManager.DamageIndicatorEntry> entries = DamageIndicatorManager.getEntries();
            if (!entries.isEmpty()) {
               GuiGraphics guiGraphics = event.getGuiGraphics();
               Font font = mc.font;
               Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
               int screenW = event.getWindow().getGuiScaledWidth();
               int screenH = event.getWindow().getGuiScaledHeight();
               float partial = mc.getFrameTime();
               float shimmerCycle = (float)((double)(System.currentTimeMillis() % 1000L) / 1000.0);
               float shimmerPos = -0.33F + shimmerCycle * 1.6600001F;

               for (DamageIndicatorManager.DamageIndicatorEntry entry : entries) {
                  float smoothAge = (float)entry.age + partial;
                  float progress = smoothAge / 50.0F;
                  float alpha = progress < 0.6F ? 1.0F : 1.0F - (progress - 0.6F) / 0.4F;
                  int alphaInt = clampInt((int)(alpha * 255.0F), 0, 255);
                  if (alphaInt > 4) {
                     double floatY = (double)smoothAge * 0.022;
                     double driftX = (double)entry.driftX * Math.min((double)smoothAge * 0.04, 1.0);
                     Vec3 worldPos = new Vec3(entry.worldPos.x + driftX, entry.worldPos.y + floatY, entry.worldPos.z);
                     float[] screen = worldToScreen(worldPos, camPos, screenW, screenH);
                     if (screen != null) {
                        float sx = screen[0];
                        float sy = screen[1];
                        float t = clamp01((entry.rawHz - 0.15F) / 0.70000005F);
                        float scale = 1.1F + t * 1.0F;
                        String rawText = String.valueOf(entry.rawDamage);
                        int rawTextW = font.width(rawText);
                        float rawLocalX = (float)(-rawTextW) / 2.0F;
                        drawRawString(guiGraphics, font, rawText, sx, sy, scale, rawLocalX, 0.0F, t, alphaInt, shimmerPos);
                        if (entry.elemDamage > 0 && entry.elemType != DamageTypes.ElementType.NONE) {
                           int elemAlpha = clampInt((int)(alpha * 210.0F), 0, 255);
                           float elemScale = scale * 0.65F;
                           String elemText = "+" + entry.elemDamage;
                           float elemLocalX = (float)(-font.width(elemText)) / 2.0F;
                           float elemSY = sy + 9.0F * scale + 1.0F;
                           drawElemString(guiGraphics, font, elemText, sx, elemSY, elemScale, elemLocalX, 0.0F, entry.elemType, elemAlpha, shimmerPos);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void drawRawString(
      GuiGraphics g, Font font, String text, float sx, float sy, float scale, float localX, float localY, float t, int alpha, float shimmerPos
   ) {
      if (t < 0.57142854F) {
         drawSolid(g, font, text, sx, sy, scale, localX, localY, solidRawColor(t, alpha));
      } else {
         int leftRgb;
         int rightRgb;
         boolean shimmer;
         if (t < 0.7142856F) {
            float s = (t - 0.57142854F) / 0.14285707F;
            leftRgb = lerpRgb(16777147, 16768324, s);
            rightRgb = lerpRgb(16746496, 16729088, s);
            shimmer = false;
         } else if (t < 0.8571428F) {
            float s = (t - 0.7142856F) / 0.1428572F;
            leftRgb = lerpRgb(16768324, 16746496, s);
            rightRgb = lerpRgb(13369344, 8912896, s);
            shimmer = false;
         } else {
            float s = clamp01((t - 0.8571428F) / 0.1428572F);
            leftRgb = lerpRgb(12255232, 10027008, s);
            rightRgb = lerpRgb(16720384, 12255232, s);
            shimmer = true;
         }

         if (shimmer) {
            drawShimmerGradient(g, font, text, sx, sy, scale, localX, localY, leftRgb, rightRgb, 16750950, alpha, shimmerPos);
         } else {
            drawGradient(g, font, text, sx, sy, scale, localX, localY, leftRgb, rightRgb, alpha);
         }
      }
   }

   private static void drawElemString(
      GuiGraphics g,
      Font font,
      String text,
      float sx,
      float sy,
      float scale,
      float localX,
      float localY,
      DamageTypes.ElementType type,
      int alpha,
      float shimmerPos
   ) {
      switch (type) {
         case ICE:
            drawShimmerGradient(g, font, text, sx, sy, scale, localX, localY, 13631485, 6946773, 16777215, alpha, shimmerPos);
            break;
         case FIRE:
            drawGradient(g, font, text, sx, sy, scale, localX, localY, 14487808, 16772676, alpha);
            break;
         default:
            drawSolid(g, font, text, sx, sy, scale, localX, localY, alpha << 24 | 16777215);
      }
   }

   private static void drawGradient(
      GuiGraphics g, Font font, String text, float sx, float sy, float scale, float localX, float localY, int leftRgb, int rightRgb, int alpha
   ) {
      drawGradientText(g, font, text, sx, sy, scale, localX, localY, t -> alpha << 24 | lerpRgb(leftRgb, rightRgb, t));
   }

   private static void drawShimmerGradient(
      GuiGraphics g,
      Font font,
      String text,
      float sx,
      float sy,
      float scale,
      float localX,
      float localY,
      int leftRgb,
      int rightRgb,
      int shimmerRgb,
      int alpha,
      float shimmerPos
   ) {
      drawGradientText(g, font, text, sx, sy, scale, localX, localY, t -> {
         int baseRgb = lerpRgb(leftRgb, rightRgb, t);
         float dist = t - shimmerPos;
         float shimmerStrength = (float)Math.exp((double)(-(dist * dist) / 0.21780002F));
         return alpha << 24 | lerpRgb(baseRgb, shimmerRgb, shimmerStrength * 0.85F);
      });
   }

   private static void drawGradientText(
      GuiGraphics g, Font font, String text, float sx, float sy, float scale, float localX, float localY, DamageIndicatorRenderer.ColorFn colorFn
   ) {
      int textW = font.width(text);
      if (textW != 0) {
         float screenLeft = sx + localX * scale;
         float screenRight = screenLeft + (float)textW * scale;
         Matrix4f matrix = new Matrix4f(g.pose().last().pose()).translate(sx, sy, 200.0F).scale(scale, scale, 1.0F);
         BufferSource bufferSource = g.bufferSource();
         DamageIndicatorRenderer.ColorFn shadowFn = t -> {
            int c = colorFn.colorAt(t);
            return (c & 16579836) >> 2 | c & 0xFF000000;
         };
         MultiBufferSource shadowSource = renderType -> new DamageIndicatorRenderer.GradientVertexConsumer(
               bufferSource.getBuffer(renderType), screenLeft, screenRight, shadowFn
            );
         font.drawInBatch(text, localX + 1.0F, localY + 1.0F, -1, false, matrix, shadowSource, DisplayMode.NORMAL, 0, 15728880);
         MultiBufferSource mainSource = renderType -> new DamageIndicatorRenderer.GradientVertexConsumer(
               bufferSource.getBuffer(renderType), screenLeft, screenRight, colorFn
            );
         font.drawInBatch(text, localX, localY, -1, false, matrix, mainSource, DisplayMode.NORMAL, 0, 15728880);
      }
   }

   private static void drawSolid(GuiGraphics g, Font font, String text, float sx, float sy, float scale, float localX, float localY, int color) {
      g.pose().pushPose();
      g.pose().translate((double)sx, (double)sy, 200.0);
      g.pose().scale(scale, scale, 1.0F);
      g.drawString(font, text, (int)localX, (int)localY, color, true);
      g.pose().popPose();
   }

   private static float[] worldToScreen(Vec3 world, Vec3 cameraPos, int screenW, int screenH) {
      Vector4f clip = new Vector4f(
         (float)(world.x - cameraPos.x), (float)(world.y - cameraPos.y), (float)(world.z - cameraPos.z), 1.0F
      );
      clip.mul(cachedModelView);
      clip.mul(cachedProjection);
      if (clip.w() <= 0.0F) {
         return null;
      } else {
         float ndcX = clip.x() / clip.w();
         float ndcY = clip.y() / clip.w();
         return !(ndcX < -1.2F) && !(ndcX > 1.2F) && !(ndcY < -1.2F) && !(ndcY > 1.2F)
            ? new float[]{(ndcX + 1.0F) * 0.5F * (float)screenW, (1.0F - ndcY) * 0.5F * (float)screenH}
            : null;
      }
   }

   private static int solidRawColor(float t, int alpha) {
      int r;
      int g;
      int b;
      if (t < 0.33F) {
         float s = t / 0.33F;
         r = lerp(170, 255, s);
         g = r;
         b = r;
      } else if (t < 0.57142854F) {
         float s = (t - 0.33F) / 0.24142852F;
         r = 255;
         g = lerp(255, 238, s);
         b = lerp(255, 0, s);
      } else {
         r = 255;
         g = 238;
         b = 0;
      }

      return alpha << 24 | r << 16 | g << 8 | b;
   }

   private static int lerpRgb(int a, int b, float t) {
      int ar = a >> 16 & 0xFF;
      int ag = a >> 8 & 0xFF;
      int ab = a & 0xFF;
      int br = b >> 16 & 0xFF;
      int bg = b >> 8 & 0xFF;
      int bb = b & 0xFF;
      return lerp(ar, br, t) << 16 | lerp(ag, bg, t) << 8 | lerp(ab, bb, t);
   }

   private static int lerp(int a, int b, float t) {
      return Math.round((float)a + (float)(b - a) * t);
   }

   private static float clamp01(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static int clampInt(int v, int lo, int hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   @FunctionalInterface
   private interface ColorFn {
      int colorAt(float var1);
   }

   private static final class GradientVertexConsumer implements VertexConsumer {
      private final VertexConsumer delegate;
      private final float screenLeft;
      private final float screenRight;
      private final DamageIndicatorRenderer.ColorFn colorFn;
      private double lastX;

      GradientVertexConsumer(VertexConsumer delegate, float screenLeft, float screenRight, DamageIndicatorRenderer.ColorFn colorFn) {
         this.delegate = delegate;
         this.screenLeft = screenLeft;
         this.screenRight = screenRight;
         this.colorFn = colorFn;
      }

      public VertexConsumer vertex(double x, double y, double z) {
         this.lastX = x;
         this.delegate.vertex(x, y, z);
         return this;
      }

      public VertexConsumer color(int red, int green, int blue, int alpha) {
         float t = this.screenRight > this.screenLeft
            ? DamageIndicatorRenderer.clamp01((float)((this.lastX - (double)this.screenLeft) / (double)(this.screenRight - this.screenLeft)))
            : 0.0F;
         int c = this.colorFn.colorAt(t);
         this.delegate.color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, c >>> 24 & 0xFF);
         return this;
      }

      public VertexConsumer uv(float u, float v) {
         this.delegate.uv(u, v);
         return this;
      }

      public VertexConsumer overlayCoords(int u, int v) {
         this.delegate.overlayCoords(u, v);
         return this;
      }

      public VertexConsumer uv2(int u, int v) {
         this.delegate.uv2(u, v);
         return this;
      }

      public VertexConsumer normal(float x, float y, float z) {
         this.delegate.normal(x, y, z);
         return this;
      }

      public void endVertex() {
         this.delegate.endVertex();
      }

      public void unsetDefaultColor() {
         this.delegate.unsetDefaultColor();
      }

      public void defaultColor(int red, int green, int blue, int alpha) {
         this.delegate.defaultColor(red, green, blue, alpha);
      }
   }
}
