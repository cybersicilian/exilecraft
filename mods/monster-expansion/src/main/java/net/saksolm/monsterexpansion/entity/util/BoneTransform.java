package net.saksolm.monsterexpansion.entity.util;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public record BoneTransform(float xRot, float yRot, float zRot, float x, float y, float z) {
   public static BoneTransform from(ModelPart part) {
      return new BoneTransform(part.xRot, part.yRot, part.zRot, part.x, part.y, part.z);
   }

   public void applyTo(ModelPart part) {
      part.xRot = this.xRot;
      part.yRot = this.yRot;
      part.zRot = this.zRot;
      part.x = this.x;
      part.y = this.y;
      part.z = this.z;
   }

   public static BoneTransform lerp(BoneTransform from, BoneTransform to, float alpha) {
      return new BoneTransform(
         lerpRotation(from.xRot, to.xRot, alpha),
         lerpRotation(from.yRot, to.yRot, alpha),
         lerpRotation(from.zRot, to.zRot, alpha),
         Mth.lerp(alpha, from.x, to.x),
         Mth.lerp(alpha, from.y, to.y),
         Mth.lerp(alpha, from.z, to.z)
      );
   }

   public static BoneTransform offset(BoneTransform from, BoneTransform to) {
      return new BoneTransform(
         wrapAngle(from.xRot - to.xRot), wrapAngle(from.yRot - to.yRot), wrapAngle(from.zRot - to.zRot), from.x - to.x, from.y - to.y, from.z - to.z
      );
   }

   public static BoneTransform addScaled(BoneTransform base, BoneTransform offset, float scale) {
      return new BoneTransform(
         base.xRot + offset.xRot * scale,
         base.yRot + offset.yRot * scale,
         base.zRot + offset.zRot * scale,
         base.x + offset.x * scale,
         base.y + offset.y * scale,
         base.z + offset.z * scale
      );
   }

   private static float wrapAngle(float angle) {
      while (angle < (float) -Math.PI) {
         angle += (float) (Math.PI * 2);
      }

      while (angle >= (float) Math.PI) {
         angle -= (float) (Math.PI * 2);
      }

      return angle;
   }

   private static float lerpRotation(float start, float end, float alpha) {
      float diff = end - start;

      while (diff < (float) -Math.PI) {
         diff += (float) (Math.PI * 2);
      }

      while (diff >= (float) Math.PI) {
         diff -= (float) (Math.PI * 2);
      }

      return start + alpha * diff;
   }
}
