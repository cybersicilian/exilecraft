package net.saksolm.monsterexpansion.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.util.ICombatData;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
)
public class MonsterElementalAttackEvents {
   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onLivingAttack(LivingAttackEvent event) {
      DamageSource source = event.getSource();
      ICombatData combatData = (ICombatData)source;
      if (!combatData.hasCombatData()) {
         if (source.getEntity() instanceof LivingEntity attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            weapon.getCapability(ModCapabilities.WEAPON_DATA)
               .ifPresent(cap -> combatData.setCombatData(cap.getWeaponType(weapon), cap.getElementType(weapon), cap.getElementalDamage(weapon)));
         }
      }
   }

   @SubscribeEvent
   public static void onLivingHurt(LivingHurtEvent event) {
      ICombatData combatData = (ICombatData)event.getSource();
      DamageTypes.ElementType incomingElement = combatData.getElementType();
      if (incomingElement != DamageTypes.ElementType.NONE) {
         LivingEntity defender = event.getEntity();
         int totalResistance = 0;

         for (ItemStack stack : defender.getArmorSlots()) {
            totalResistance += stack.getCapability(ModCapabilities.ARMOR_DATA).map(cap -> cap.getResistance(incomingElement)).orElse(0);
         }

         if (totalResistance != 0) {
            float originalDamage = event.getAmount();
            float multiplier = 1.0F - (float)totalResistance / 100.0F;
            multiplier = Math.max(0.1F, multiplier);
            float newDamage = originalDamage * multiplier;
            event.setAmount(newDamage);
         }

         if (totalResistance >= 20) {
            if (incomingElement == DamageTypes.ElementType.ICE) {
               if (defender.hasEffect((MobEffect)ModEffects.FROSTVEIN.get())) {
                  defender.removeEffect((MobEffect)ModEffects.FROSTVEIN.get());
               }

               if (defender.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                  defender.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
               }
            }

            if (incomingElement == DamageTypes.ElementType.FIRE && defender.hasEffect((MobEffect)ModEffects.FLAREVEIN.get())) {
               defender.removeEffect((MobEffect)ModEffects.FLAREVEIN.get());
            }
         }
      }
   }
}
