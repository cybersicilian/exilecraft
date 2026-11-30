package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.scene.Scenes;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The act title card (#775; SevTech wave, take 1.3): when a player earns an act tab's root (the act's opening), it opens with
 * a letterboxed card on their screen ("Act 1 · The Tolling Ring"), drawn like the kill cam's letterbox, with no chat
 * text. The act's name is the lang key {@code exile_core.act.<n>}. Other mods can {@link #listen} for a Chronicle line.
 * The same payload tells the client its act on login, for the act's fog ({@code ActStaging}, #774).
 */
public final class ActCard {
    /** The act a player is in; {@code show} when they have just reached it (else a login sync for the fog). */
    public record Card(int act, boolean show) implements CustomPacketPayload {
        public static final Type<Card> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "act_card"));
        public static final StreamCodec<ByteBuf, Card> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Card::act, ByteBufCodecs.BOOL, Card::show, Card::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final List<BiConsumer<ServerPlayer, Integer>> LISTENERS = new CopyOnWriteArrayList<>();
    private static Consumer<Card> onClient = card -> {};

    private ActCard() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(Card.TYPE, Card.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClient.accept(msg))));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) ToClient.send(p, new Card(Acts.of(p), false));
        });
    }

    /**
     * Opens {@code act} for the player: its vista (#1257; the scene {@code exile_core:act_vista_<n>}, else
     * {@code exile_core:act_vista}) plays when it is safe to take their view, and the card shows with it, or alone
     * if the vista can't play. The listeners hear at once. Acts past 10 have no card.
     */
    public static void reached(ServerPlayer player, int act) {
        if (act < 1 || act > 10) return;
        for (BiConsumer<ServerPlayer, Integer> l : LISTENERS) l.accept(player, act);
        ResourceLocation own = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "act_vista_" + act);
        ResourceLocation vista = Scenes.exists(own) ? own : ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "act_vista");
        if (!Scenes.exists(vista)) {
            ToClient.send(player, new Card(act, true));
            return;
        }
        Scenes.playWhenSafe(player, vista, Scenes.Anchor::of, (p, played) -> ToClient.send(p, new Card(act, true)));
    }

    /** Called on the server thread with each act a player reaches. */
    public static void listen(BiConsumer<ServerPlayer, Integer> listener) { LISTENERS.add(listener); }

    /** The client's handler for cards sent to it. */
    public static void onClient(Consumer<Card> handler) { onClient = handler; }
}
