package net.saksolm.monsterexpansion.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import net.minecraft.world.item.enchantment.ProtectionEnchantment.Type;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.util.DefenseArmorContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ProtectionEnchantment.class})
public abstract class ProtectionEnchantmentMixin {
   @Final
   @Shadow
   public Type type;
   @Unique
   private static final int PROTECTION_CAP = 1;

   @Inject(
      method = {"getDamageProtection"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void monsterexpansion$capProtectionForLargeMonsters(int level, DamageSource source, CallbackInfoReturnable<Integer> cir) {
      if (this.type == Type.ALL) {
         boolean largeMonsterAttacker = source.getEntity() instanceof AbstractLargeMonster;
         boolean defenderUsesDefenseArmor = DefenseArmorContext.currentDefenderUsesDefenseArmor();
         if (largeMonsterAttacker || defenderUsesDefenseArmor) {
            cir.setReturnValue(Math.min(level, 1));
         }
      }
   }
}
