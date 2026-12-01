package net.saksolm.monsterexpansion.capabilities;

import java.util.Map;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public interface IMonsterArmor {
   int getResistance(DamageTypes.ElementType var1);

   void setResistance(DamageTypes.ElementType var1, int var2);

   Map<DamageTypes.ElementType, Integer> getAllResistances();
}
