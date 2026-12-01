package net.saksolm.monsterexpansion.entity.animations;

import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.util.AnimationBlender;
import net.saksolm.monsterexpansion.entity.util.SmoothRotator;

public class LeivekilthAnimationState {
   private static final int HISTORY_LENGTH = 20;
   private final SmoothRotator[] yawRotators;
   private final SmoothRotator[] pitchRotators;
   private final Vec3[] bodyPositionHistory = new Vec3[20];
   private final float[] bodyHeadYawHistory = new float[20];
   private final float[] bodyPitchHistory = new float[20];
   private final float[] bodyBodyYawHistory = new float[20];
   private int historyIndex = 0;
   private final AnimationBlender globalBlender = new AnimationBlender();
   private boolean usedGimbalWorkaroundLastFrame = false;

   public LeivekilthAnimationState() {
      int SPINE_BONE_COUNT = 9;
      this.yawRotators = new SmoothRotator[9];
      this.pitchRotators = new SmoothRotator[9];

      for (int i = 0; i < 9; i++) {
         this.yawRotators[i] = new SmoothRotator(0.0F);
         this.pitchRotators[i] = new SmoothRotator(0.0F);
      }

      for (int i = 0; i < 20; i++) {
         this.bodyPositionHistory[i] = Vec3.ZERO;
      }
   }

   public SmoothRotator[] getYawRotators() {
      return this.yawRotators;
   }

   public SmoothRotator[] getPitchRotators() {
      return this.pitchRotators;
   }

   public Vec3[] getBodyPositionHistory() {
      return this.bodyPositionHistory;
   }

   public float[] getBodyHeadYawHistory() {
      return this.bodyHeadYawHistory;
   }

   public float[] getBodyPitchHistory() {
      return this.bodyPitchHistory;
   }

   public float[] getBodyBodyYawHistory() {
      return this.bodyBodyYawHistory;
   }

   public int getAndIncrementHistoryIndex() {
      int oldIndex = this.historyIndex;
      this.historyIndex = (this.historyIndex + 1) % 20;
      return oldIndex;
   }

   public AnimationBlender getGlobalBlender() {
      return this.globalBlender;
   }

   public boolean usedGimbalWorkaroundLastFrame() {
      return this.usedGimbalWorkaroundLastFrame;
   }

   public void setUsedGimbalWorkaroundLastFrame(boolean value) {
      this.usedGimbalWorkaroundLastFrame = value;
   }
}
