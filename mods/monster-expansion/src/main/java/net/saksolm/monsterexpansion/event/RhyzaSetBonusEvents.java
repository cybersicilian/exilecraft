package net.saksolm.monsterexpansion.event;

import net.saksolm.monsterexpansion.item.armor.MonsterArmorSets;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class RhyzaSetBonusEvents {
   @SubscribeEvent
   public static void onPlayerHurt(LivingIncomingDamageEvent event) {
      if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
         return;
      }

      if (isFullSetWorn(player)) {
         if (!player.hasEffect(ModEffects.CLOAKED) && !player.hasEffect(ModEffects.CLOAKED_COOLDOWN)) {
            float healthAfterDamage = player.getHealth() - event.getAmount();
            float healthThreshold = player.getMaxHealth() * 0.25F;
            if (healthAfterDamage <= healthThreshold) {
               player.addEffect(new MobEffectInstance(ModEffects.CLOAKED, 600, 0, false, false));
               player.addEffect(new MobEffectInstance(ModEffects.CLOAKED_COOLDOWN, 1800, 0, false, false));
            }
         }
      }
   }

   /** Every armour slot wears a piece of the set (its tag, so Exile Tinkers' prefab pieces count too, exilecraft #1470). */
   public static boolean isFullSetWorn(Player player) {
      return MonsterArmorSets.worn(player, MonsterArmorSets.RHYZA);
   }
}
