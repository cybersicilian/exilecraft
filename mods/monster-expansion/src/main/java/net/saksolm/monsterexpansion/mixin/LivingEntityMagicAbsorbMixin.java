package net.saksolm.monsterexpansion.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.util.DefenseArmorContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class})
public abstract class LivingEntityMagicAbsorbMixin {
   @Inject(
      method = {"getDamageAfterMagicAbsorb"},
      at = {@At("HEAD")}
   )
   private void monsterexpansion$setDefender(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
      DefenseArmorContext.set((LivingEntity)(Object)this);
   }

   @Inject(
      method = {"getDamageAfterMagicAbsorb"},
      at = {@At("RETURN")}
   )
   private void monsterexpansion$clearDefender(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
      DefenseArmorContext.clear();
   }
}
