package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Dragon membrane's trait, Wingbeat (the Ender Dragon's drop, Act 8, docs/bosses/11-ender-dragon.md § Drops; #3455):
 * the skin of the wings that were hauled down. While gliding, the jump key beats the wings once: about
 * {@value #RISE_BLOCKS} blocks up and two forward. One beat a flight; it comes back when the wearer stands again.
 * The Orrery Gimbal's wings only glide and Windward only hastens a climb already under way; this is the one that
 * climbs from a glide. The membrane is maille, so any worn piece lined with it beats, whatever the wings are.
 * Movement is the client's, so the client lifts itself and tells the server, which checks the same rule.
 */
public final class WingbeatModifier extends NoLevelsModifier {
    static final int RISE_BLOCKS = 6;
    /** Upward speed of a beat: about six blocks of rise under a glide's gravity and drag. */
    static final double BEAT_UP = 1.05;
    /** Forward speed added along the wearer's heading: about two blocks before the glide takes over again. */
    static final double BEAT_FORWARD = 0.35;
    private static final String BEATEN = "exile_tinkers:wingbeat_spent";

    /** Client to server: the jump key was pressed in a glide with dragon membrane worn. */
    public record Beat() implements CustomPacketPayload {
        public static final Type<Beat> TYPE = new Type<>(ExileTinkers.id("wingbeat"));
        public static final StreamCodec<FriendlyByteBuf, Beat> CODEC = StreamCodec.unit(new Beat());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(WingbeatModifier::onTick);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Beat.TYPE, Beat.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()) beat(p);
                })));
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_tinkers.modifier.client.WingbeatClient.init();
    }

    /**
     * One beat: gliding, membrane worn, and none taken since the wearer last stood. Both sides lift (movement is the
     * client's); the server shows it. False when the rule doesn't hold.
     */
    public static boolean beat(LivingEntity flier) {
        if (!flier.isFallFlying() || flier.getPersistentData().getBoolean(BEATEN)) return false;
        if (!Worn.any(flier, TinkersModifiers.WINGBEAT)) return false;
        flier.getPersistentData().putBoolean(BEATEN, true);
        flier.setDeltaMovement(lifted(flier.getDeltaMovement(), flier.getYRot()));
        flier.fallDistance = 0;
        if (flier.level() instanceof ServerLevel level) {
            level.playSound(null, flier.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.7F, 1.3F);
            level.sendParticles(ParticleTypes.CLOUD, flier.getX(), flier.getY(), flier.getZ(), 8, 0.6, 0.1, 0.6, 0.02);
        }
        return true;
    }

    /** A glide's speed after a beat, for a wearer heading {@code yaw} degrees: up, and on along the heading. */
    static Vec3 lifted(Vec3 speed, float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(speed.x - Math.sin(rad) * BEAT_FORWARD, Math.max(speed.y, 0.0) + BEAT_UP,
                speed.z + Math.cos(rad) * BEAT_FORWARD);
    }

    /** The server's own note of a landing; the client makes its own (WingbeatClient). */
    static void onTick(PlayerTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide && event.getEntity().onGround()) landed(event.getEntity());
    }

    /** The wearer stands again: the next flight has its beat. Either side. */
    public static void landed(LivingEntity flier) {
        if (flier.getPersistentData().contains(BEATEN)) flier.getPersistentData().remove(BEATEN);
    }
}
