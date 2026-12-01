package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.InputEvent.MouseButton.Pre;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.StunFlagPacket;

public class StunnedEffectEvents {
   @EventBusSubscriber(
      modid = "monsterexpansion"
   )
   public static class CommonEvents {
      @SubscribeEvent(
         priority = EventPriority.HIGHEST
      )
      public static void onLivingJump(LivingJumpEvent event) {
         if (event.getEntity().hasEffect((MobEffect)ModEffects.STUNNED.get())) {
            event.getEntity().setDeltaMovement(event.getEntity().getDeltaMovement().x, 0.0, event.getEntity().getDeltaMovement().z);
         }
      }

      @SubscribeEvent(
         priority = EventPriority.HIGHEST
      )
      public static void onLeftClick(LeftClickBlock event) {
         if (event.getEntity().hasEffect((MobEffect)ModEffects.STUNNED.get())) {
            event.setCanceled(true);
         }
      }

      @SubscribeEvent(
         priority = EventPriority.HIGHEST
      )
      public static void onAttackEntity(AttackEntityEvent event) {
         if (event.getEntity().hasEffect((MobEffect)ModEffects.STUNNED.get())) {
            event.setCanceled(true);
         }
      }

      @SubscribeEvent(
         priority = EventPriority.HIGHEST
      )
      public static void onRightClick(RightClickItem event) {
         if (event.getEntity().hasEffect((MobEffect)ModEffects.STUNNED.get())) {
            event.setCanceled(true);
         }
      }

      @SubscribeEvent(
         priority = EventPriority.HIGHEST
      )
      public static void onRightClickBlock(RightClickBlock event) {
         if (event.getEntity().hasEffect((MobEffect)ModEffects.STUNNED.get())) {
            event.setCanceled(true);
         }
      }

      @SubscribeEvent
      public static void onPlayerTakeDamage(LivingDamageEvent event) {
         if (event.getEntity() instanceof Player player && player.hasEffect((MobEffect)ModEffects.STUNNED.get())) {
            DamageSource source = event.getSource();
            if (source.is(DamageTypes.FALL)) {
               return;
            }

            if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.WITHER) || source.is(DamageTypes.DROWN)) {
               return;
            }

            player.removeEffect((MobEffect)ModEffects.STUNNED.get());
            player.getCapability(ModCapabilities.PLAYER_STUN).ifPresent(stun -> stun.setStunValue(0));
            player.getPersistentData().putBoolean("StunParticlesActive", false);
            if (!player.level().isClientSide()) {
               ModNetwork.sendToClientsTracking(new StunFlagPacket(player.getId(), false), player);
               ModNetwork.sendToPlayer(new StunFlagPacket(player.getId(), false), (ServerPlayer)player);
            }
         }
      }

      @EventBusSubscriber(
         modid = "monsterexpansion",
         value = {Dist.CLIENT}
      )
      public static class ClientEvents {
         @SubscribeEvent
         public static void onInputUpdate(MovementInputUpdateEvent event) {
            if (event.getEntity().hasEffect((MobEffect)ModEffects.STUNNED.get())) {
               event.getInput().forwardImpulse = 0.0F;
               event.getInput().leftImpulse = 0.0F;
               event.getInput().jumping = false;
               event.getInput().shiftKeyDown = false;
            }
         }

         @SubscribeEvent
         public static void onMouseClick(Pre event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null) {
               if (event.getAction() != 0) {
                  if (mc.player != null && mc.player.hasEffect((MobEffect)ModEffects.STUNNED.get())) {
                     event.setCanceled(true);
                  }
               }
            }
         }
      }
   }
}
