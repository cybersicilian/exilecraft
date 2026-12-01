package net.saksolm.monsterexpansion.capabilities;

import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.util.INBTSerializable;

public interface IPlayerStun extends INBTSerializable<CompoundTag> {
   int getStunValue();

   void setStunValue(int var1);

   void addStun(int var1);

   void tick();

   void copyFrom(IPlayerStun var1);
}
