package net.saksolm.monsterexpansion.client;

import org.joml.Vector3f;

public class TransformData {
   public final Vector3f rotation;
   public final Vector3f position;

   public TransformData(Vector3f rotation, Vector3f position) {
      this.rotation = rotation;
      this.position = position;
   }
}
