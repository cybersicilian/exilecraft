package com.cybersicilian.exile_core.agility;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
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

/** Sync movement restrictions. Keep the two trailing fields in the wire format for existing clients. */
public record AgilitySync(int allowed, int level, int perks) implements CustomPacketPayload {
    public static final Type<AgilitySync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "agility_moves"));
    public static final StreamCodec<FriendlyByteBuf, AgilitySync> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AgilitySync::allowed, ByteBufCodecs.VAR_INT, AgilitySync::level,
            ByteBufCodecs.VAR_INT, AgilitySync::perks, AgilitySync::new).cast();
    private static final int CHECK_TICKS = 20;
    private static final Map<UUID, AgilitySync> SENT = new ConcurrentHashMap<>();
    /** The local player's moves and level; nothing until the server says. */
    private static volatile AgilitySync client = new AgilitySync(0, 0, 0);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static boolean clientAllowed(Move move) { return (client.allowed() & bit(move)) != 0; }

    public static boolean clientParkour() { return client.allowed() != 0; }

    static int bit(Move move) { return 1 << move.ordinal(); }

    /** The bits for every move {@link Agility#allowed} lets the player do now. */
    static int mask(ServerPlayer player) {
        if (Agility.parkour(player) != Verdict.ALLOWED) return 0;
        int m = 0;
        for (Move move : Move.values()) m |= bit(move);
        return m;
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(TYPE, CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> client = msg)));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % CHECK_TICKS == 0) send(sp, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) send(sp, true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    private static void send(ServerPlayer sp, boolean always) {
        AgilitySync now = new AgilitySync(mask(sp), ExileXp.of(sp).level(Skill.AGILITY), 0);
        if (!always && now.equals(SENT.get(sp.getUUID()))) return;
        if (ToClient.send(sp, now)) SENT.put(sp.getUUID(), now);
    }
}
