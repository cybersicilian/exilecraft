package net.saksolm.monsterexpansion.item;

import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.capabilities.IMonsterWeapon;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public class MonsterWeaponImpl implements IMonsterWeapon {
   private final DamageTypes.WeaponType weaponType;
   private final DamageTypes.ElementType elementType;
   private final float elementalDamage;

   public MonsterWeaponImpl(DamageTypes.WeaponType weaponType, DamageTypes.ElementType elementType, float elementalDamage) {
      this.weaponType = weaponType;
      this.elementType = elementType;
      this.elementalDamage = elementalDamage;
   }

   @Override
   public DamageTypes.WeaponType getWeaponType(ItemStack stack) {
      return this.weaponType;
   }

   @Override
   public DamageTypes.ElementType getElementType(ItemStack stack) {
      return this.elementType;
   }

   @Override
   public float getElementalDamage(ItemStack stack) {
      return this.elementalDamage;
   }
}
