package com.cybersicilian.exile_core.anim;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.work.Worker;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * A beat of hand work, from the server to the clients that can see it (docs/animation.md § Work and crafting, #2884).
 *
 * <p>Station work is decided on the server (a stroke counts, or is refused), so its body beat travels as one small
 * packet: who worked, which {@link WorkBeat}, and the station family ("smithy", "kitchen") for the held condition
 * {@code exile:work/at_<family>}. The worker's own client turns it into a {@link Moves} moment; every client near keeps
 * it so a townsperson's body plays the same clip ({@code anim/client/WorkPose}). Players and townsfolk call the same
 * line through {@link Worker}, so the two can't drift apart.
 *
 * <p>Call it where the station already plays its stroke's sound, once per stroke, and only when the stroke counted.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Beats {
    /** How far a beat is seen: a work clip is meant to read from across a yard. */
    public static final double VIEW = 48;

    /** Server to client: {@code entity} worked a {@code verb} beat at a station of {@code family} (may be empty). */
    public record Beat(int entity, byte verb, String family) implements CustomPacketPayload {
        public static final Type<Beat> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "work_beat"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Beat> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Beat::entity,
                ByteBufCodecs.BYTE, Beat::verb,
                ByteBufCodecs.stringUtf8(32), Beat::family,
                Beat::new);

        /** The verb, or null from a newer server. */
        public WorkBeat beat() {
            return WorkBeat.of(verb);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client ({@code anim/client/BeatsClient}) so this class never loads client code on a server. */
    public static volatile Consumer<Beat> onBeat = b -> {};

    private Beats() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Beat.TYPE, Beat.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onBeat.accept(msg)));
    }

    /** One beat by {@code who}, a player or a townsperson, seen by every player within {@link #VIEW}. */
    public static void beat(LivingEntity who, WorkBeat verb, String family) {
        if (verb == null || !(who.level() instanceof ServerLevel level)) return;
        Beat beat = new Beat(who.getId(), (byte) verb.ordinal(), family == null ? "" : family.substring(family.indexOf(':') + 1));
        for (ServerPlayer p : level.players()) {
            if (p == who || p.distanceToSqr(who) <= VIEW * VIEW) ToClient.send(p, beat);
        }
    }

    /** The same, for a station's worker. */
    public static void beat(Worker who, WorkBeat verb, String family) {
        beat(who.body(), verb, family);
    }

    /**
     * Passes a stroke's answer through, beating only when it counted: {@code return Beats.on(saw(...), who, SAW, "lumber");}
     * keeps a station's one-line stroke one line.
     */
    public static boolean on(boolean counted, Worker who, WorkBeat verb, String family) {
        if (counted) beat(who, verb, family);
        return counted;
    }
}
