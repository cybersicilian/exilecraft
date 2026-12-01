package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.client.ModRenderTypes;
import net.saksolm.monsterexpansion.entity.custom.effect.YellowLightningMarkerEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class YellowLightningMarkerRenderer extends EntityRenderer<YellowLightningMarkerEntity> {
   private static final float BOLT_HEIGHT = 60.0F;
   private static final int BRANCH_COUNT = 4;
   private static final int BRANCH_SEGMENTS = 5;
   private static final float BRANCH_WIDTH_SCALE = 0.55F;
   private static final float WIDTH_START = 0.8F;
   private static final float WIDTH_END = 0.0F;
   private static final float BOLT_R = 1.0F;
   private static final float BOLT_G = 1.0F;
   private static final float BOLT_B = 0.7F;
   private static final int MAX_CHARGE_ARCS = 2;
   private static final float CHARGE_WIDTH_MAX = 0.022F;
   private static final int CHARGE_FLICKER_TICKS = 4;
   private static final int FLASH_SEGMENTS = 48;
   private static final float ROUGHNESS_START = 0.58F;
   private static final int COARSE_DEPTH = 4;
   private static final int FINE_DEPTH = 2;
   private static final float FINE_ROUGHNESS_MIN = 0.04F;
   private static final float FINE_ROUGHNESS_MAX = 0.55F;

   public YellowLightningMarkerRenderer(Context ctx) {
      super(ctx);
      this.shadowRadius = 0.0F;
   }

   public ResourceLocation getTextureLocation(YellowLightningMarkerEntity entity) {
      return null;
   }

   public boolean shouldRender(YellowLightningMarkerEntity entity, Frustum frustum, double camX, double camY, double camZ) {
      return true;
   }

   public void render(YellowLightningMarkerEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
      int warnTicks = 40;
      int fadeTicks = 4;
      float smoothFade = ((float)entity.tickCount + partialTick - (float)warnTicks) / (float)fadeTicks;
      float warnProgress = Mth.clamp(((float)entity.tickCount + partialTick) / (float)warnTicks, 0.0F, 1.0F);
      if (!(smoothFade >= 1.0F)) {
         float width = smoothFade >= 0.0F ? Mth.lerp(smoothFade, 0.8F, 0.0F) : 0.0F;
         poseStack.pushPose();
         Matrix4f mat = poseStack.last().pose();
         Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
         float camRelX = (float)(camera.getPosition().x - entity.getX());
         float camRelY = (float)(camera.getPosition().y - entity.getY());
         float camRelZ = (float)(camera.getPosition().z - entity.getZ());
         long seed = (long)entity.getId() * 6364136223846793005L;
         if (smoothFade < 0.0F && warnProgress > 0.0F) {
            VertexConsumer arcVc = buffers.getBuffer(ModRenderTypes.solidBolt());
            this.renderChargeArcs(mat, arcVc, entity, warnProgress, partialTick, camRelX, camRelY, camRelZ);
         }

         if (smoothFade >= 0.0F) {
            if (width <= 0.001F) {
               poseStack.popPose();
               return;
            }

            VertexConsumer vc = buffers.getBuffer(ModRenderTypes.solidBolt());
            this.renderBolt(mat, vc, seed, width, camRelX, camRelY, camRelZ, smoothFade);
            this.renderImpactFlash(mat, buffers, smoothFade, camRelX, camRelY, camRelZ);
         }

         poseStack.popPose();
      }
   }

   private void renderImpactFlash(Matrix4f mat, MultiBufferSource buffers, float smoothFade, float camRelX, float camRelY, float camRelZ) {
      if (!(smoothFade >= 1.0F)) {
         float fwdLen = Mth.sqrt(camRelX * camRelX + camRelY * camRelY + camRelZ * camRelZ);
         if (!(fwdLen < 1.0E-4F)) {
            float fwdX = camRelX / fwdLen;
            float fwdY = camRelY / fwdLen;
            float fwdZ = camRelZ / fwdLen;
            float rX = -fwdZ;
            float rY = 0.0F;
            float rLen = Mth.sqrt(rX * rX + fwdX * fwdX);
            float rZ;
            if (rLen < 1.0E-4F) {
               rX = 1.0F;
               rY = 0.0F;
               rZ = 0.0F;
            } else {
               rX /= rLen;
               rZ = fwdX / rLen;
            }

            float uX = fwdY * rZ - fwdZ * rY;
            float uY = fwdZ * rX - fwdX * rZ;
            float uZ = fwdX * rY - fwdY * rX;
            VertexConsumer vc = buffers.getBuffer(ModRenderTypes.additiveGlowTriangles());
            float radius = Mth.lerp(smoothFade, 0.15F, 14.0F);
            float decay = (1.0F - smoothFade) * (1.0F - smoothFade);
            this.drawBillboardDisc(mat, vc, radius, rX, rY, rZ, uX, uY, uZ, 1.0F, 0.85F, 0.1F, decay);
         }
      }
   }

   private void drawBillboardDisc(
      Matrix4f mat, VertexConsumer vc, float radius, float rX, float rY, float rZ, float uX, float uY, float uZ, float r, float g, float b, float centreAlpha
   ) {
      for (int i = 0; i < 48; i++) {
         double a0 = (double)i / 48.0 * 2.0 * Math.PI;
         double a1 = (double)(i + 1) / 48.0 * 2.0 * Math.PI;
         float c0 = (float)Math.cos(a0) * radius;
         float s0 = (float)Math.sin(a0) * radius;
         float c1 = (float)Math.cos(a1) * radius;
         float s1 = (float)Math.sin(a1) * radius;
         float x0 = rX * c0 + uX * s0;
         float y0 = rY * c0 + uY * s0;
         float z0 = rZ * c0 + uZ * s0;
         float x1 = rX * c1 + uX * s1;
         float y1 = rY * c1 + uY * s1;
         float z1 = rZ * c1 + uZ * s1;
         vc.vertex(mat, 0.0F, 0.0F, 0.0F).color(r * centreAlpha, g * centreAlpha, b * centreAlpha, 1.0F).endVertex();
         vc.vertex(mat, x0, y0, z0).color(0.0F, 0.0F, 0.0F, 1.0F).endVertex();
         vc.vertex(mat, x1, y1, z1).color(0.0F, 0.0F, 0.0F, 1.0F).endVertex();
      }
   }

   private void renderChargeArcs(
      Matrix4f mat, VertexConsumer vc, YellowLightningMarkerEntity entity, float warnProgress, float partialTick, float camRelX, float camRelY, float camRelZ
   ) {
      float countF = Mth.clamp((warnProgress - 0.1F) / 0.9F, 0.0F, 1.0F);
      int arcCount = Math.max(1, Math.round(countF * 2.0F));
      int tickInEpoch = entity.tickCount % 4;
      float localSmoothFade = ((float)tickInEpoch + partialTick) / 4.0F;
      localSmoothFade = Mth.clamp(localSmoothFade, 0.0F, 1.0F);
      long flickerEpoch = (long)(entity.tickCount / 4);
      Random rand = new Random((long)entity.getId() * 6364136223846793005L + flickerEpoch * 1000003L);
      float alpha = Mth.clamp(warnProgress * 2.0F, 0.0F, 1.0F);
      float hw = Mth.lerp(localSmoothFade, 0.022F * warnProgress, 0.0F);
      if (!(hw <= 0.001F)) {
         for (int i = 0; i < arcCount; i++) {
            float startAngle = rand.nextFloat() * (float) (Math.PI * 2);
            float startDist = rand.nextFloat() * 0.6F;
            float sx = (float)Math.cos((double)startAngle) * startDist;
            float sy = 0.05F + rand.nextFloat() * 0.15F;
            float sz = (float)Math.sin((double)startAngle) * startDist;
            float endAngle = rand.nextFloat() * (float) (Math.PI * 2);
            float endDist = 2.25F + rand.nextFloat() * 1.5F;
            float ex = (float)Math.cos((double)endAngle) * endDist;
            float ey = 0.05F + rand.nextFloat() * 0.15F;
            float ez = (float)Math.sin((double)endAngle) * endDist;
            float peakHeight = 1.0F + rand.nextFloat() * 1.5F;
            float px = (sx + ex) * 0.5F;
            float py = Math.max(sy, ey) + peakHeight;
            float pz = (sz + ez) * 0.5F;
            Vector3f arcStart = new Vector3f(sx, sy, sz);
            Vector3f arcPeak = new Vector3f(px, py, pz);
            Vector3f arcEnd = new Vector3f(ex, ey, ez);
            List<Vector3f> pts = new ArrayList<>();
            pts.add(new Vector3f(arcStart));
            this.subdivide(pts, arcStart, arcPeak, new Random(rand.nextLong()), 0.72F, 4, localSmoothFade, 0.0F);
            this.subdivide(pts, arcPeak, arcEnd, new Random(rand.nextLong()), 0.72F, 4, localSmoothFade, 0.0F);
            this.drawSegments(mat, vc, pts, hw, 1.0F, 1.0F, 0.7F, alpha, camRelX, camRelY, camRelZ);
            int branches = rand.nextInt(3);

            for (int br = 0; br < branches && pts.size() >= 3; br++) {
               int brOriginIdx = 1 + rand.nextInt(pts.size() - 2);
               Vector3f brOrigin = pts.get(brOriginIdx);
               float brAngle = rand.nextFloat() * (float) (Math.PI * 2);
               float brDist = 0.4F + rand.nextFloat() * 0.8F;
               Vector3f brEnd = new Vector3f(
                  brOrigin.x + (float)Math.cos((double)brAngle) * brDist,
                  0.05F + rand.nextFloat() * 0.15F,
                  brOrigin.z + (float)Math.sin((double)brAngle) * brDist
               );
               List<Vector3f> brPts = new ArrayList<>();
               brPts.add(new Vector3f(brOrigin));
               this.subdivide(brPts, brOrigin, brEnd, new Random(rand.nextLong()), 0.72F, 3, localSmoothFade, 0.0F);
               this.drawSegments(mat, vc, brPts, hw * 0.6F, 1.0F, 1.0F, 0.7F, alpha * 0.75F, camRelX, camRelY, camRelZ);
            }
         }
      }
   }

   private void renderBolt(Matrix4f mat, VertexConsumer vc, long seed, float width, float camRelX, float camRelY, float camRelZ, float smoothFade) {
      Random rand = new Random(seed);
      List<Vector3f> main = this.buildMainBolt(rand, smoothFade);
      this.drawSegments(mat, vc, main, width, 1.0F, 1.0F, 0.7F, 1.0F, camRelX, camRelY, camRelZ);
      float segStep = 3.75F;

      for (int b = 0; b < 4; b++) {
         int originIdx = rand.nextInt(Math.max(1, (int)((float)main.size() * 0.7F)));
         Vector3f origin = main.get(originIdx);
         float dx = (rand.nextFloat() - 0.5F) * 2.4F;
         float dy = -(0.55F + rand.nextFloat() * 0.45F);
         float dz = (rand.nextFloat() - 0.5F) * 2.4F;
         List<Vector3f> branch = this.buildBranch(rand, origin, dx, dy, dz, segStep * 0.8F, smoothFade);
         this.drawSegments(mat, vc, branch, width * 0.55F, 1.0F, 1.0F, 0.7F, 1.0F, camRelX, camRelY, camRelZ);
      }
   }

   private List<Vector3f> buildMainBolt(Random rand, float smoothFade) {
      long baseSeed = rand.nextLong();
      Vector3f start = new Vector3f(0.0F, 60.0F, 0.0F);
      Vector3f end = new Vector3f(0.0F, -0.2F, 0.0F);
      List<Vector3f> pts = new ArrayList<>();
      pts.add(new Vector3f(start));
      this.subdivide(pts, start, end, new Random(baseSeed), 0.58F, 4, smoothFade);
      return pts;
   }

   private List<Vector3f> buildBranch(Random rand, Vector3f origin, float dx, float dy, float dz, float stepLen, float smoothFade) {
      float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
      if (len < 1.0E-4F) {
         List<Vector3f> pts = new ArrayList<>();
         pts.add(new Vector3f(origin));
         return pts;
      } else {
         dx /= len;
         dy /= len;
         dz /= len;
         Vector3f end = new Vector3f(origin.x + dx * stepLen * 5.0F, origin.y + dy * stepLen * 5.0F, origin.z + dz * stepLen * 5.0F);
         long branchSeed = rand.nextLong();
         List<Vector3f> pts = new ArrayList<>();
         pts.add(new Vector3f(origin));
         this.subdivide(pts, origin, end, new Random(branchSeed), 0.667F, 2, smoothFade);
         return pts;
      }
   }

   private void subdivide(List<Vector3f> result, Vector3f a, Vector3f b, Random rand, float roughness, int depth, float smoothFade) {
      this.subdivide(result, a, b, rand, roughness, depth, smoothFade, 7.2F);
   }

   private void subdivide(List<Vector3f> result, Vector3f a, Vector3f b, Random rand, float roughness, int depth, float smoothFade, float groundStraightenRange) {
      this.subdivideInner(result, a, b, rand, roughness, depth, depth, smoothFade, groundStraightenRange);
   }

   private void subdivideInner(
      List<Vector3f> result, Vector3f a, Vector3f b, Random rand, float roughness, int depth, int totalDepth, float smoothFade, float groundStraightenRange
   ) {
      if (depth == 0) {
         result.add(new Vector3f(b));
      } else {
         float activeRoughness = roughness;
         if (depth <= 2) {
            activeRoughness = Mth.lerp(smoothFade, 0.04F, 0.55F) * roughness / 0.58F;
         }

         float segLen = a.distance(b);
         float mx = (a.x + b.x) * 0.5F;
         float my = (a.y + b.y) * 0.5F;
         float mz = (a.z + b.z) * 0.5F;
         float sdx = b.x - a.x;
         float sdy = b.y - a.y;
         float sdz = b.z - a.z;
         if (segLen > 1.0E-4F) {
            sdx /= segLen;
            sdy /= segLen;
            sdz /= segLen;
         }

         float upX = 0.0F;
         float upY = 1.0F;
         float upZ = 0.0F;
         if (Math.abs(sdy) > 0.99F) {
            upX = 1.0F;
            upY = 0.0F;
            upZ = 0.0F;
         }

         float p1x = sdy * upZ - sdz * upY;
         float p1y = sdz * upX - sdx * upZ;
         float p1z = sdx * upY - sdy * upX;
         float p1l = Mth.sqrt(p1x * p1x + p1y * p1y + p1z * p1z);
         if (p1l > 1.0E-4F) {
            p1x /= p1l;
            p1y /= p1l;
            p1z /= p1l;
         }

         float p2x = sdy * p1z - sdz * p1y;
         float p2y = sdz * p1x - sdx * p1z;
         float p2z = sdx * p1y - sdy * p1x;
         float d1 = (rand.nextFloat() - 0.5F) * 2.0F * activeRoughness * segLen;
         float d2 = (rand.nextFloat() - 0.5F) * 2.0F * activeRoughness * segLen;
         float maxDisp = segLen * 0.43F;
         float totalD = Mth.sqrt(d1 * d1 + d2 * d2);
         if (totalD > maxDisp && totalD > 1.0E-4F) {
            float scale = maxDisp / totalD;
            d1 *= scale;
            d2 *= scale;
         }

         float groundFactor = groundStraightenRange > 1.0E-4F ? Mth.clamp(my / groundStraightenRange, 0.0F, 1.0F) : 1.0F;
         d1 *= groundFactor;
         d2 *= groundFactor;
         Vector3f mid = new Vector3f(mx + p1x * d1 + p2x * d2, my + p1y * d1 + p2y * d2, mz + p1z * d1 + p2z * d2);
         float nextRoughness = roughness * 0.62F;
         this.subdivideInner(result, a, mid, rand, nextRoughness, depth - 1, totalDepth, smoothFade, groundStraightenRange);
         this.subdivideInner(result, mid, b, rand, nextRoughness, depth - 1, totalDepth, smoothFade, groundStraightenRange);
      }
   }

   private void drawSegments(
      Matrix4f mat, VertexConsumer vc, List<Vector3f> pts, float hw, float r, float g, float b, float a, float camRelX, float camRelY, float camRelZ
   ) {
      int n = pts.size();
      if (!(hw <= 1.0E-4F) && n >= 2) {
         float[] rx = new float[n];
         float[] ry = new float[n];
         float[] rz = new float[n];

         for (int i = 0; i < n; i++) {
            float sx = 0.0F;
            float sy = 0.0F;
            float sz = 0.0F;
            if (i > 0) {
               float ax = pts.get(i).x - pts.get(i - 1).x;
               float ay = pts.get(i).y - pts.get(i - 1).y;
               float az = pts.get(i).z - pts.get(i - 1).z;
               float al = Mth.sqrt(ax * ax + ay * ay + az * az);
               if (al > 1.0E-4F) {
                  sx += ax / al;
                  sy += ay / al;
                  sz += az / al;
               }
            }

            if (i < n - 1) {
               float bx = pts.get(i + 1).x - pts.get(i).x;
               float by = pts.get(i + 1).y - pts.get(i).y;
               float bz = pts.get(i + 1).z - pts.get(i).z;
               float bl = Mth.sqrt(bx * bx + by * by + bz * bz);
               if (bl > 1.0E-4F) {
                  sx += bx / bl;
                  sy += by / bl;
                  sz += bz / bl;
               }
            }

            float tx = camRelX - pts.get(i).x;
            float ty = camRelY - pts.get(i).y;
            float tz = camRelZ - pts.get(i).z;
            float qx = sy * tz - sz * ty;
            float qy = sz * tx - sx * tz;
            float qz = sx * ty - sy * tx;
            float ql = Mth.sqrt(qx * qx + qy * qy + qz * qz);
            if (!(ql < 1.0E-4F)) {
               qx /= ql;
               qy /= ql;
               qz /= ql;
               float refLen = 1.0F;
               if (i < n - 1) {
                  float bx2 = pts.get(i + 1).x - pts.get(i).x;
                  float by2 = pts.get(i + 1).y - pts.get(i).y;
                  float bz2 = pts.get(i + 1).z - pts.get(i).z;
                  float bl2 = Mth.sqrt(bx2 * bx2 + by2 * by2 + bz2 * bz2);
                  if (bl2 > 1.0E-4F) {
                     bx2 /= bl2;
                     by2 /= bl2;
                     bz2 /= bl2;
                     float px = by2 * tz - bz2 * ty;
                     float py = bz2 * tx - bx2 * tz;
                     float pz = bx2 * ty - by2 * tx;
                     float pl = Mth.sqrt(px * px + py * py + pz * pz);
                     if (pl > 1.0E-4F) {
                        px /= pl;
                        py /= pl;
                        pz /= pl;
                        float cosA = qx * px + qy * py + qz * pz;
                        if (cosA > 0.33F) {
                           refLen = 1.0F / cosA;
                        }
                     }
                  }
               }

               refLen = Math.min(refLen, 3.0F);
               rx[i] = qx * hw * refLen;
               ry[i] = qy * hw * refLen;
               rz[i] = qz * hw * refLen;
            }
         }

         for (int i = 0; i < n - 1; i++) {
            Vector3f p0 = pts.get(i);
            Vector3f p1 = pts.get(i + 1);
            vc.vertex(mat, p0.x - rx[i], p0.y - ry[i], p0.z - rz[i]).color(r, g, b, a).endVertex();
            vc.vertex(mat, p0.x + rx[i], p0.y + ry[i], p0.z + rz[i]).color(r, g, b, a).endVertex();
            vc.vertex(mat, p1.x + rx[i + 1], p1.y + ry[i + 1], p1.z + rz[i + 1]).color(r, g, b, a).endVertex();
            vc.vertex(mat, p1.x - rx[i + 1], p1.y - ry[i + 1], p1.z - rz[i + 1]).color(r, g, b, a).endVertex();
         }
      }
   }
}
