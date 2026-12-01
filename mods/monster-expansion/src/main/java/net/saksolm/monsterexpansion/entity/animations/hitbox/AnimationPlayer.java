package net.saksolm.monsterexpansion.entity.animations.hitbox;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class AnimationPlayer {
   private final Map<String, AnimationDefinition> registeredAnimations = new HashMap<>();
   private final Map<String, AnimationPlayer.ActiveAnimation> activeAnimations = new HashMap<>();
   private final Map<String, String> boneHierarchy;
   private final Map<String, Vec3> defaultOffsets;
   private final Map<String, Vec3> defaultRotations;
   private final Map<String, Vector3f> precalculatedDefaultOffsets = new HashMap<>();
   private final Map<String, Quaternionf> precalculatedDefaultQuats = new HashMap<>();
   private final Map<String, AnimationPlayer.Transform> transformCache = new HashMap<>();
   private final Map<String, Quaternionf> rotationCache = new HashMap<>();
   Map<String, Quaternionf> defaultQuatCache = new HashMap<>();
   private final Vector3f scratchVec = new Vector3f();
   private final Vector3f scratchPos = new Vector3f();
   private final Vector3f scratchRot = new Vector3f();
   private final Quaternionf scratchQuat = new Quaternionf();
   private final Map<String, Vector3f> precalculatedDefaultEulers = new HashMap<>();
   private final Map<String, Vector3f> proceduralAimRotations = new HashMap<>();
   private final Map<String, Vector3f> proceduralRawRotations = new HashMap<>();

   public AnimationPlayer(Map<String, String> boneHierarchy, Map<String, Vec3> defaultOffsets, Map<String, Vec3> defaultRotations) {
      this.boneHierarchy = boneHierarchy;
      this.defaultOffsets = defaultOffsets;
      this.defaultRotations = defaultRotations;
      Set<String> allBones = new HashSet<>();
      allBones.addAll(boneHierarchy.keySet());
      allBones.addAll(boneHierarchy.values());

      for (String boneName : allBones) {
         if (defaultRotations.containsKey(boneName)) {
            Vec3 vec = defaultRotations.get(boneName);
            Quaternionf quat = new Quaternionf().rotationZYX((float)vec.z, (float)(-vec.y), (float)(-vec.x));
            this.precalculatedDefaultQuats.put(boneName, quat);
            this.precalculatedDefaultEulers.put(boneName, new Vector3f((float)vec.x, (float)vec.y, (float)vec.z));
         } else {
            this.precalculatedDefaultQuats.put(boneName, new Quaternionf());
            this.precalculatedDefaultEulers.put(boneName, new Vector3f(0.0F, 0.0F, 0.0F));
         }

         if (defaultOffsets.containsKey(boneName)) {
            Vec3 vec = defaultOffsets.get(boneName);
            this.precalculatedDefaultOffsets.put(boneName, new Vector3f((float)vec.x, (float)vec.y, (float)vec.z));
         } else {
            this.precalculatedDefaultOffsets.put(boneName, new Vector3f(0.0F, 0.0F, 0.0F));
         }

         if (defaultRotations.containsKey(boneName)) {
            Vec3 vec = defaultRotations.get(boneName);
            Quaternionf quat = new Quaternionf().rotationZYX((float)vec.z, (float)(-vec.y), (float)(-vec.x));
            this.precalculatedDefaultQuats.put(boneName, quat);
         } else {
            this.precalculatedDefaultQuats.put(boneName, new Quaternionf());
         }
      }
   }

   public void tick() {
      this.transformCache.clear();
      this.rotationCache.clear();
      if (!this.activeAnimations.isEmpty()) {
         Iterator<Entry<String, AnimationPlayer.ActiveAnimation>> iterator = this.activeAnimations.entrySet().iterator();

         while (iterator.hasNext()) {
            AnimationPlayer.ActiveAnimation anim = iterator.next().getValue();
            if (!anim.externallyManaged) {
               anim.animationTick = anim.animationTick + anim.playbackSpeed;
               float lengthTicks = anim.definition.lengthInSeconds() * 20.0F;
               if (anim.animationTick >= lengthTicks) {
                  if (anim.definition.looping()) {
                     anim.animationTick %= lengthTicks;
                  } else {
                     iterator.remove();
                  }
               }
            }
         }
      }
   }

   public Vec3 getAbsolutePartPosition(String boneName) {
      AnimationPlayer.Transform finalTransform = this.getRecursiveTransform(boneName);
      return new Vec3((double)finalTransform.position.x, (double)finalTransform.position.y, (double)finalTransform.position.z);
   }

   private AnimationPlayer.Transform getRecursiveTransform(String boneName) {
      if (this.transformCache.containsKey(boneName)) {
         return this.transformCache.get(boneName);
      } else {
         String parentName = this.boneHierarchy.get(boneName);
         AnimationPlayer.Transform parentTransform = null;
         if (parentName != null) {
            parentTransform = this.getRecursiveTransform(parentName);
         }

         Vector3f defaultPos = this.precalculatedDefaultOffsets.get(boneName);
         Quaternionf defaultRotQuat = this.precalculatedDefaultQuats.get(boneName);
         Vector3f defaultEuler = this.precalculatedDefaultEulers.get(boneName);
         if (defaultPos == null) {
            defaultPos = new Vector3f();
         }

         if (defaultRotQuat == null) {
            defaultRotQuat = new Quaternionf();
         }

         if (defaultEuler == null) {
            defaultEuler = new Vector3f();
         }

         this.scratchPos.set(0.0F, 0.0F, 0.0F);
         this.scratchRot.set(0.0F, 0.0F, 0.0F);

         for (AnimationPlayer.ActiveAnimation anim : this.activeAnimations.values()) {
            Vec3 animPosVec = this.getInterpolatedVector(anim, boneName, AnimationChannel.Targets.POSITION);
            Vec3 animRotVec = this.getInterpolatedVector(anim, boneName, AnimationChannel.Targets.ROTATION);
            float scale = anim.animationScale;
            this.scratchPos
               .add((float)(animPosVec.x * (double)scale), (float)(animPosVec.y * (double)scale), (float)(animPosVec.z * (double)scale));
            this.scratchRot
               .add((float)(animRotVec.x * (double)scale), (float)(animRotVec.y * (double)scale), (float)(animRotVec.z * (double)scale));
         }

         float totalX = defaultEuler.x + this.scratchRot.x;
         float totalY = defaultEuler.y + this.scratchRot.y;
         float totalZ = defaultEuler.z + this.scratchRot.z;
         Vector3f rawRot = this.proceduralRawRotations.get(boneName);
         if (rawRot != null) {
            totalX += rawRot.x;
            totalY += rawRot.y;
            totalZ += rawRot.z;
         }

         Quaternionf finalLocalRot = new Quaternionf().rotationZYX(totalZ, -totalY, -totalX);
         Vector3f aimRot = this.proceduralAimRotations.get(boneName);
         if (aimRot != null) {
            Quaternionf rEntity = new Quaternionf().rotationYXZ(-aimRot.y, -aimRot.x, aimRot.z);
            Quaternionf parentGlobalRot = parentTransform != null ? parentTransform.rotation : new Quaternionf();
            Quaternionf parentInv = new Quaternionf(parentGlobalRot).invert();
            Quaternionf rLocal = parentInv.mul(rEntity).mul(parentGlobalRot);
            finalLocalRot = rLocal.mul(finalLocalRot);
         }

         Vector3f animatedPos = new Vector3f(this.scratchPos).mul(0.0625F);
         defaultRotQuat.transform(animatedPos);
         Vector3f finalLocalPos = animatedPos.add(defaultPos);
         AnimationPlayer.Transform result;
         if (parentTransform == null) {
            result = new AnimationPlayer.Transform(finalLocalPos, finalLocalRot);
         } else {
            Quaternionf finalRot = new Quaternionf(parentTransform.rotation).mul(finalLocalRot);
            Vector3f finalPos = new Vector3f(finalLocalPos);
            parentTransform.rotation.transform(finalPos);
            finalPos.add(parentTransform.position);
            result = new AnimationPlayer.Transform(finalPos, finalRot);
         }

         this.transformCache.put(boneName, result);
         return result;
      }
   }

   private AnimationPlayer.Transform getSkeletalTransform(String boneName) {
      Vector3f defaultPos = this.toJomlVec3(this.defaultOffsets.getOrDefault(boneName, Vec3.ZERO));
      Vector3f defaultRotEuler = this.toJomlVec3(this.defaultRotations.getOrDefault(boneName, Vec3.ZERO));
      String parentName = this.boneHierarchy.get(boneName);
      Vector3f totalAnimatedRotEuler = new Vector3f();

      for (AnimationPlayer.ActiveAnimation anim : this.activeAnimations.values()) {
         Vec3 animRotVec = this.getInterpolatedVector(anim, boneName, AnimationChannel.Targets.ROTATION);
         totalAnimatedRotEuler.add(
            (float)(animRotVec.x * (double)anim.animationScale),
            (float)(animRotVec.y * (double)anim.animationScale),
            (float)(animRotVec.z * (double)anim.animationScale)
         );
      }

      Vector3f finalLocalRotEuler = new Vector3f(defaultRotEuler).add(totalAnimatedRotEuler);
      Quaternionf finalLocalRot = new Quaternionf().rotationZYX(finalLocalRotEuler.z, -finalLocalRotEuler.y, -finalLocalRotEuler.x);
      if (parentName == null) {
         return new AnimationPlayer.Transform(defaultPos, finalLocalRot);
      } else {
         AnimationPlayer.Transform parentSkeletalTransform = this.getSkeletalTransform(parentName);
         Quaternionf finalRot = new Quaternionf(parentSkeletalTransform.rotation).mul(finalLocalRot);
         Vector3f finalPos = new Vector3f(defaultPos);
         parentSkeletalTransform.rotation.transform(finalPos);
         finalPos.add(parentSkeletalTransform.position);
         return new AnimationPlayer.Transform(finalPos, finalRot);
      }
   }

   public Quaternionf getAbsolutePartRotation(String boneName) {
      return this.getRecursiveRotationCorrect(boneName);
   }

   private Quaternionf getRecursiveRotationCorrect(String boneName) {
      if (this.rotationCache.containsKey(boneName)) {
         return this.rotationCache.get(boneName);
      } else {
         String parentName = this.boneHierarchy.get(boneName);
         Quaternionf parentRotation = null;
         if (parentName != null) {
            parentRotation = this.getRecursiveRotationCorrect(parentName);
         }

         Vector3f defaultRotDeg = this.toJomlVec3(this.defaultRotations.getOrDefault(boneName, Vec3.ZERO));
         Vector3f defaultRotRad = new Vector3f(defaultRotDeg).mul((float) (Math.PI / 180.0));
         Vector3f totalAnimatedRotRad = new Vector3f();

         for (AnimationPlayer.ActiveAnimation anim : this.activeAnimations.values()) {
            Vec3 animRotVec = this.getInterpolatedVector(anim, boneName, AnimationChannel.Targets.ROTATION);
            float scale = anim.animationScale;
            totalAnimatedRotRad.add(
               (float)(animRotVec.x * (double)scale), (float)(animRotVec.y * (double)scale), (float)(animRotVec.z * (double)scale)
            );
         }

         Vector3f finalLocalRotRad = new Vector3f(defaultRotRad).add(totalAnimatedRotRad);
         Vector3f rawRot = this.proceduralRawRotations.get(boneName);
         if (rawRot != null) {
            finalLocalRotRad.x = finalLocalRotRad.x + rawRot.x;
            finalLocalRotRad.y = finalLocalRotRad.y + rawRot.y;
            finalLocalRotRad.z = finalLocalRotRad.z + rawRot.z;
         }

         Quaternionf finalLocalQuat = this.eulerToQuaternionCorrect(this.toVec3(finalLocalRotRad));
         Vector3f aimRot = this.proceduralAimRotations.get(boneName);
         if (aimRot != null) {
            Quaternionf rEntity = new Quaternionf().rotationYXZ(-aimRot.y, -aimRot.x, aimRot.z);
            Quaternionf pRot = parentRotation != null ? parentRotation : new Quaternionf();
            Quaternionf pInv = new Quaternionf(pRot).invert();
            Quaternionf rLocal = pInv.mul(rEntity).mul(pRot);
            finalLocalQuat = rLocal.mul(finalLocalQuat);
         }

         Quaternionf finalRotation;
         if (parentRotation == null) {
            finalRotation = finalLocalQuat;
         } else {
            finalRotation = new Quaternionf(parentRotation).mul(finalLocalQuat);
         }

         this.rotationCache.put(boneName, finalRotation);
         return finalRotation;
      }
   }

   private Quaternionf eulerToQuaternionCorrect(Vec3 eulerRad) {
      return new Quaternionf().rotationZYX((float)eulerRad.z, (float)(-eulerRad.y), (float)eulerRad.x);
   }

   private Quaternionf eulerToQuaternion(Vec3 eulerRad) {
      return new Quaternionf().rotationZYX((float)eulerRad.z, (float)(-eulerRad.y), (float)(-eulerRad.x));
   }

   private Quaternionf eulerToQuaternion(float x, float y, float z) {
      return this.scratchQuat.identity().rotationZYX(z, -y, -x);
   }

   private Vec3 getInterpolatedVector(AnimationPlayer.ActiveAnimation anim, String boneName, AnimationChannel.Targets targetType) {
      List<AnimationChannel> timelines = anim.definition.boneAnimations().get(boneName);
      if (timelines == null) {
         return Vec3.ZERO;
      } else {
         for (AnimationChannel timeline : timelines) {
            if (timeline.target() == targetType) {
               float tickCompensation = 3.0F;
               float projectedTime = (anim.animationTick + tickCompensation) / 20.0F;
               return this.lerp(projectedTime, timeline);
            }
         }

         return Vec3.ZERO;
      }
   }

   private Vec3 lerp(float currentTime, AnimationChannel timeline) {
      Keyframe[] keyframes = timeline.keyframes();
      if (keyframes.length == 0) {
         return Vec3.ZERO;
      } else {
         Keyframe prev = keyframes[0];
         if (currentTime <= prev.timestamp()) {
            return this.toVec3(prev.target());
         } else {
            Keyframe next = keyframes[keyframes.length - 1];

            for (int i = 1; i < keyframes.length; i++) {
               next = keyframes[i];
               if (currentTime < next.timestamp()) {
                  break;
               }

               prev = next;
            }

            if (next == prev) {
               return this.toVec3(next.target());
            } else {
               float progress = (currentTime - prev.timestamp()) / (next.timestamp() - prev.timestamp());
               Vector3f interpolated = new Vector3f();
               prev.target().lerp(next.target(), progress, interpolated);
               return this.toVec3(interpolated);
            }
         }
      }
   }

   public void setScale(String animName, float scale) {
      AnimationPlayer.ActiveAnimation anim = this.activeAnimations.get(animName);
      if (anim != null) {
         anim.animationScale = Mth.clamp(scale, 0.0F, 1.0F);
      }
   }

   public void registerAnimation(String name, AnimationDefinition animation) {
      this.registeredAnimations.put(name, animation);
   }

   public void playAnimation(String name, float speed, boolean isExternallyManaged) {
      if (this.registeredAnimations.containsKey(name) && !this.activeAnimations.containsKey(name)) {
         AnimationPlayer.ActiveAnimation newAnim = new AnimationPlayer.ActiveAnimation(this.registeredAnimations.get(name));
         newAnim.playbackSpeed = Math.max(0.0F, speed);
         newAnim.externallyManaged = isExternallyManaged;
         this.activeAnimations.put(name, newAnim);
      }
   }

   public void playAnimation(String name, float speed) {
      this.playAnimation(name, speed, false);
   }

   public void playAnimation(String name) {
      this.playAnimation(name, 1.0F);
   }

   public void stopAnimation(String name) {
      this.activeAnimations.remove(name);
   }

   public boolean isPlaying(String name) {
      return this.activeAnimations.containsKey(name);
   }

   public void setSpeed(String animName, float speed) {
      AnimationPlayer.ActiveAnimation anim = this.activeAnimations.get(animName);
      if (anim != null) {
         anim.playbackSpeed = Math.max(0.0F, speed);
      }
   }

   public void setAnimationTick(String animName, float tick) {
      AnimationPlayer.ActiveAnimation anim = this.activeAnimations.get(animName);
      if (anim != null) {
         anim.animationTick = tick;
      }
   }

   public AnimationDefinition getAnimation(String name) {
      return this.registeredAnimations.get(name);
   }

   private Vec3 toVec3(Vector3f jomlVec) {
      return new Vec3((double)jomlVec.x, (double)jomlVec.y, (double)jomlVec.z);
   }

   private Vector3f toJomlVec3(Vec3 vec) {
      return new Vector3f((float)vec.x(), (float)vec.y(), (float)vec.z());
   }

   public void setProceduralAimRotation(String boneName, float xRad, float yRad, float zRad) {
      this.proceduralAimRotations.put(boneName, new Vector3f(xRad, yRad, zRad));
   }

   public void setProceduralRawRotation(String boneName, float xRad, float yRad, float zRad) {
      this.proceduralRawRotations.put(boneName, new Vector3f(xRad, yRad, zRad));
   }

   private static class ActiveAnimation {
      final AnimationDefinition definition;
      float animationTick = 0.0F;
      float playbackSpeed = 1.0F;
      boolean externallyManaged = false;
      float animationScale = 1.0F;

      ActiveAnimation(AnimationDefinition definition) {
         this.definition = definition;
      }
   }

   private static record Transform(Vector3f position, Quaternionf rotation) {
   }
}
