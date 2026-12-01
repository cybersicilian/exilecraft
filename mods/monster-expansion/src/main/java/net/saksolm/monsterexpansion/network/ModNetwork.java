package net.saksolm.monsterexpansion.network;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Upstream's SimpleChannel, as NeoForge payloads. Each packet keeps its upstream encoder, decoder and handler; its
 * payload id is {@code monsterexpansion:<snake_case name>}. Handlers run on the main thread (NeoForge's default).
 */
public class ModNetwork {
   private static final String PROTOCOL_VERSION = "1.0";
   private static final Map<Class<?>, CustomPacketPayload.Type<?>> TYPES = new HashMap<>();

   public static void sendToClientsTracking(CustomPacketPayload message, Entity entity) {
      PacketDistributor.sendToPlayersTrackingEntity(entity, message);
   }

   public static void sendToPlayer(CustomPacketPayload message, ServerPlayer player) {
      PacketDistributor.sendToPlayer(player, message);
   }

   public static void sendToServer(CustomPacketPayload message) {
      PacketDistributor.sendToServer(message);
   }

   public static CustomPacketPayload.Type<? extends CustomPacketPayload> typeOf(Class<?> packetClass) {
      CustomPacketPayload.Type<?> type = TYPES.get(packetClass);
      if (type == null) {
         throw new IllegalStateException("Unregistered Monster Expansion packet " + packetClass.getName());
      }
      return type;
   }

   public static void register(IEventBus modEventBus) {
      modEventBus.addListener(ModNetwork::registerPayloads);
   }

   private static void registerPayloads(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
      toClient(registrar, ScreenShakePacket.class, "screen_shake", ScreenShakePacket::encode, ScreenShakePacket::decode, (msg, ctx) -> ScreenShakePacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, ShockwaveEffectPacket.class, "shockwave_effect", ShockwaveEffectPacket::encode, ShockwaveEffectPacket::decode, (msg, ctx) -> ShockwaveEffectPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, GenericParticlePacket.class, "generic_particle", GenericParticlePacket::encode, GenericParticlePacket::decode, (msg, ctx) -> GenericParticlePacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, RiderInputPacket.class, "rider_input", RiderInputPacket::encode, RiderInputPacket::decode, (msg, ctx) -> RiderInputPacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, AttackPartPacket.class, "attack_part", AttackPartPacket::encode, AttackPartPacket::decode, (msg, ctx) -> AttackPartPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, SoundPacket.class, "sound", SoundPacket::encode, SoundPacket::decode, (msg, ctx) -> SoundPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, FlashbangSequencePacket.class, "flashbang_sequence", FlashbangSequencePacket::encode, FlashbangSequencePacket::decode, (msg, ctx) -> FlashbangSequencePacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ParticleImpactPacket.class, "particle_impact", ParticleImpactPacket::toBytes, ParticleImpactPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toClient(registrar, StunFlagPacket.class, "stun_flag", StunFlagPacket::toBytes, StunFlagPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, RollPacket.class, "roll", RollPacket::toBytes, RollPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toClient(registrar, ClientboundPlayAnimationPacket.class, "clientbound_play_animation", ClientboundPlayAnimationPacket::toBytes, ClientboundPlayAnimationPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toClient(registrar, ClientboundAnimationSpeedPacket.class, "clientbound_animation_speed", ClientboundAnimationSpeedPacket::toBytes, ClientboundAnimationSpeedPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, WeaponActionPacket.class, "weapon_action", WeaponActionPacket::encode, WeaponActionPacket::decode, (msg, ctx) -> WeaponActionPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, WeaponStateSyncPacket.class, "weapon_state_sync", WeaponStateSyncPacket::encode, WeaponStateSyncPacket::decode, (msg, ctx) -> WeaponStateSyncPacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ArborixMountStatePacket.class, "arborix_mount_state", ArborixMountStatePacket::encode, ArborixMountStatePacket::decode, (msg, ctx) -> ArborixMountStatePacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ArborixMovementInputPacket.class, "arborix_movement_input", ArborixMovementInputPacket::encode, ArborixMovementInputPacket::decode, (msg, ctx) -> ArborixMovementInputPacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ArborixAutoPilotPacket.class, "arborix_auto_pilot", ArborixAutoPilotPacket::encode, ArborixAutoPilotPacket::decode, (msg, ctx) -> ArborixAutoPilotPacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ArborixGlidePacket.class, "arborix_glide", ArborixGlidePacket::encode, ArborixGlidePacket::decode, (msg, ctx) -> ArborixGlidePacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ServerboundLeapPacket.class, "serverbound_leap", ServerboundLeapPacket::toBytes, ServerboundLeapPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ServerboundClimbPacket.class, "serverbound_climb", ServerboundClimbPacket::toBytes, ServerboundClimbPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ServerboundClimbSyncPacket.class, "serverbound_climb_sync", ServerboundClimbSyncPacket::toBytes, ServerboundClimbSyncPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ServerboundPivotPacket.class, "serverbound_pivot", ServerboundPivotPacket::toBytes, ServerboundPivotPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ServerboundLedgeCrestPacket.class, "serverbound_ledge_crest", ServerboundLedgeCrestPacket::toBytes, ServerboundLedgeCrestPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ArborixCallPacket.class, "arborix_call", ArborixCallPacket::toBytes, ArborixCallPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ServerboundDolphinLeapPacket.class, "serverbound_dolphin_leap", ServerboundDolphinLeapPacket::toBytes, ServerboundDolphinLeapPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toServer(registrar, ArborixInstantActionPacket.class, "arborix_instant_action", ArborixInstantActionPacket::encode, ArborixInstantActionPacket::decode, (msg, ctx) -> ArborixInstantActionPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, ArborixOneShotAnimationPacket.class, "arborix_one_shot_animation", ArborixOneShotAnimationPacket::toBytes, ArborixOneShotAnimationPacket::new, (msg, ctx) -> msg.handle(() -> new PacketContext(ctx)));
      toClient(registrar, DamageIndicatorPacket.class, "damage_indicator", DamageIndicatorPacket::encode, DamageIndicatorPacket::decode, (msg, ctx) -> DamageIndicatorPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, KillSyncPacket.class, "kill_sync", KillSyncPacket::encode, KillSyncPacket::decode, (msg, ctx) -> KillSyncPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, QuestSyncPacket.class, "quest_sync", QuestSyncPacket::encode, QuestSyncPacket::decode, (msg, ctx) -> QuestSyncPacket.handle(msg, () -> new PacketContext(ctx)));
      toServer(registrar, ServerboundStartQuestPacket.class, "serverbound_start_quest", ServerboundStartQuestPacket::encode, ServerboundStartQuestPacket::decode, (msg, ctx) -> ServerboundStartQuestPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, ClientboundQuestDataPacket.class, "clientbound_quest_data", ClientboundQuestDataPacket::encode, ClientboundQuestDataPacket::decode, (msg, ctx) -> ClientboundQuestDataPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, ClientboundQuestRegistryPacket.class, "clientbound_quest_registry", ClientboundQuestRegistryPacket::encode, ClientboundQuestRegistryPacket::decode, (msg, ctx) -> ClientboundQuestRegistryPacket.handle(msg, () -> new PacketContext(ctx)));
      toClient(registrar, ClientboundMonsterologyPacket.class, "clientbound_monsterology", ClientboundMonsterologyPacket::encode, ClientboundMonsterologyPacket::decode, (msg, ctx) -> ClientboundMonsterologyPacket.handle(msg, () -> new PacketContext(ctx)));
   }

   private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(Class<T> packetClass, String name) {
      CustomPacketPayload.Type<T> type = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monsterexpansion", name));
      TYPES.put(packetClass, type);
      return type;
   }

   private static <T extends CustomPacketPayload> StreamCodec<RegistryFriendlyByteBuf, T> codec(
      BiConsumer<T, RegistryFriendlyByteBuf> encoder, Function<RegistryFriendlyByteBuf, T> decoder
   ) {
      return StreamCodec.of((buf, msg) -> encoder.accept(msg, buf), decoder::apply);
   }

   private static <T extends CustomPacketPayload> void toClient(
      PayloadRegistrar registrar,
      Class<T> packetClass,
      String name,
      BiConsumer<T, RegistryFriendlyByteBuf> encoder,
      Function<RegistryFriendlyByteBuf, T> decoder,
      BiConsumer<T, IPayloadContext> handler
   ) {
      registrar.playToClient(type(packetClass, name), codec(encoder, decoder), handler::accept);
   }

   private static <T extends CustomPacketPayload> void toServer(
      PayloadRegistrar registrar,
      Class<T> packetClass,
      String name,
      BiConsumer<T, RegistryFriendlyByteBuf> encoder,
      Function<RegistryFriendlyByteBuf, T> decoder,
      BiConsumer<T, IPayloadContext> handler
   ) {
      registrar.playToServer(type(packetClass, name), codec(encoder, decoder), handler::accept);
   }
}
