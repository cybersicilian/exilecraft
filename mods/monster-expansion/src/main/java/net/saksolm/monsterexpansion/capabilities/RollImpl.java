package net.saksolm.monsterexpansion.capabilities;

import net.minecraft.nbt.CompoundTag;

public class RollImpl implements IRoll {
   private boolean isRolling = false;
   private int timer = 0;
   private int cooldown = 0;
   private float rollYaw = 0.0F;

   @Override
   public boolean isRolling() {
      return this.isRolling;
   }

   @Override
   public void setRolling(boolean rolling) {
      this.isRolling = rolling;
   }

   @Override
   public int getTimer() {
      return this.timer;
   }

   @Override
   public void setTimer(int timer) {
      this.timer = timer;
   }

   @Override
   public void decreaseTimer() {
      if (this.timer > 0) {
         this.timer--;
      }

      if (this.timer == 0) {
         this.isRolling = false;
      }
   }

   @Override
   public int getCooldown() {
      return this.cooldown;
   }

   @Override
   public void setCooldown(int cooldown) {
      this.cooldown = cooldown;
   }

   @Override
   public void decreaseCooldown() {
      if (this.cooldown > 0) {
         this.cooldown--;
      }
   }

   @Override
   public float getRollYaw() {
      return this.rollYaw;
   }

   @Override
   public void setRollYaw(float yaw) {
      this.rollYaw = yaw;
   }

   public void saveNBT(CompoundTag tag) {
      tag.putInt("rollCooldown", this.cooldown);
      tag.putFloat("rollYaw", this.rollYaw);
   }

   public void loadNBT(CompoundTag tag) {
      this.cooldown = tag.getInt("rollCooldown");
      this.rollYaw = tag.getFloat("rollYaw");
   }
}
