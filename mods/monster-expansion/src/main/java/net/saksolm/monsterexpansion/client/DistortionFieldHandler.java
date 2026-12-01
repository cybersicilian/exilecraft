package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.shaders.AbstractUniform;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.MonsterExpansion;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT},
   bus = Bus.GAME
)
public final class DistortionFieldHandler {
   private static final int MAX_SOURCES = 64;
   private static final String DISTORTION_PASS_NAME = "monsterexpansion:distortion_field";
   private static final ResourceLocation CHAIN_LOCATION = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "shaders/post/distortion_field.json");
   private static PostChain postChain;
   private static Field passesField;
   private static boolean failed = false;
   private static int chainWidth = -1;
   private static int chainHeight = -1;
   private static int dataTextureId = -1;
   private static FloatBuffer uploadBuffer;
   private static final boolean DEBUG_LOGGING = false;
   private static int diagnosticTickCounter = 0;
   private static final List<DistortionFieldHandler.Source> sources = new ArrayList<>();

   private DistortionFieldHandler() {
   }

   public static void registerSource(Vec3 worldPos, float radius, float strength) {
      if (!failed) {
         if (sources.size() < 1024) {
            sources.add(new DistortionFieldHandler.Source(worldPos, radius, strength));
         }
      }
   }

   @SubscribeEvent
   public static void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!failed && event.getStage() == Stage.AFTER_LEVEL) {
         List<DistortionFieldHandler.Source> active = (List<DistortionFieldHandler.Source>)(sources.isEmpty() ? List.of() : new ArrayList<>(sources));
         sources.clear();
         if (!active.isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               try {
                  ensureChain(mc);
                  Camera camera = event.getCamera();
                  Matrix4f modelView = new Matrix4f()
                     .rotateX((float)Math.toRadians((double)camera.getXRot()))
                     .rotateY((float)Math.toRadians((double)(camera.getYRot() + 180.0F)));
                  Matrix4f proj = new Matrix4f(event.getProjectionMatrix());
                  Matrix4f mvp = new Matrix4f(proj).mul(modelView);
                  float[] sphereData = new float[256];
                  float[] depthData = new float[256];
                  int count = 0;

                  for (DistortionFieldHandler.Source source : active) {
                     if (count >= 64) {
                        break;
                     }

                     Vec3 rel = source.pos.subtract(camera.getPosition());
                     Vector4f clip = new Vector4f((float)rel.x, (float)rel.y, (float)rel.z, 1.0F);
                     mvp.transform(clip);
                     if (!(clip.w() <= 1.0E-4F)) {
                        float ndcX = clip.x() / clip.w();
                        float ndcY = clip.y() / clip.w();
                        float uvX = ndcX * 0.5F + 0.5F;
                        float uvY = ndcY * 0.5F + 0.5F;
                        float ndcZ = clip.z() / clip.w();
                        float sourceDepth = ndcZ * 0.5F + 0.5F;
                        float dist = (float)rel.length();
                        float apparentRadius = dist > 0.001F ? source.radius / dist * proj.m11() * 0.5F : 0.0F;
                        if (!(apparentRadius <= 0.0F)) {
                           int base = count * 4;
                           sphereData[base] = uvX;
                           sphereData[base + 1] = uvY;
                           sphereData[base + 2] = apparentRadius;
                           sphereData[base + 3] = source.strength;
                           depthData[base] = sourceDepth;
                           count++;
                        }
                     }
                  }

                  if (count == 0) {
                     logThrottled("DistortionField skipped: no sources passed projection (registered={})", active.size());
                     return;
                  }

                  uploadSphereData(sphereData, depthData);
                  float time = (float)(mc.level.getGameTime() % 20000L) + event.getPartialTick().getGameTimeDeltaPartialTick(false);
                  EffectInstance effect = findDistortionEffect();
                  if (effect == null) {
                     logThrottled("DistortionField skipped: distortion pass not found among {} passes", getPasses(postChain).size());
                     return;
                  }

                  boolean timeSet = setUniform(effect, "EffectTime", time);
                  boolean countSet = setUniform(effect, "SphereCount", count);
                  int dataTexId = dataTextureId;
                  effect.setSampler("SphereDataSampler", () -> dataTexId);
                  postChain.process(event.getPartialTick().getGameTimeDeltaPartialTick(false));
                  mc.getMainRenderTarget().bindWrite(true);
                  logThrottled("DistortionField applied: count={}/{} registered={} timeSet={} countSet={}", count, 64, active.size(), timeSet, countSet);
               } catch (Exception var23) {
                  MonsterExpansion.LOGGER.warn("Distortion field post-effect failed; disabling.", var23);
                  disable();
               }
            }
         }
      }
   }

   private static void uploadSphereData(float[] row0, float[] row1) {
      if (uploadBuffer == null) {
         uploadBuffer = ByteBuffer.allocateDirect(2048).order(ByteOrder.nativeOrder()).asFloatBuffer();
      }

      uploadBuffer.clear();
      uploadBuffer.put(row0, 0, 256);
      uploadBuffer.put(row1, 0, 256);
      uploadBuffer.flip();
      GL11.glBindTexture(3553, dataTextureId);
      GL11.glTexSubImage2D(3553, 0, 0, 0, 64, 2, 6408, 5126, uploadBuffer);
   }

   private static EffectInstance findDistortionEffect() throws ReflectiveOperationException {
      for (PostPass pass : getPasses(postChain)) {
         if ("monsterexpansion:distortion_field".equals(pass.getEffect().getName())) {
            return pass.getEffect();
         }
      }

      return null;
   }

   private static void logThrottled(String format, Object... args) {
   }

   private static boolean setUniform(EffectInstance effect, String name, float a) {
      AbstractUniform u = effect.getUniform(name);
      if (u == null) {
         return false;
      } else {
         u.set(a);
         return true;
      }
   }

   private static boolean setUniform(EffectInstance effect, String name, int a) {
      AbstractUniform u = effect.getUniform(name);
      if (u == null) {
         return false;
      } else {
         u.set(a);
         return true;
      }
   }

   private static List<PostPass> getPasses(PostChain chain) throws ReflectiveOperationException {
      if (passesField == null) {
         passesField = findPassesField();
      }

      return (List<PostPass>)passesField.get(chain);
   }

   private static Field findPassesField() {
      for (Field field : PostChain.class.getDeclaredFields()) {
         if (List.class.isAssignableFrom(field.getType()) && field.getGenericType() instanceof ParameterizedType pt) {
            Type[] args = pt.getActualTypeArguments();
            if (args.length == 1 && args[0] == PostPass.class) {
               field.setAccessible(true);
               return field;
            }
         }
      }

      throw new IllegalStateException("Could not locate PostChain's List<PostPass> field by type");
   }

   private static void ensureChain(Minecraft mc) throws Exception {
      Window window = mc.getWindow();
      int w = window.getWidth();
      int h = window.getHeight();
      if (postChain == null) {
         postChain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), CHAIN_LOCATION);
         chainWidth = -1;
         chainHeight = -1;
         ensureDataTexture();
         MonsterExpansion.LOGGER.info("DistortionField post-chain loaded ({} passes, {}-source data texture).", getPasses(postChain).size(), 64);
      }

      if (w != chainWidth || h != chainHeight) {
         postChain.resize(w, h);
         chainWidth = w;
         chainHeight = h;
      }
   }

   private static void ensureDataTexture() {
      if (dataTextureId == -1) {
         dataTextureId = GL11.glGenTextures();
         GL11.glBindTexture(3553, dataTextureId);
         GL11.glTexParameteri(3553, 10241, 9728);
         GL11.glTexParameteri(3553, 10240, 9728);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glTexImage2D(3553, 0, 34836, 64, 2, 0, 6408, 5126, (FloatBuffer)null);
      }
   }

   private static void disable() {
      failed = true;
      sources.clear();
      if (postChain != null) {
         postChain.close();
         postChain = null;
      }

      if (dataTextureId != -1) {
         GL11.glDeleteTextures(dataTextureId);
         dataTextureId = -1;
      }
   }

   private static final class Source {
      final Vec3 pos;
      final float radius;
      final float strength;

      Source(Vec3 pos, float radius, float strength) {
         this.pos = pos;
         this.radius = radius;
         this.strength = strength;
      }
   }
}
