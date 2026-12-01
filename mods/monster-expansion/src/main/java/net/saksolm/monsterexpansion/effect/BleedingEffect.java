package net.saksolm.monsterexpansion.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public class BleedingEffect extends MobEffect {
   public BleedingEffect(MobEffectCategory category, int color) {
      super(category, color);
   }

   public boolean applyEffectTick(LivingEntity entity, int amplifier) {
      if (!entity.level().isClientSide()) {
         int tickDelay = 40 >> amplifier;
         if (tickDelay > 0 && entity.tickCount % tickDelay == 0) {
            entity.hurt(entity.damageSources().generic(), 1.0F);
         }
      }

      super.applyEffectTick(entity, amplifier);

      return true;
   }

   public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
      return true;
   }
}
