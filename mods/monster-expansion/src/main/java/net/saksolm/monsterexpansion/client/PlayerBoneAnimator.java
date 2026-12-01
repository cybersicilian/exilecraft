package net.saksolm.monsterexpansion.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class PlayerBoneAnimator<T extends LivingEntity> {
   private final PlayerModel<T> target;
   private final AnimationSystem.AnimationClip animation;
   private final float time;
   private final Map<String, TransformData> startSnapshot;
   private final float blendAlpha;
   private final Map<String, TransformData> lastComputedData = new HashMap<>();
   private final Set<String> boneMask;
   private static final float RAD = (float) (Math.PI / 180.0);
   private static final float PI = (float) Math.PI;
   private final Map<ModelPart, Vector3f> lastEulerMap = new HashMap<>();
   private final Map<ModelPart, PlayerBoneAnimator.PartState> snapshots = new HashMap<>();

   public PlayerBoneAnimator(
      PlayerModel<T> target,
      AnimationSystem.AnimationClip animation,
      float time,
      Map<String, TransformData> startSnapshot,
      float blendAlpha,
      Set<String> boneMask
   ) {
      this.target = target;
      this.animation = animation;
      this.time = time;
      this.startSnapshot = startSnapshot;
      this.blendAlpha = blendAlpha;
      this.boneMask = boneMask;
   }

   public Map<String, TransformData> getLastComputedData() {
      return this.lastComputedData;
   }

   private void snapshot(ModelPart p) {
      if (!this.snapshots.containsKey(p)) {
         this.snapshots.put(p, new PlayerBoneAnimator.PartState(p));
      }
   }

   private void resetPart(ModelPart part) {
      part.xRot = 0.0F;
      part.yRot = 0.0F;
      part.zRot = 0.0F;
   }

   public void apply() {
      if (this.animation != null) {
         this.lastComputedData.clear();
         this.snapshot(this.target.head);
         this.snapshot(this.target.body);
         this.snapshot(this.target.rightArm);
         this.snapshot(this.target.leftArm);
         this.snapshot(this.target.rightLeg);
         this.snapshot(this.target.leftLeg);
         this.snapshot(this.target.hat);
         this.snapshot(this.target.jacket);
         this.snapshot(this.target.rightSleeve);
         this.snapshot(this.target.leftSleeve);
         this.snapshot(this.target.rightPants);
         this.snapshot(this.target.leftPants);
         this.applyBone("head", this.target.head);
         this.applyBone("body", this.target.body);
         this.applyBone("right_leg", this.target.rightLeg);
         this.applyBone("left_leg", this.target.leftLeg);
         this.applyBone("right_arm", this.target.rightArm);
         this.applyBone("left_arm", this.target.leftArm);
         TransformData torsoData = this.getBlendedBoneData("torso", null);
         this.lastComputedData.put("torso", torsoData);
         boolean hasTorso = this.hasBone("torso");
         TransformData rootData = this.getBlendedBoneData("root", null);
         this.lastComputedData.put("root", rootData);
         boolean hasRoot = this.hasBone("root");
         TransformData rightItemData = this.getBlendedBoneData("right_item", null);
         this.lastComputedData.put("right_item", rightItemData);
         TransformData leftItemData = this.getBlendedBoneData("left_item", null);
         this.lastComputedData.put("left_item", leftItemData);
         float pivotY = 12.0F;
         if (hasTorso) {
            this.bakeVirtualParentTransform(this.target.head, torsoData, pivotY);
            this.bakeVirtualParentTransform(this.target.body, torsoData, pivotY);
            this.bakeVirtualParentTransform(this.target.rightArm, torsoData, pivotY);
            this.bakeVirtualParentTransform(this.target.leftArm, torsoData, pivotY);
            this.bakeVirtualParentTransform(this.target.rightLeg, torsoData, pivotY);
            this.bakeVirtualParentTransform(this.target.leftLeg, torsoData, pivotY);
         }

         if (hasRoot) {
            this.bakeVirtualParentTransform(this.target.head, rootData, pivotY);
            this.bakeVirtualParentTransform(this.target.body, rootData, pivotY);
            this.bakeVirtualParentTransform(this.target.rightArm, rootData, pivotY);
            this.bakeVirtualParentTransform(this.target.leftArm, rootData, pivotY);
            this.bakeVirtualParentTransform(this.target.rightLeg, rootData, pivotY);
            this.bakeVirtualParentTransform(this.target.leftLeg, rootData, pivotY);
         }

         this.target.leftSleeve.copyFrom(this.target.leftArm);
         this.target.rightSleeve.copyFrom(this.target.rightArm);
         this.target.leftPants.copyFrom(this.target.leftLeg);
         this.target.rightPants.copyFrom(this.target.rightLeg);
         this.target.jacket.copyFrom(this.target.body);
         this.target.hat.copyFrom(this.target.head);
      }
   }

   private boolean isBoneMaskedOut(String name) {
      return this.boneMask != null && !this.boneMask.isEmpty() ? !this.boneMask.contains(name) && !this.boneMask.contains(this.toCamelCase(name)) : false;
   }

   private boolean hasBone(String name) {
      if (this.isBoneMaskedOut(name)) {
         return false;
      } else if (!this.animation.bones.containsKey(name) && (this.startSnapshot == null || !this.startSnapshot.containsKey(name))) {
         String camel = this.toCamelCase(name);
         return this.animation.bones.containsKey(camel) || this.startSnapshot != null && this.startSnapshot.containsKey(camel);
      } else {
         return true;
      }
   }

   private String toCamelCase(String s) {
      String[] parts = s.split("_");
      StringBuilder sb = new StringBuilder(parts[0]);

      for (int i = 1; i < parts.length; i++) {
         sb.append(Character.toUpperCase(parts[i].charAt(0)));
         sb.append(parts[i].substring(1));
      }

      return sb.toString();
   }

   public void restore() {
      for (Entry<ModelPart, PlayerBoneAnimator.PartState> entry : this.snapshots.entrySet()) {
         entry.getValue().restore(entry.getKey());
      }

      this.snapshots.clear();
   }

   private Quaternionf bedrockToQuat(Vector3f vec) {
      return new Quaternionf().rotationZYX(vec.z() * (float) (Math.PI / 180.0), vec.y() * (float) (Math.PI / 180.0), vec.x() * (float) (Math.PI / 180.0));
   }

   private Quaternionf modelPartToQuat(ModelPart part) {
      return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
   }

   private Vector3f extractStableEulers(Quaternionf q, Vector3f previous) {
      q.normalize();
      float x = q.x();
      float y = q.y();
      float z = q.z();
      float w = q.w();
      float m20 = 2.0F * (x * z - w * y);
      float yaw;
      float pitch;
      float roll;
      if (Math.abs(m20) >= 0.9999F) {
         yaw = (float)((Math.PI / 2) * (double)Math.signum(-m20));
         float targetZ = previous != null ? previous.z : 0.0F;
         roll = targetZ;
         float t1 = 2.0F * (x * y + w * z);
         float t2 = 2.0F * (w * w + x * x) - 1.0F;
         float sum = (float)Math.atan2((double)t1, (double)t2);
         if (m20 < 0.0F) {
            pitch = sum - targetZ;
         } else {
            pitch = sum + targetZ;
         }
      } else {
         yaw = (float)Math.asin((double)(-m20));
         float m00 = 1.0F - 2.0F * (y * y + z * z);
         float m10 = 2.0F * (x * y + w * z);
         float m21 = 2.0F * (y * z + w * x);
         float m22 = 1.0F - 2.0F * (x * x + y * y);
         pitch = (float)Math.atan2((double)m21, (double)m22);
         roll = (float)Math.atan2((double)m10, (double)m00);
      }

      return new Vector3f(pitch, yaw, roll);
   }

   private void applyRotationWithContinuity(ModelPart part, Quaternionf newRotation) {
      Vector3f previous = this.lastEulerMap.getOrDefault(part, new Vector3f(0.0F, 0.0F, 0.0F));
      Vector3f eulers = this.extractStableEulers(newRotation, previous);
      Vector3f alias = new Vector3f(eulers.x + (float) Math.PI, (float) Math.PI - eulers.y, eulers.z + (float) Math.PI);
      alias.x = this.normalizeAngle(alias.x);
      alias.y = this.normalizeAngle(alias.y);
      alias.z = this.normalizeAngle(alias.z);
      eulers.x = this.normalizeAngle(eulers.x);
      eulers.y = this.normalizeAngle(eulers.y);
      eulers.z = this.normalizeAngle(eulers.z);
      if (this.distSq(previous, alias) < this.distSq(previous, eulers)) {
         eulers = alias;
      }

      this.lastEulerMap.put(part, new Vector3f(eulers));
      part.xRot = eulers.x;
      part.yRot = eulers.y;
      part.zRot = eulers.z;
   }

   private float normalizeAngle(float a) {
      while (a > (float) Math.PI) {
         a -= (float) (Math.PI * 2);
      }

      while (a < (float) -Math.PI) {
         a += (float) (Math.PI * 2);
      }

      return a;
   }

   private float distSq(Vector3f a, Vector3f b) {
      float dx = a.x - b.x;
      float dy = a.y - b.y;
      float dz = a.z - b.z;
      return dx * dx + dy * dy + dz * dz;
   }

   private void bakeVirtualParentTransform(ModelPart part, TransformData parentData, float pivotY) {
      Quaternionf parentQuat = this.bedrockToQuat(parentData.rotation);
      Vector3f offset = new Vector3f(part.x, part.y - pivotY, part.z);
      parentQuat.transform(offset);
      part.x = offset.x() + parentData.position.x();
      part.y = offset.y() + pivotY - parentData.position.y();
      part.z = offset.z() + parentData.position.z();
      Quaternionf childQuat = this.modelPartToQuat(part);
      parentQuat.mul(childQuat);
      this.applyRotationWithContinuity(part, parentQuat);
   }

   private float rotLerp(float start, float end, float alpha) {
      float diff = end - start;

      while (diff < -180.0F) {
         diff += 360.0F;
      }

      while (diff >= 180.0F) {
         diff -= 360.0F;
      }

      return start + alpha * diff;
   }

   private float easeInOutCubic(float t) {
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow((double)(-2.0F * t + 2.0F), 3.0) / 2.0F;
   }

   private Vector3f lerpRotation(Vector3f start, Vector3f end, float alpha) {
      float diffX = Math.abs(this.rotLerp(0.0F, end.x - start.x, 1.0F));
      float diffY = Math.abs(this.rotLerp(0.0F, end.y - start.y, 1.0F));
      float diffZ = Math.abs(this.rotLerp(0.0F, end.z - start.z, 1.0F));
      float maxDiff = Math.max(Math.max(diffX, diffY), diffZ);
      float easedAlpha = alpha;
      if (maxDiff > 45.0F) {
         easedAlpha = this.easeInOutCubic(alpha);
      }

      return new Vector3f(this.rotLerp(start.x, end.x, easedAlpha), this.rotLerp(start.y, end.y, easedAlpha), this.rotLerp(start.z, end.z, easedAlpha));
   }

   private TransformData getBlendedBoneData(String boneName, ModelPart vanillaPart) {
      Vector3f finalRot = new Vector3f(0.0F, 0.0F, 0.0F);
      Vector3f finalPos = new Vector3f(0.0F, 0.0F, 0.0F);
      AnimationSystem.BoneAnimation boneAnim = this.animation.bones.get(boneName);
      if (boneAnim == null) {
         boneAnim = this.animation.bones.get(this.toCamelCase(boneName));
      }

      if (boneAnim != null) {
         finalRot = boneAnim.getRotationAt(this.time);
         finalPos = boneAnim.getPositionAt(this.time);
      } else if (vanillaPart != null) {
         float deg = 180.0F / (float)Math.PI;
         finalRot = new Vector3f(vanillaPart.xRot * deg, vanillaPart.yRot * deg, vanillaPart.zRot * deg);
         finalPos = new Vector3f(0.0F, 0.0F, 0.0F);
      }

      TransformData currentData = new TransformData(finalRot, finalPos);
      TransformData start = null;
      if (this.startSnapshot != null) {
         start = this.startSnapshot.get(boneName);
         if (start == null) {
            start = this.startSnapshot.get(this.toCamelCase(boneName));
         }
      }

      if (start == null && this.blendAlpha < 1.0F) {
         start = new TransformData(new Vector3f(0.0F, 0.0F, 0.0F), new Vector3f(0.0F, 0.0F, 0.0F));
      }

      if (start != null && this.blendAlpha < 1.0F) {
         Vector3f blendedRot = this.lerpRotation(start.rotation, currentData.rotation, this.blendAlpha);
         Vector3f blendedPos = new Vector3f(start.position).lerp(currentData.position, this.blendAlpha);
         return new TransformData(blendedRot, blendedPos);
      } else {
         return currentData;
      }
   }

   private void applyBone(String boneName, ModelPart part) {
      if (this.hasBone(boneName)) {
         TransformData data = this.getBlendedBoneData(boneName, part);
         this.resetPart(part);
         Quaternionf q = this.bedrockToQuat(data.rotation);
         this.applyRotationWithContinuity(part, q);
         part.x = part.x + data.position.x();
         part.y = part.y - data.position.y();
         part.z = part.z + data.position.z();
         this.lastComputedData.put(boneName, data);
      } else {
         float deg = 180.0F / (float)Math.PI;
         Vector3f vanillaRot = new Vector3f(part.xRot * deg, part.yRot * deg, part.zRot * deg);
         this.lastComputedData.put(boneName, new TransformData(vanillaRot, new Vector3f(0.0F, 0.0F, 0.0F)));
      }
   }

   private static class PartState {
      float x;
      float y;
      float z;
      float xRot;
      float yRot;
      float zRot;

      PartState(ModelPart p) {
         this.x = p.x;
         this.y = p.y;
         this.z = p.z;
         this.xRot = p.xRot;
         this.yRot = p.yRot;
         this.zRot = p.zRot;
      }

      void restore(ModelPart p) {
         p.x = this.x;
         p.y = this.y;
         p.z = this.z;
         p.xRot = this.xRot;
         p.yRot = this.yRot;
         p.zRot = this.zRot;
      }
   }
}
