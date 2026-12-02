package net.saksolm.monsterexpansion.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.util.ICombatData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({DamageSource.class})
public class DamageSourceMixin implements ICombatData {
   @Unique
   private boolean monsterexpansion$hasData = false;
   @Unique
   private DamageTypes.WeaponType monsterexpansion$weaponType = DamageTypes.WeaponType.SLASHING;
   @Unique
   private DamageTypes.ElementType monsterexpansion$elementType = DamageTypes.ElementType.NONE;
   @Unique
   private float monsterexpansion$elementalDamage = 0.0F;

   @Override
   public boolean hasCombatData() {
      return this.monsterexpansion$hasData;
   }

   @Override
   public DamageTypes.WeaponType getWeaponType() {
      return this.monsterexpansion$weaponType;
   }

   @Override
   public DamageTypes.ElementType getElementType() {
      return this.monsterexpansion$elementType;
   }

   @Override
   public float getElementalDamage() {
      return this.monsterexpansion$elementalDamage;
   }

   @Override
   public void setWeaponType(DamageTypes.WeaponType type) {
      this.monsterexpansion$hasData = true;
      this.monsterexpansion$weaponType = type;
   }

   @Override
   public void setElementType(DamageTypes.ElementType type) {
      this.monsterexpansion$hasData = true;
      this.monsterexpansion$elementType = type;
   }

   @Override
   public void setElementalDamage(float damage) {
      this.monsterexpansion$hasData = true;
      this.monsterexpansion$elementalDamage = damage;
   }
}
