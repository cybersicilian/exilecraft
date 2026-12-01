package net.saksolm.monsterexpansion.api;

import java.util.Optional;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.client.TransformData;
import net.saksolm.monsterexpansion.network.ClientboundAnimationSpeedPacket;
import net.saksolm.monsterexpansion.network.ClientboundPlayAnimationPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.util.ServerAnimationSnapshot;

public class AnimationAPI {
   public static void play(Player player, ResourceLocation animation, int durationTicks, boolean lockHead, float forcedYaw) {
      playInternal(player, animation, durationTicks, lockHead, forcedYaw, 0, new HashSet<>(), false);
   }

   public static void playLooping(Player player, ResourceLocation animation, int durationTicks, boolean lockHead, float forcedYaw) {
      playInternal(player, animation, durationTicks, lockHead, forcedYaw, 0, new HashSet<>(), true);
   }

   public static void playPartial(Player player, ResourceLocation animation, int durationTicks, boolean lockHead, float forcedYaw, String... bonesToAnimate) {
      Set<String> mask = new HashSet<>(Arrays.asList(bonesToAnimate));
      playInternal(player, animation, durationTicks, lockHead, forcedYaw, 0, mask, false);
   }

   public static void transitionTo(Player player, ResourceLocation animation, int durationTicks, boolean lockHead, float forcedYaw, int transitionTicks) {
      playInternal(player, animation, durationTicks, lockHead, forcedYaw, transitionTicks, new HashSet<>(), false);
   }

   public static void transitionToLooping(Player player, ResourceLocation animation, int durationTicks, boolean lockHead, float forcedYaw, int transitionTicks) {
      playInternal(player, animation, durationTicks, lockHead, forcedYaw, transitionTicks, new HashSet<>(), true);
   }

   public static void transitionToPartial(
      Player player, ResourceLocation animation, int durationTicks, boolean lockHead, float forcedYaw, int transitionTicks, String... bonesToAnimate
   ) {
      Set<String> mask = new HashSet<>(Arrays.asList(bonesToAnimate));
      playInternal(player, animation, durationTicks, lockHead, forcedYaw, transitionTicks, mask, false);
   }

   private static void playInternal(
      Player player,
      ResourceLocation animation,
      int durationTicks,
      boolean lockHead,
      float forcedYaw,
      int transitionTicks,
      Set<String> boneMask,
      boolean looping
   ) {
      Map<String, TransformData> serverSnapshot = new HashMap<>();
      if (transitionTicks > 0 && !player.level().isClientSide) {
         Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> {
            ResourceLocation lastAnimId = cap.getLastAnimationID();
            float lastAnimTime = cap.getLastAnimationTime();
            if (lastAnimId != null) {
               serverSnapshot.putAll(ServerAnimationSnapshot.computeSnapshot(lastAnimId, lastAnimTime));
            }
         });
      }

      Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR))
         .ifPresent(cap -> cap.playAnimation(animation, durationTicks, lockHead, forcedYaw, transitionTicks, serverSnapshot, boneMask, looping));
      if (player instanceof ServerPlayer serverPlayer) {
         ClientboundPlayAnimationPacket packet = new ClientboundPlayAnimationPacket(
            player.getId(), animation, durationTicks, lockHead, forcedYaw, transitionTicks, boneMask, looping
         );
         ModNetwork.sendToClientsTracking(packet, serverPlayer);
         ModNetwork.sendToPlayer(packet, serverPlayer);
      }
   }

   public static void setSpeed(Player player, float speed) {
      Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> cap.setSpeed(speed));
      if (player instanceof ServerPlayer serverPlayer) {
         ClientboundAnimationSpeedPacket packet = new ClientboundAnimationSpeedPacket(player.getId(), speed);
         ModNetwork.sendToClientsTracking(packet, serverPlayer);
         ModNetwork.sendToPlayer(packet, serverPlayer);
      }
   }

   public static void stop(Player player) {
      Optional.ofNullable(player.getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> cap.stop());
      if (player instanceof ServerPlayer serverPlayer) {
         ClientboundPlayAnimationPacket packet = ClientboundPlayAnimationPacket.createStopPacket(player.getId());
         ModNetwork.sendToClientsTracking(packet, serverPlayer);
         ModNetwork.sendToPlayer(packet, serverPlayer);
      }
   }
}
