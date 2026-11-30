package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Grimy players look it (#908): the server tells every client who is grimy (on a change, when a player comes into
 * view, on login), as {@code SureFoot} syncs its flag, and {@code mixin/GrimeTintMixin} tints a grimy player's skin
 * brown in third person. Armour and held items keep their colours.
 */
public final class GrimeSync {
    /** The skin colour multiplier while grimy: a muddy brown (ARGB, alpha untouched). */
    public static final int TINT = 0xFFB09478;
    /** Client side: the players this client knows to be grimy. */
    private static final Set<UUID> CLIENT_GRIMY = ConcurrentHashMap.newKeySet();

    private GrimeSync() {}

    /** Server to client: whether this player is grimy now. */
    public record Sync(UUID player, boolean grimy) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grime"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Sync::player, ByteBufCodecs.BOOL, Sync::grimy, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> received(msg))));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer seen) send(viewer, seen);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) send(p, p);
        });
    }

    /** Tells every client the player's state now (after a soiling or a wash). */
    static void changed(ServerPlayer player) {
        for (ServerPlayer viewer : player.server.getPlayerList().getPlayers()) send(viewer, player);
    }

    private static void send(ServerPlayer viewer, ServerPlayer seen) {
        ToClient.send(viewer, new Sync(seen.getUUID(), ExileXp.of(seen).grimy()));
    }

    static void received(Sync msg) {
        if (msg.grimy()) CLIENT_GRIMY.add(msg.player());
        else CLIENT_GRIMY.remove(msg.player());
    }

    /** Client side: whether this entity is a player this client knows to be grimy. */
    public static boolean shownGrimy(Entity entity) {
        return entity instanceof Player && CLIENT_GRIMY.contains(entity.getUUID());
    }

    /** The colour a model renders in, tinted brown for a grimy player (each channel multiplied, alpha kept). */
    public static int tint(Entity entity, int argb) {
        if (!shownGrimy(entity)) return argb;
        return argb & 0xFF000000 | mul(argb, TINT, 16) | mul(argb, TINT, 8) | mul(argb, TINT, 0);
    }

    private static int mul(int a, int b, int shift) {
        return ((a >> shift & 0xFF) * (b >> shift & 0xFF) / 255) << shift;
    }
}
