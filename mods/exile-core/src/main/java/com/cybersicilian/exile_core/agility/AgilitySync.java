package com.cybersicilian.exile_core.agility;

import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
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
 * The moves a player may do now, one bit per {@link Move}, sent to that player's client when it changes. Client-side
 * movement mods ask {@link #clientAllowed}: Jump Over Fences' hop is the first (#670), the movement fork the next.
 */
public record AgilitySync(int allowed) implements CustomPacketPayload {
    public static final Type<AgilitySync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "agility_moves"));
    public static final StreamCodec<FriendlyByteBuf, AgilitySync> CODEC =
            ByteBufCodecs.VAR_INT.map(AgilitySync::new, AgilitySync::allowed).cast();
    private static final int CHECK_TICKS = 20;
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();
    /** The local player's moves; nothing until the server says. */
    private static volatile int client;

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static boolean clientAllowed(Move move) { return (client & bit(move)) != 0; }

    static int bit(Move move) { return 1 << move.ordinal(); }

    /** The bits for every move {@link Agility#allowed} lets the player do now. */
    static int mask(ServerPlayer player) {
        int m = 0;
        for (Move move : Move.values()) if (Agility.allowed(player, move) == Verdict.ALLOWED) m |= bit(move);
        return m;
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(TYPE, CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> client = msg.allowed())));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % CHECK_TICKS == 0) send(sp, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) send(sp, true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    private static void send(ServerPlayer sp, boolean always) {
        int m = mask(sp);
        Integer last = SENT.get(sp.getUUID());
        if (!always && last != null && last == m) return;
        if (ToClient.send(sp, new AgilitySync(m))) SENT.put(sp.getUUID(), m);
    }
}
