package net.saksolm.monsterexpansion.network;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
   private static final String PROTOCOL_VERSION = "1.0";
   public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
      new ResourceLocation("monsterexpansion", "main"), () -> "1.0", "1.0"::equals, "1.0"::equals
   );
   private static int id = 0;

   public static <MSG> void sendToClientsTracking(MSG message, Entity entity) {
      CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
   }

   public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
      CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
   }

   public static <MSG> void sendToServer(MSG message) {
      CHANNEL.sendToServer(message);
   }

   public static void register() {
      CHANNEL.registerMessage(
         id++,
         ScreenShakePacket.class,
         ScreenShakePacket::encode,
         ScreenShakePacket::decode,
         ScreenShakePacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ShockwaveEffectPacket.class,
         ShockwaveEffectPacket::encode,
         ShockwaveEffectPacket::decode,
         ShockwaveEffectPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         GenericParticlePacket.class,
         GenericParticlePacket::encode,
         GenericParticlePacket::decode,
         GenericParticlePacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         RiderInputPacket.class,
         RiderInputPacket::encode,
         RiderInputPacket::decode,
         RiderInputPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         AttackPartPacket.class,
         AttackPartPacket::encode,
         AttackPartPacket::decode,
         AttackPartPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++, SoundPacket.class, SoundPacket::encode, SoundPacket::decode, SoundPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         FlashbangSequencePacket.class,
         FlashbangSequencePacket::encode,
         FlashbangSequencePacket::decode,
         FlashbangSequencePacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ParticleImpactPacket.class,
         ParticleImpactPacket::toBytes,
         ParticleImpactPacket::new,
         ParticleImpactPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++, StunFlagPacket.class, StunFlagPacket::toBytes, StunFlagPacket::new, StunFlagPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(id++, RollPacket.class, RollPacket::toBytes, RollPacket::new, RollPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
      CHANNEL.registerMessage(
         id++,
         ClientboundPlayAnimationPacket.class,
         ClientboundPlayAnimationPacket::toBytes,
         ClientboundPlayAnimationPacket::new,
         ClientboundPlayAnimationPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ClientboundAnimationSpeedPacket.class,
         ClientboundAnimationSpeedPacket::toBytes,
         ClientboundAnimationSpeedPacket::new,
         ClientboundAnimationSpeedPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         WeaponActionPacket.class,
         WeaponActionPacket::encode,
         WeaponActionPacket::decode,
         WeaponActionPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         WeaponStateSyncPacket.class,
         WeaponStateSyncPacket::encode,
         WeaponStateSyncPacket::decode,
         WeaponStateSyncPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixMountStatePacket.class,
         ArborixMountStatePacket::encode,
         ArborixMountStatePacket::decode,
         ArborixMountStatePacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixMovementInputPacket.class,
         ArborixMovementInputPacket::encode,
         ArborixMovementInputPacket::decode,
         ArborixMovementInputPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixAutoPilotPacket.class,
         ArborixAutoPilotPacket::encode,
         ArborixAutoPilotPacket::decode,
         ArborixAutoPilotPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixGlidePacket.class,
         ArborixGlidePacket::encode,
         ArborixGlidePacket::decode,
         ArborixGlidePacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundLeapPacket.class,
         ServerboundLeapPacket::toBytes,
         ServerboundLeapPacket::new,
         ServerboundLeapPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundClimbPacket.class,
         ServerboundClimbPacket::toBytes,
         ServerboundClimbPacket::new,
         ServerboundClimbPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundClimbSyncPacket.class,
         ServerboundClimbSyncPacket::toBytes,
         ServerboundClimbSyncPacket::new,
         ServerboundClimbSyncPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundPivotPacket.class,
         ServerboundPivotPacket::toBytes,
         ServerboundPivotPacket::new,
         ServerboundPivotPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundLedgeCrestPacket.class,
         ServerboundLedgeCrestPacket::toBytes,
         ServerboundLedgeCrestPacket::new,
         ServerboundLedgeCrestPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixCallPacket.class,
         ArborixCallPacket::toBytes,
         ArborixCallPacket::new,
         ArborixCallPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundDolphinLeapPacket.class,
         ServerboundDolphinLeapPacket::toBytes,
         ServerboundDolphinLeapPacket::new,
         ServerboundDolphinLeapPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixInstantActionPacket.class,
         ArborixInstantActionPacket::encode,
         ArborixInstantActionPacket::decode,
         ArborixInstantActionPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ArborixOneShotAnimationPacket.class,
         ArborixOneShotAnimationPacket::toBytes,
         ArborixOneShotAnimationPacket::new,
         ArborixOneShotAnimationPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         DamageIndicatorPacket.class,
         DamageIndicatorPacket::encode,
         DamageIndicatorPacket::decode,
         DamageIndicatorPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++, KillSyncPacket.class, KillSyncPacket::encode, KillSyncPacket::decode, KillSyncPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++, QuestSyncPacket.class, QuestSyncPacket::encode, QuestSyncPacket::decode, QuestSyncPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ServerboundStartQuestPacket.class,
         ServerboundStartQuestPacket::encode,
         ServerboundStartQuestPacket::decode,
         ServerboundStartQuestPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_SERVER)
      );
      CHANNEL.registerMessage(
         id++,
         ClientboundQuestDataPacket.class,
         ClientboundQuestDataPacket::encode,
         ClientboundQuestDataPacket::decode,
         ClientboundQuestDataPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ClientboundQuestRegistryPacket.class,
         ClientboundQuestRegistryPacket::encode,
         ClientboundQuestRegistryPacket::decode,
         ClientboundQuestRegistryPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
      CHANNEL.registerMessage(
         id++,
         ClientboundMonsterologyPacket.class,
         ClientboundMonsterologyPacket::encode,
         ClientboundMonsterologyPacket::decode,
         ClientboundMonsterologyPacket::handle,
         Optional.of(NetworkDirection.PLAY_TO_CLIENT)
      );
   }
}
