package net.saksolm.monsterexpansion.util;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.client.AnimationSystem;
import net.saksolm.monsterexpansion.client.TransformData;
import org.joml.Vector3f;

public class ServerAnimationSnapshot {
   public static Map<String, TransformData> computeSnapshot(ResourceLocation animId, float timeInSeconds) {
      Map<String, TransformData> snapshot = new HashMap<>();
      AnimationSystem.AnimationClip clip = AnimationSystem.getAnimation(animId);
      if (clip == null) {
         return snapshot;
      } else {
         for (Entry<String, AnimationSystem.BoneAnimation> entry : clip.bones.entrySet()) {
            String boneName = entry.getKey();
            AnimationSystem.BoneAnimation boneAnim = entry.getValue();
            Vector3f rotation = boneAnim.getRotationAt(timeInSeconds);
            Vector3f position = boneAnim.getPositionAt(timeInSeconds);
            snapshot.put(boneName, new TransformData(rotation, position));
         }

         return snapshot;
      }
   }
}
