package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.Util;
import org.lwjgl.opengl.GL30;

/**
 * Copies of the scene for the refraction render types, taken only while something draws with one: a refraction draw
 * that reads a copy asks for it ({@link #getSceneTextureId}), and the copy is taken for the next {@link #HOLD_MS}
 * milliseconds. Before (Exilecraft FPS pass, 2 Dec) both full-screen copies were blitted every frame on every machine,
 * with nothing in the mod drawing refraction.
 */
public final class DistortionFboManager {
   /** How long after the last read a copy keeps being taken. */
   private static final long HOLD_MS = 1000L;
   private static TextureTarget sceneCopy = null;
   private static TextureTarget sceneCopyWithEntities = null;
   private static long sceneRead = Long.MIN_VALUE / 2;
   private static long sceneWithEntitiesRead = Long.MIN_VALUE / 2;

   private DistortionFboManager() {
   }

   /** Whether a refraction draw read the scene copy lately. */
   public static boolean sceneWanted() {
      return Util.getMillis() - sceneRead <= HOLD_MS;
   }

   /** Whether a refraction particle read the scene-with-entities copy lately. */
   public static boolean sceneWithEntitiesWanted() {
      return Util.getMillis() - sceneWithEntitiesRead <= HOLD_MS;
   }

   public static void captureScene() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && sceneWanted()) {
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
      if (mc.level != null && sceneWithEntitiesWanted()) {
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
      sceneRead = Util.getMillis();
      return sceneCopy != null ? sceneCopy.getColorTextureId() : -1;
   }

   public static int getSceneWithEntitiesTextureId() {
      sceneWithEntitiesRead = Util.getMillis();
      return sceneCopyWithEntities != null ? sceneCopyWithEntities.getColorTextureId() : -1;
   }
}
