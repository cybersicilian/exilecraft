package net.saksolm.monsterexpansion.capabilities;

public interface IRoll {
   boolean isRolling();

   void setRolling(boolean var1);

   int getTimer();

   void setTimer(int var1);

   void decreaseTimer();

   int getCooldown();

   void setCooldown(int var1);

   void decreaseCooldown();

   float getRollYaw();

   void setRollYaw(float var1);
}
