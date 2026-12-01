package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class RoarStunEffectCommonEvents {
   @SubscribeEvent
   public static void onAttack(AttackEntityEvent event) {
      if (event.getEntity().hasEffect(ModEffects.DISCOMBOBULATED)) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onInteract(RightClickItem event) {
      if (event.getEntity().hasEffect(ModEffects.DISCOMBOBULATED)) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onBlockInteract(RightClickBlock event) {
      if (event.getEntity().hasEffect(ModEffects.DISCOMBOBULATED)) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onBlockPlace(RightClickBlock event) {
      if (event.getEntity().hasEffect(ModEffects.DISCOMBOBULATED)) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onLivingJump(LivingJumpEvent event) {
      if (event.getEntity() instanceof Player player && player.hasEffect(ModEffects.DISCOMBOBULATED)) {
         player.setDeltaMovement(player.getDeltaMovement().multiply(1.0, 0.0, 1.0));
      }
   }
}
