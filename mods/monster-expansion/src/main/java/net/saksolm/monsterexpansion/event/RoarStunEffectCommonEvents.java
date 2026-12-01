package net.saksolm.monsterexpansion.event;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.effect.ModEffects;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class RoarStunEffectCommonEvents {
   @SubscribeEvent
   public static void onAttack(AttackEntityEvent event) {
      if (event.getEntity().hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onInteract(RightClickItem event) {
      if (event.getEntity().hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onBlockInteract(RightClickBlock event) {
      if (event.getEntity().hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onBlockPlace(RightClickBlock event) {
      if (event.getEntity().hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onLivingJump(LivingJumpEvent event) {
      if (event.getEntity() instanceof Player player && player.hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
         player.setDeltaMovement(player.getDeltaMovement().multiply(1.0, 0.0, 1.0));
      }
   }
}
