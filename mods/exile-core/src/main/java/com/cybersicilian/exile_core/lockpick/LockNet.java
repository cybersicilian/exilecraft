package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Locks as a client sees them (#1449, item 2). A client asks about the door or container under its crosshair
 * ({@link Ask}); the server answers with what the lock is to that player ({@link Told}), and tells them again whenever
 * a use, a fitting or a pick changes it. Knowing beforehand, the client refuses a locked door itself instead of
 * swinging it open for a tick, and draws the padlock. Asked by look rather than pushed by chunk, because a town's
 * locks are the law's answer ({@code CrimeAccess.ownerOf}) and can't be listed for a whole chunk.
 */
public final class LockNet {
    /** How far from a player a block they ask about may be. */
    static final double ASK_RANGE = 10;

    private static final Map<UUID, Long> LAST_ASK = new ConcurrentHashMap<>();

    /** Set by the client at init, so this class never loads client code on a server. */
    public static volatile Consumer<Told> onTold = t -> {};

    private LockNet() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Client to server: what is the lock on {@code pos} to me? */
    public record Ask(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(id("lock_ask"));
        public static final StreamCodec<ByteBuf, Ask> CODEC = BlockPos.STREAM_CODEC.map(Ask::new, Ask::pos);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the lock on {@code pos} (a door's lower half), or none. */
    public record Told(BlockPos pos, Optional<LockSight> sight) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(id("lock_told"));
        public static final StreamCodec<ByteBuf, Told> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Told::pos, ByteBufCodecs.optional(LockSight.CODEC), Told::sight, Told::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) ask(p, msg.pos());
                }))
                .playToClient(Told.TYPE, Told.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onTold.accept(msg))));
    }

    /** Answers one ask a tick per player, for a loaded block in reach. */
    static void ask(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        Long last = LAST_ASK.put(p.getUUID(), level.getGameTime());
        if (last != null && last == level.getGameTime()) return;
        if (!level.isLoaded(pos) || p.distanceToSqr(pos.getCenter()) > ASK_RANGE * ASK_RANGE) return;
        tell(p, pos, Locks.at(level, pos));
    }

    /** Tells {@code p} what the lock on {@code pos} is to them now. */
    public static void tell(ServerPlayer p, BlockPos pos) {
        tell(p, pos, Locks.at(p.serverLevel(), pos));
    }

    /** As {@link #tell(ServerPlayer, BlockPos)}, for a lock already looked up. */
    static void tell(ServerPlayer p, BlockPos pos, Optional<LockRecord> lock) {
        ServerLevel level = p.serverLevel();
        BlockPos k = Locks.key(level, pos);
        ToClient.send(p, new Told(k, LockSight.of(level, k, lock, p)));
    }

    static void forget(UUID player) {
        LAST_ASK.remove(player);
    }
}
