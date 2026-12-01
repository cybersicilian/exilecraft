package net.saksolm.monsterexpansion.event;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.config.RollConfig;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.input.KeyInit;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.RollPacket;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT}
)
public class RollEventsClient {
   @SubscribeEvent
   public static void onInputUpdate(MovementInputUpdateEvent event) {
      if (event.getEntity() instanceof LocalPlayer player) {
         Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(cap -> {
            if (cap.isRolling()) {
               event.getInput().forwardImpulse = 0.0F;
               event.getInput().leftImpulse = 0.0F;
               event.getInput().jumping = false;
               event.getInput().shiftKeyDown = false;
            }
         });
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      if (true) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null) {
            while (KeyInit.ROLL_KEY.consumeClick()) {
               if (player.onGround() && !player.hasEffect(ModEffects.DISCOMBOBULATED) && !player.hasEffect(ModEffects.STUNNED)) {
                  Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
                     if (rollCap.getCooldown() <= 0 && !rollCap.isRolling()) {
                        float forward = 0.0F;
                        float strafe = 0.0F;
                        if (mc.options.keyUp.isDown()) {
                           forward++;
                        }

                        if (mc.options.keyDown.isDown()) {
                           forward--;
                        }

                        if (mc.options.keyLeft.isDown()) {
                           strafe++;
                        }

                        if (mc.options.keyRight.isDown()) {
                           strafe--;
                        }

                        ModNetwork.sendToServer(new RollPacket(strafe, forward));
                     }
                  });
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post event) {
      if (event.getEntity().level().isClientSide) {
         Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.ROLL_DATA)).ifPresent(rollCap -> {
            rollCap.decreaseCooldown();
            Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(animCap -> {
               if (animCap.isPlaying() && animCap.getAnimationID() != null && animCap.getAnimationID().equals(RollPacket.ROLL_ANIM) && !rollCap.isRolling()) {
                  rollCap.setRolling(true);
                  rollCap.setTimer(animCap.getTimer());
                  rollCap.setRollYaw(animCap.getForcedYaw());
               }
            });
            if (rollCap.isRolling()) {
               rollCap.decreaseTimer();
               int timer = rollCap.getTimer();
               if (timer > 15) {
                  float lockedYaw = rollCap.getRollYaw();
                  Vec3 dir = Vec3.directionFromRotation(0.0F, lockedYaw).scale(RollConfig.rollSpeed).scale(0.65F);
                  double yVel = event.getEntity().getDeltaMovement().y;
                  event.getEntity().setDeltaMovement(dir.x * 0.7F, yVel, dir.z * 0.7F);
               } else if (event.getEntity().onGround()) {
                  event.getEntity().setDeltaMovement(event.getEntity().getDeltaMovement().multiply(0.8, 1.0, 0.8));
               }

               if (!event.getEntity().isLocalPlayer()) {
                  float lockedYaw = rollCap.getRollYaw();
                  event.getEntity().setYBodyRot(lockedYaw);
                  event.getEntity().setYHeadRot(lockedYaw);
                  event.getEntity().walkAnimation.setSpeed(0.0F);
               }
            }
         });
      }
   }

   @SubscribeEvent
   public static void onInteractionInput(InteractionKeyMappingTriggered event) {
      if (event.isAttack() || event.isUseItem()) {
         LocalPlayer player = Minecraft.getInstance().player;
         if (player != null) {
            Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(cap -> {
               if (cap.isRolling()) {
                  event.setCanceled(true);
                  event.setSwingHand(false);
               }
            });
         }
      }
   }

   @EventBusSubscriber(
      modid = "monsterexpansion",
      value = {Dist.CLIENT},
      bus = Bus.MOD
   )
   public static class ClientModBusEvents {
      @SubscribeEvent
      public static void registerKeys(RegisterKeyMappingsEvent event) {
         event.register(KeyInit.ROLL_KEY);
         event.register(KeyInit.WEAPON_ACTION_KEY);
         event.register(KeyInit.ARBORIX_CALL_KEY);
         event.register(KeyInit.ARBORIX_JUMP_KEY);
      }
   }
}
