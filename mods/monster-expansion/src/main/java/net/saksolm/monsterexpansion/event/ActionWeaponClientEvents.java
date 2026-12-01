package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.item.ActionWeaponItem;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class ActionWeaponClientEvents {
   @SubscribeEvent
   public static void onMovementInput(MovementInputUpdateEvent event) {
      Player player = event.getEntity();
      ItemStack main = player.getMainHandItem();
      if (main.getItem() instanceof ActionWeaponItem weapon) {
         player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
            if (weapon.shouldBlockMovement(state.getCurrentAction())) {
               event.getInput().forwardImpulse = 0.0F;
               event.getInput().leftImpulse = 0.0F;
               event.getInput().jumping = false;
               event.getInput().shiftKeyDown = false;
            }
         });
      }
   }

   @SubscribeEvent
   public static void onLivingJump(LivingJumpEvent event) {
      if (event.getEntity() instanceof Player player) {
         ItemStack main = player.getMainHandItem();
         if (main.getItem() instanceof ActionWeaponItem weapon) {
            player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
               if (weapon.shouldBlockMovement(state.getCurrentAction())) {
                  player.setDeltaMovement(player.getDeltaMovement().x, 0.0, player.getDeltaMovement().z);
               }
            });
         }
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         Player player = Minecraft.getInstance().player;
         if (player != null) {
            ItemStack main = player.getMainHandItem();
            if (main.getItem() instanceof ActionWeaponItem weapon) {
               player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
                  if (weapon.shouldBlockMovement(state.getCurrentAction()) && player.getAbilities().flying) {
                     player.getAbilities().flying = false;
                  }
               });
            }
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onLeftClickBlock(LeftClickBlock event) {
      Player player = event.getEntity();
      ItemStack main = player.getMainHandItem();
      if (main.getItem() instanceof ActionWeaponItem weapon) {
         player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
            if (weapon.shouldBlockInput(state.getCurrentAction())) {
               event.setCanceled(true);
            }
         });
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onRightClickBlock(RightClickBlock event) {
      Player player = event.getEntity();
      ItemStack main = player.getMainHandItem();
      if (main.getItem() instanceof ActionWeaponItem weapon) {
         player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
            if (weapon.shouldBlockMovement(state.getCurrentAction())) {
               event.setCanceled(true);
            }
         });
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onRightClickItem(RightClickItem event) {
      Player player = event.getEntity();
      ItemStack main = player.getMainHandItem();
      if (main.getItem() instanceof ActionWeaponItem weapon) {
         player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
            if (weapon.shouldBlockMovement(state.getCurrentAction())) {
               event.setCanceled(true);
            }
         });
      }
   }
}
