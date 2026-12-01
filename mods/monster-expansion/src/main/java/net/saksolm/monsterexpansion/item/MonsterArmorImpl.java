package net.saksolm.monsterexpansion.item;

import java.util.EnumMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.saksolm.monsterexpansion.capabilities.IMonsterArmor;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public class MonsterArmorImpl implements IMonsterArmor {
   private final Map<DamageTypes.ElementType, Integer> resistances = new EnumMap<>(DamageTypes.ElementType.class);

   @Override
   public int getResistance(DamageTypes.ElementType type) {
      return this.resistances.getOrDefault(type, 0);
   }

   @Override
   public void setResistance(DamageTypes.ElementType type, int value) {
      this.resistances.put(type, value);
   }

   @Override
   public Map<DamageTypes.ElementType, Integer> getAllResistances() {
      return this.resistances;
   }

   public CompoundTag serializeNBT() {
      CompoundTag tag = new CompoundTag();

      for (Entry<DamageTypes.ElementType, Integer> entry : this.resistances.entrySet()) {
         tag.putInt(entry.getKey().name(), entry.getValue());
      }

      return tag;
   }

   public void deserializeNBT(CompoundTag nbt) {
      for (DamageTypes.ElementType type : DamageTypes.ElementType.values()) {
         if (nbt.contains(type.name())) {
            this.resistances.put(type, nbt.getInt(type.name()));
         }
      }
   }
}
