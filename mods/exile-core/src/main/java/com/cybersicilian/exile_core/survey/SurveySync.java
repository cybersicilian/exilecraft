package com.cybersicilian.exile_core.survey;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The survey layers a player's map shows ({@link Survey#layers}), told to their client so the atlas screen can draw
 * what only the server can work out (Exploration level lives on the server): the sextant's graticule, the
 * theodolite's ores and levels, the star chart's sky (#1790). Checked once a second, sent only when it changes.
 */
public final class SurveySync {
    private static final int EVERY = 20;

    /** The layers as a bit set, one bit per {@link Layer} ordinal. */
    public record Layers(int bits) implements CustomPacketPayload {
        public static final Type<Layers> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "survey_layers"));
        public static final StreamCodec<ByteBuf, Layers> CODEC = ByteBufCodecs.VAR_INT.map(Layers::new, Layers::bits);

        static Layers of(Set<Layer> layers) {
            int bits = 0;
            for (Layer l : layers) bits |= 1 << l.ordinal();
            return new Layers(bits);
        }

        Set<Layer> layers() {
            Set<Layer> out = EnumSet.noneOf(Layer.class);
            for (Layer l : Layer.values()) if ((bits & 1 << l.ordinal()) != 0) out.add(l);
            return out;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final Map<UUID, Integer> SENT = new HashMap<>();
    private static volatile Set<Layer> client = Set.of();

    private SurveySync() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Layers.TYPE, Layers.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> client = Collections.unmodifiableSet(msg.layers()))));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % EVERY == 0) send(sp);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            SENT.remove(e.getEntity().getUUID());
            if (e.getEntity() instanceof ServerPlayer sp) send(sp);
        });
    }

    private static void send(ServerPlayer player) {
        Layers now = Layers.of(Survey.layers(player));
        Integer last = SENT.get(player.getUUID());
        if (last != null && last == now.bits()) return;
        if (ToClient.send(player, now)) SENT.put(player.getUUID(), now.bits());
    }

    /** The layers the server last told this client its map shows; empty before it says. Client only. */
    public static Set<Layer> client() {
        return client;
    }
}
