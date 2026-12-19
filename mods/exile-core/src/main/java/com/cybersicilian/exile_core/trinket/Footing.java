package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The worn pieces that change the wearer's footing ({@link Pieces}). The Coil-Spring Greaves leap here, on the
 * server: the wearer's client counts how long sneak was held and says so ({@link Leap}), the server checks the
 * greaves, takes the stamina, gives the push and takes the leap's own height off the fall that ends it. The
 * Fallclimber's Fins and the Stride-Air Soles only steer a body its own client already moves, so they live in
 * {@code client/FootingClient}; neither lifts the wearer higher than they stood, so the server has nothing to forgive.
 */
public final class Footing {
    /** Client to server: sneak let go on the ground after {@code held} ticks, greaves worn. */
    public record Leap(int held) implements CustomPacketPayload {
        public static final Type<Leap> TYPE = new Type<>(Pieces.id("trinket_leap"));
        public static final StreamCodec<FriendlyByteBuf, Leap> CODEC =
                StreamCodec.of((buf, m) -> buf.writeVarInt(m.held), buf -> new Leap(buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The fall, in blocks, each leaper's greaves still take on themselves. */
    private static final Map<UUID, Float> SPRUNG = new HashMap<>();

    private Footing() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Leap.TYPE, Leap.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) leap(p, msg.held());
                })));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Footing::onFall);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SPRUNG.remove(e.getEntity().getUUID()));
    }

    /** The leap: with greaves worn, on the ground and with the breath for it, up by how long the springs were held. */
    public static boolean leap(ServerPlayer p, int held) {
        double up = Trinkets.leap(held);
        if (up <= 0 || !Pieces.wears(p, Verb.COIL) || !p.onGround() || p.isPassenger() || p.isSpectator()) return false;
        if (!Stamina.spend(p, Trinkets.leapCost(held))) return false;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, up, v.z);
        p.hurtMarked = true;
        p.hasImpulse = true;
        SPRUNG.put(p.getUUID(), (float) Trinkets.leapHeight(held));
        p.level().playSound(null, p.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.5f, 1.6f);
        return true;
    }

    /** The fall the greaves forgive this wearer now (0 for none); a test reads it. */
    public static float sprung(ServerPlayer p) { return SPRUNG.getOrDefault(p.getUUID(), 0f); }

    private static void onFall(LivingFallEvent e) {
        if (SPRUNG.isEmpty() || !(e.getEntity() instanceof ServerPlayer p)) return;
        Float spared = SPRUNG.remove(p.getUUID());
        if (spared != null) e.setDistance(Math.max(0, e.getDistance() - spared));
    }
}
