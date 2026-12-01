package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL30;

public final class DistortionFboManager {
   private static TextureTarget sceneCopy = null;
   private static TextureTarget sceneCopyWithEntities = null;

   private DistortionFboManager() {
   }

   public static void captureScene() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         RenderTarget main = mc.getMainRenderTarget();
         int w = main.width;
         int h = main.height;
         if (sceneCopy == null || sceneCopy.width != w || sceneCopy.height != h) {
            if (sceneCopy != null) {
               sceneCopy.destroyBuffers();
            }

            sceneCopy = new TextureTarget(w, h, false, Minecraft.ON_OSX);
         }

         GL30.glBindFramebuffer(36008, main.frameBufferId);
         GL30.glBindFramebuffer(36009, sceneCopy.frameBufferId);
         GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, 16384, 9728);
         GL30.glBindFramebuffer(36160, main.frameBufferId);
      }
   }

   public static void captureSceneAfterEntities() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         RenderTarget main = mc.getMainRenderTarget();
         int w = main.width;
         int h = main.height;
         if (sceneCopyWithEntities == null || sceneCopyWithEntities.width != w || sceneCopyWithEntities.height != h) {
            if (sceneCopyWithEntities != null) {
               sceneCopyWithEntities.destroyBuffers();
            }

            sceneCopyWithEntities = new TextureTarget(w, h, false, Minecraft.ON_OSX);
         }

         GL30.glBindFramebuffer(36008, main.frameBufferId);
         GL30.glBindFramebuffer(36009, sceneCopyWithEntities.frameBufferId);
         GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, 16384, 9728);
         GL30.glBindFramebuffer(36160, main.frameBufferId);
      }
   }

   public static int getSceneTextureId() {
      return sceneCopy != null ? sceneCopy.getColorTextureId() : -1;
   }

   public static int getSceneWithEntitiesTextureId() {
      return sceneCopyWithEntities != null ? sceneCopyWithEntities.getColorTextureId() : -1;
   }
}
