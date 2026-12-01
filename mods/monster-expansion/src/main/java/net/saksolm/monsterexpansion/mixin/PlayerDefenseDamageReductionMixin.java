package net.saksolm.monsterexpansion.mixin;

import net.minecraft.world.entity.player.Player;
import net.saksolm.monsterexpansion.item.armor.DefenseReduction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({Player.class})
public abstract class PlayerDefenseDamageReductionMixin {
   @Redirect(
      method = {"actuallyHurt"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"
      )
   )
   private void monsterexpansion$redirectSetHealth(Player self, float newHealth) {
      float current = self.getHealth();
      float rawDelta = current - newHealth;
      float reducedDelta = DefenseReduction.apply(self, rawDelta);
      self.setHealth(current - reducedDelta);
   }
}
