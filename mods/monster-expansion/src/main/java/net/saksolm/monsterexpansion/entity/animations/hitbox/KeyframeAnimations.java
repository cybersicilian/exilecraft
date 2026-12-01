package net.saksolm.monsterexpansion.entity.animations.hitbox;

import org.joml.Vector3f;

public class KeyframeAnimations {
   public static Vector3f posVec(float x, float y, float z) {
      return new Vector3f(-x, y, z);
   }

   public static Vector3f degreeVec(float x, float y, float z) {
      return new Vector3f((float)Math.toRadians((double)x), (float)Math.toRadians((double)y), (float)Math.toRadians((double)z));
   }

   public static Vector3f scaleVec(float x, float y, float z) {
      return new Vector3f(x, y, z);
   }
}
