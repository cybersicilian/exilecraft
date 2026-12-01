package net.saksolm.monsterexpansion.entity.custom;

import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;

public interface IBehavioralEntity<T extends Enum<T>> {
   T getCurrentAbility();

   void setCurrentAbility(T var1);

   T getNoneAbility();

   @Nullable
   LivingEntity getTarget();

   default boolean isAttacking() {
      return this.getCurrentAbility() != this.getNoneAbility();
   }
}
