package net.saksolm.monsterexpansion.capabilities;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

public class PlayerQuestDataImpl implements IPlayerQuestData {
   private final Set<String> completedIds = new HashSet<>();

   @Override
   public boolean hasCompleted(String questId) {
      return this.completedIds.contains(questId);
   }

   @Override
   public void markCompleted(String questId) {
      this.completedIds.add(questId);
   }

   @Override
   public Set<String> getCompletedIds() {
      return Collections.unmodifiableSet(this.completedIds);
   }

   @Override
   public void copyFrom(IPlayerQuestData source) {
      this.completedIds.clear();
      this.completedIds.addAll(source.getCompletedIds());
   }

   public CompoundTag serializeNBT() {
      CompoundTag tag = new CompoundTag();
      ListTag list = new ListTag();

      for (String id : this.completedIds) {
         list.add(StringTag.valueOf(id));
      }

      tag.put("completed", list);
      return tag;
   }

   public void deserializeNBT(CompoundTag nbt) {
      this.completedIds.clear();
      ListTag list = nbt.getList("completed", 8);

      for (int i = 0; i < list.size(); i++) {
         this.completedIds.add(list.getString(i));
      }
   }
}
