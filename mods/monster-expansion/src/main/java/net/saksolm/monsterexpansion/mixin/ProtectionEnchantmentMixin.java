package net.saksolm.monsterexpansion.mixin;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.util.DefenseArmorContext;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Port of upstream's ProtectionEnchantment cap. 1.21 enchantments are data-driven, so instead of capping
 * ProtectionEnchantment.getDamageProtection for Type.ALL, this caps the level passed to
 * {@code minecraft:protection}'s damage_protection effect at 1 when a large monster is the attacker or the defender
 * wears defense armour. With vanilla's data (1 protection point per level) that is the same result.
 */
@Mixin({Enchantment.class})
public abstract class ProtectionEnchantmentMixin {
   @Unique
   private static final int PROTECTION_CAP = 1;

   @Inject(
      method = {
         "modifyDamageProtection(Lnet/minecraft/server/level/ServerLevel;ILnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lorg/apache/commons/lang3/mutable/MutableFloat;)V"
      },
      at = {@At("HEAD")},
      cancellable = true
   )
   private void monsterexpansion$capProtectionForLargeMonsters(
      ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, DamageSource source, MutableFloat protection, CallbackInfo ci
   ) {
      if (enchantmentLevel <= PROTECTION_CAP) {
         return;
      }
      boolean largeMonsterAttacker = source.getEntity() instanceof AbstractLargeMonster;
      if (!largeMonsterAttacker && !DefenseArmorContext.currentDefenderUsesDefenseArmor()) {
         return;
      }
      Enchantment self = (Enchantment)(Object)this;
      boolean isProtection = level.registryAccess()
         .registryOrThrow(Registries.ENCHANTMENT)
         .getResourceKey(self)
         .filter(Enchantments.PROTECTION::equals)
         .isPresent();
      if (isProtection) {
         self.modifyDamageProtection(level, PROTECTION_CAP, stack, entity, source, protection);
         ci.cancel();
      }
   }
}
