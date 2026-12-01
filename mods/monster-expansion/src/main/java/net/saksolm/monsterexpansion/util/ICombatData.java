package net.saksolm.monsterexpansion.util;

import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public interface ICombatData {
   boolean hasCombatData();

   DamageTypes.WeaponType getWeaponType();

   DamageTypes.ElementType getElementType();

   float getElementalDamage();

   void setWeaponType(DamageTypes.WeaponType var1);

   void setElementType(DamageTypes.ElementType var1);

   void setElementalDamage(float var1);

   default void setCombatData(DamageTypes.WeaponType weaponType, DamageTypes.ElementType elementType, float elementalDamage) {
      this.setWeaponType(weaponType);
      this.setElementType(elementType);
      this.setElementalDamage(elementalDamage);
   }
}
