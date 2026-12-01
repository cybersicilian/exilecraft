package net.saksolm.monsterexpansion.capabilities;

import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public interface IMonsterWeapon {
   DamageTypes.WeaponType getWeaponType(ItemStack var1);

   DamageTypes.ElementType getElementType(ItemStack var1);

   float getElementalDamage(ItemStack var1);
}
