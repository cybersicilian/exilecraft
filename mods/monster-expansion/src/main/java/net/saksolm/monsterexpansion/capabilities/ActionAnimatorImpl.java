package net.saksolm.monsterexpansion.capabilities;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.client.TransformData;

public class ActionAnimatorImpl implements IActionAnimator {
   private ResourceLocation currentAnim = null;
   private int timer = 0;
   private int length = 0;
   private boolean lockHead = false;
   private float forcedYaw = -1.0F;
   private int transitionDuration = 0;
   private int transitionTimer = 0;
   private Map<String, TransformData> lastSnapshot = new HashMap<>();
   private Set<String> boneMask = new HashSet<>();
   private boolean looping = false;
   private float speed = 1.0F;
   private float speedRemainder = 0.0F;
   private int lastUpdateTick = -1;
   private ResourceLocation lastServerAnimID = null;
   private float lastServerAnimTime = 0.0F;

   @Override
   public boolean isPlaying() {
      if (this.currentAnim == null) {
         return false;
      } else {
         return this.timer > 0 ? true : this.transitionTimer < this.transitionDuration;
      }
   }

   @Override
   public void playAnimation(ResourceLocation animationId, int duration, boolean lockHead, float forcedYaw) {
      this.playAnimation(animationId, duration, lockHead, forcedYaw, 0, new HashMap<>(), new HashSet<>());
   }

   @Override
   public void playAnimation(ResourceLocation animationId, int duration, boolean lockHead, float forcedYaw, int transitionTicks) {
      this.playAnimation(animationId, duration, lockHead, forcedYaw, transitionTicks, new HashMap<>(), new HashSet<>());
   }

   @Override
   public void playAnimation(
      ResourceLocation animationId, int duration, boolean lockHead, float forcedYaw, int transitionTicks, Map<String, TransformData> snapshot
   ) {
      this.playAnimation(animationId, duration, lockHead, forcedYaw, transitionTicks, snapshot, new HashSet<>());
   }

   @Override
   public void playAnimation(
      ResourceLocation animationId,
      int duration,
      boolean lockHead,
      float forcedYaw,
      int transitionTicks,
      Map<String, TransformData> snapshot,
      Set<String> boneMask
   ) {
      this.playAnimation(animationId, duration, lockHead, forcedYaw, transitionTicks, snapshot, boneMask, false);
   }

   @Override
   public void playAnimation(
      ResourceLocation animationId,
      int duration,
      boolean lockHead,
      float forcedYaw,
      int transitionTicks,
      Map<String, TransformData> snapshot,
      Set<String> boneMask,
      boolean looping
   ) {
      this.currentAnim = animationId;
      this.timer = duration;
      this.length = duration;
      this.lockHead = lockHead;
      this.forcedYaw = forcedYaw;
      this.looping = looping;
      this.speed = 1.0F;
      this.speedRemainder = 0.0F;
      this.transitionDuration = transitionTicks;
      this.transitionTimer = 0;
      this.lastSnapshot.clear();
      if (snapshot != null) {
         this.lastSnapshot.putAll(snapshot);
      }

      this.boneMask.clear();
      if (boneMask != null) {
         this.boneMask.addAll(boneMask);
      }
   }

   @Override
   public void stop() {
      this.timer = 0;
      this.length = 0;
      this.currentAnim = null;
      this.forcedYaw = -1.0F;
      this.lastSnapshot.clear();
      this.boneMask.clear();
      this.looping = false;
      this.speed = 1.0F;
      this.speedRemainder = 0.0F;
      this.transitionTimer = 0;
      this.transitionDuration = 0;
   }

   @Override
   public ResourceLocation getAnimationID() {
      return this.currentAnim;
   }

   @Override
   public int getTimer() {
      return this.timer;
   }

   @Override
   public int getLength() {
      return this.length;
   }

   @Override
   public float getForcedYaw() {
      return this.forcedYaw;
   }

   @Override
   public boolean shouldLockHead() {
      return this.lockHead;
   }

   @Override
   public Set<String> getBoneMask() {
      return this.boneMask;
   }

   @Override
   public boolean isLooping() {
      return this.looping;
   }

   @Override
   public float getSpeed() {
      return this.speed;
   }

   @Override
   public void setSpeed(float speed) {
      this.speed = speed;
   }

   @Override
   public void decreaseTimer(int tickCount) {
      if (this.lastUpdateTick != tickCount) {
         this.lastUpdateTick = tickCount;
         float decrement = this.speed + this.speedRemainder;
         int whole = (int)decrement;
         this.speedRemainder = decrement - (float)whole;
         if (this.timer > 0) {
            this.timer = Math.max(0, this.timer - whole);
         }

         if (this.timer <= 0 && this.transitionTimer >= this.transitionDuration) {
            if (this.looping) {
               this.timer = this.length;
            } else {
               this.stop();
            }
         }

         if (this.transitionTimer < this.transitionDuration) {
            this.transitionTimer++;
         }
      }
   }

   @Override
   public void captureSnapshot(Map<String, TransformData> snapshot) {
      this.lastSnapshot.clear();
      this.lastSnapshot.putAll(snapshot);
   }

   @Override
   public Map<String, TransformData> getSnapshot() {
      return this.lastSnapshot;
   }

   @Override
   public int getTransitionTimer() {
      return this.transitionTimer;
   }

   @Override
   public int getTransitionDuration() {
      return this.transitionDuration;
   }

   @Override
   public void saveNBT(CompoundTag tag) {
      if (this.currentAnim != null) {
         tag.putString("animID", this.currentAnim.toString());
      }

      tag.putInt("timer", this.timer);
      tag.putInt("length", this.length);
      tag.putFloat("forcedYaw", this.forcedYaw);
      tag.putBoolean("lockHead", this.lockHead);
   }

   @Override
   public void loadNBT(CompoundTag tag) {
      if (tag.contains("animID")) {
         this.currentAnim = ResourceLocation.parse(tag.getString("animID"));
      }

      this.timer = tag.getInt("timer");
      this.length = tag.getInt("length");
      this.forcedYaw = tag.getFloat("forcedYaw");
      this.lockHead = tag.getBoolean("lockHead");
   }

   @Override
   public void updateServerAnimationState(ResourceLocation animId, float currentTime) {
      this.lastServerAnimID = animId;
      this.lastServerAnimTime = currentTime;
   }

   @Override
   public ResourceLocation getLastAnimationID() {
      return this.lastServerAnimID;
   }

   @Override
   public float getLastAnimationTime() {
      return this.lastServerAnimTime;
   }
}
