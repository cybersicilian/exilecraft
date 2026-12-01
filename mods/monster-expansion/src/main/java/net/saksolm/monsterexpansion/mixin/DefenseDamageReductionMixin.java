package net.saksolm.monsterexpansion.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.item.armor.DefenseReduction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({LivingEntity.class})
public abstract class DefenseDamageReductionMixin {
   @Redirect(
      method = {"actuallyHurt"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"
      )
   )
   private void monsterexpansion$redirectSetHealth(LivingEntity self, float newHealth) {
      float current = self.getHealth();
      float rawDelta = current - newHealth;
      float reducedDelta = DefenseReduction.apply(self, rawDelta);
      self.setHealth(current - reducedDelta);
   }
}
