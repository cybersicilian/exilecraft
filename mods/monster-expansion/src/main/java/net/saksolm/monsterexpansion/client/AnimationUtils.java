package net.saksolm.monsterexpansion.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public class AnimationUtils {
   public static Vector3f convertBedrockRotation(Vector3f bedrockRot) {
      float rX = (float)Math.toRadians((double)bedrockRot.x());
      float rY = (float)Math.toRadians((double)bedrockRot.y());
      float rZ = (float)Math.toRadians((double)bedrockRot.z());
      Quaternionf rotation = new Quaternionf().rotationZYX(rZ, rY, rX);
      Quaternionf javaQuat = new Quaternionf().rotationZYX(-rZ, -rY, rX);
      Vector3f javaEuler = new Vector3f();
      javaQuat.getEulerAnglesZYX(javaEuler);
      return new Vector3f(javaEuler.z, javaEuler.y, javaEuler.x);
   }

   public static Vector3f convertBedrockPosition(Vector3f bedrockPos) {
      return new Vector3f(bedrockPos.x(), -bedrockPos.y(), bedrockPos.z());
   }
}
