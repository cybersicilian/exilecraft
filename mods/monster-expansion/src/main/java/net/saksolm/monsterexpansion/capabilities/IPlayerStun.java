package net.saksolm.monsterexpansion.capabilities;

import net.minecraft.nbt.CompoundTag;

public interface IPlayerStun {
   int getStunValue();

   void setStunValue(int var1);

   void addStun(int var1);

   void tick();

   void copyFrom(IPlayerStun var1);
}
