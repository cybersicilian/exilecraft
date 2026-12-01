package net.saksolm.monsterexpansion.capabilities;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.util.INBTSerializable;

public interface IPlayerQuestData extends INBTSerializable<CompoundTag> {
   boolean hasCompleted(String var1);

   void markCompleted(String var1);

   Set<String> getCompletedIds();

   void copyFrom(IPlayerQuestData var1);
}
