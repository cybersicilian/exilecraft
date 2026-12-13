package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn;
import net.neoforged.neoforge.client.event.InputEvent.MouseButton.Pre;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.ModTags;
import net.saksolm.monsterexpansion.client.ClientQuestState;
import net.saksolm.monsterexpansion.client.RoarShakeHandler;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.input.KeyInit;
import net.saksolm.monsterexpansion.network.ArborixAutoPilotPacket;
import net.saksolm.monsterexpansion.network.ArborixGlidePacket;
import net.saksolm.monsterexpansion.network.ArborixInstantActionPacket;
import net.saksolm.monsterexpansion.network.ArborixMountStatePacket;
import net.saksolm.monsterexpansion.network.ArborixMovementInputPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.RiderInputPacket;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT},
   bus = Bus.GAME
)
public class ForgeClientEvents {
   private static boolean wasSpacePressed = false;
   private static boolean wasCtrlPressed = false;
   private static boolean wasXPressed = false;
   private static boolean hadMovementInput = false;
   private static int spaceHoldTicks = 0;
   private static int ctrlHoldTicks = 0;
   private static boolean instantActionTriggered = false;
   private static final int HOLD_THRESHOLD = 10;

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      if (true) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.player.getVehicle() instanceof SkrytheEntity) {
            boolean jumping = mc.options.keyJump.isDown();
            boolean descending = mc.options.keySprint.isDown();
            ModNetwork.sendToServer(new RiderInputPacket(jumping, descending));
         }

         if (mc.player != null && mc.player.getVehicle() instanceof ArborixEntity arborix) {
            boolean spacePressed = mc.options.keyJump.isDown();
            boolean ctrlPressed = mc.options.keySprint.isDown();
            boolean forward = mc.options.keyUp.isDown();
            boolean backward = mc.options.keyDown.isDown();
            boolean left = mc.options.keyLeft.isDown();
            boolean right = mc.options.keyRight.isDown();
            boolean hasMovementInput = forward || backward || left || right;
            if (hasMovementInput && !hadMovementInput) {
               ModNetwork.sendToServer(new ArborixMovementInputPacket(true));
            }

            hadMovementInput = hasMovementInput;
            if (spacePressed) {
               spaceHoldTicks++;
               if (spaceHoldTicks == 10 && !arborix.isPivoting() && !arborix.isInstantStarting() && !arborix.isInstantStopping() && arborix.getMountState() < 2
                  )
                {
                  ModNetwork.sendToServer(new ArborixInstantActionPacket(true));
               }
            } else {
               if (spaceHoldTicks > 0 && spaceHoldTicks < 10 && !arborix.isPivoting() && !arborix.isInstantStarting() && !arborix.isInstantStopping()) {
                  ModNetwork.sendToServer(new ArborixMountStatePacket(true));
               }

               spaceHoldTicks = 0;
            }

            if (ctrlPressed) {
               ctrlHoldTicks++;
               if (ctrlHoldTicks == 10 && !arborix.isPivoting() && !arborix.isInstantStarting() && !arborix.isInstantStopping() && arborix.getMountState() > 0) {
                  ModNetwork.sendToServer(new ArborixInstantActionPacket(false));
               }
            } else {
               if (ctrlHoldTicks > 0 && ctrlHoldTicks < 10 && !arborix.isPivoting() && !arborix.isInstantStarting() && !arborix.isInstantStopping()) {
                  ModNetwork.sendToServer(new ArborixMountStatePacket(false));
               }

               ctrlHoldTicks = 0;
            }

            if (!spacePressed && !ctrlPressed) {
               instantActionTriggered = false;
            }

            boolean xPressed = KeyInit.ARBORIX_JUMP_KEY.isDown();
            if (xPressed && !wasXPressed) {
               boolean wasClimbing = arborix.isClimbing();
               arborix.handleGlideInput();
               ModNetwork.sendToServer(new ArborixGlidePacket(wasClimbing));
            }

            wasSpacePressed = spacePressed;
            wasCtrlPressed = ctrlPressed;
            wasXPressed = xPressed;
         } else {
            wasSpacePressed = false;
            wasCtrlPressed = false;
            wasXPressed = false;
            hadMovementInput = false;
            spaceHoldTicks = 0;
            ctrlHoldTicks = 0;
            instantActionTriggered = false;
         }
      }
   }

   @SubscribeEvent
   public static void onCameraSetup(ComputeCameraAngles event) {
      RoarShakeHandler.onRenderCamera(event);
   }

   @SubscribeEvent
   public static void onClientTickShake(ClientTickEvent.Post event) {
      RoarShakeHandler.onClientTick(event);
   }

   @SubscribeEvent
   public static void onClientTickQuest(ClientTickEvent.Post event) {
      if (true) {
         ClientQuestState.clientTick();
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedIn(LoggingIn event) {
      ClientQuestState.clear();
   }

   @SubscribeEvent
   public static void onMouseClick(Pre event) {
      Minecraft mc = Minecraft.getInstance();
      boolean isLeftClick = event.getButton() == 0;
      boolean isRightClick = event.getButton() == 1;
      if ((isLeftClick || isRightClick) && event.getAction() == 1) {
         if (mc.player != null && mc.player.getVehicle() instanceof ArborixEntity arborix) {
            if (mc.screen == null) {
               if (arborix.isAutoPilotActive()) {
                  if (isRightClick) {
                     ModNetwork.sendToServer(new ArborixAutoPilotPacket());
                  }

                  event.setCanceled(true);
               } else if (!isRightClick) {
                  Entity targetEntity = getTargetedEntity(mc.player, 200.0);
                  if (targetEntity != null && targetEntity != mc.player && targetEntity != arborix) {
                     ModNetwork.sendToServer(new ArborixAutoPilotPacket(targetEntity.getId()));
                     // The target takes a burst of strike sparks and the rider hears the lock: no action-bar line.
                     mc.particleEngine.createTrackingEmitter(targetEntity, net.minecraft.core.particles.ParticleTypes.CRIT);
                     mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 0.6F);
                     event.setCanceled(true);
                  } else {
                     BlockPos targetPos = performRaycast(mc.player, 200.0);
                     if (targetPos != null) {
                        ModNetwork.sendToServer(new ArborixAutoPilotPacket(targetPos));
                        event.setCanceled(true);
                     }
                  }
               } else {
                  ItemStack heldItem = mc.player.getMainHandItem();
                  UseAnim useAnim = heldItem.getUseAnimation();
                  boolean isConsumable = useAnim == UseAnim.EAT || useAnim == UseAnim.DRINK;
                  boolean isSafe = heldItem.is(ModTags.Items.SAFE_TO_USE_WHILE_RIDING) || heldItem.getItem() instanceof BlockItem || isConsumable;
                  if (!isSafe) {
                     event.setCanceled(true);
                  }
               }
            }
         }
      }
   }

   private static Entity getTargetedEntity(Entity player, double range) {
      Vec3 eyePos = player.getEyePosition(1.0F);
      Vec3 viewVec = player.getViewVector(1.0F);
      Vec3 maxVec = eyePos.add(viewVec.x * range, viewVec.y * range, viewVec.z * range);
      AABB searchBox = player.getBoundingBox().expandTowards(viewVec.scale(range)).inflate(1.0, 1.0, 1.0);
      EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eyePos, maxVec, searchBox, e -> !e.isSpectator() && e.isPickable(), range * range);
      return hit != null ? hit.getEntity() : null;
   }

   private static BlockPos performRaycast(Player player, double maxDistance) {
      Vec3 eyePos = player.getEyePosition(1.0F);
      Vec3 lookVec = player.getLookAngle();
      Vec3 endPos = eyePos.add(lookVec.scale(maxDistance));
      ClipContext clipContext = new ClipContext(eyePos, endPos, Block.COLLIDER, Fluid.NONE, player);
      BlockHitResult hitResult = player.level().clip(clipContext);
      return hitResult.getType() == Type.BLOCK ? hitResult.getBlockPos() : null;
   }
}
