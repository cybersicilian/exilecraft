package net.saksolm.monsterexpansion.capabilities;

import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

public interface IWeaponActionState extends INBTSerializable<CompoundTag> {
   String getCurrentAction();

   void setCurrentAction(String var1);

   String getLastAction();

   void setLastAction(String var1);

   long getActionStartTick();

   void setActionStartTick(long var1);

   int getComboStage();

   void setComboStage(int var1);

   long getLastActionCompleteTick();

   void setLastActionCompleteTick(long var1);

   boolean canAct();

   void setCanAct(boolean var1);

   CompoundTag getCustomData();

   void setCustomData(CompoundTag var1);

   void reset();

   void copyFrom(IWeaponActionState var1);

   void syncToClient();

   void syncCustomDataToClient();
}
