package net.saksolm.monsterexpansion.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public class AnimationMath {
   private static final float RAD = (float) (Math.PI / 180.0);

   public static Vector3f bedrockToMc(Vector3f bedrockDeg) {
      Quaternionf q = new Quaternionf()
         .rotationXYZ(bedrockDeg.x() * (float) (Math.PI / 180.0), bedrockDeg.y() * (float) (Math.PI / 180.0), bedrockDeg.z() * (float) (Math.PI / 180.0));
      Vector3f javaEulers = new Vector3f();
      q.getEulerAnglesZYX(javaEulers);
      return new Vector3f(javaEulers.z, -javaEulers.y, -javaEulers.x);
   }

   public static Vector3f slerp(Vector3f startDeg, Vector3f endDeg, float alpha) {
      Quaternionf qStart = new Quaternionf()
         .rotationXYZ(startDeg.x() * (float) (Math.PI / 180.0), startDeg.y() * (float) (Math.PI / 180.0), startDeg.z() * (float) (Math.PI / 180.0));
      Quaternionf qEnd = new Quaternionf()
         .rotationXYZ(endDeg.x() * (float) (Math.PI / 180.0), endDeg.y() * (float) (Math.PI / 180.0), endDeg.z() * (float) (Math.PI / 180.0));
      qStart.slerp(qEnd, alpha);
      Vector3f result = new Vector3f();
      qStart.getEulerAnglesXYZ(result);
      return result.mul(180.0F / (float)Math.PI);
   }
}
