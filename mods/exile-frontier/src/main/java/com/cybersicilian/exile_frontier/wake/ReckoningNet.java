package com.cybersicilian.exile_frontier.wake;

import com.cybersicilian.exile_frontier.ExileFrontier;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Reckoning Board's next boss, one click from its ground: a click on the brass line asks the server where the
 * bosses of that act wait ({@link Find}); the server answers with the arenas {@link ArenaIndex} has kept
 * ({@link Found}), and the client stands the Works beam on each. Only the act the board shows in brass, the lowest
 * with a boss still standing, is answered, so the board never tells more than it shows.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ReckoningNet {
    private ReckoningNet() {
    }

    /** Where do the bosses of {@code act} wait? */
    public record Find(int act) implements CustomPacketPayload {
        public static final Type<Find> TYPE = new Type<>(ExileFrontier.id("reckoning_find"));
        public static final StreamCodec<ByteBuf, Find> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Find::act, Find::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The arenas kept for the act's bosses (none known: empty), and how many bosses stand on it. */
    public record Found(int act, List<GlobalPos> at, int bosses) implements CustomPacketPayload {
        public static final Type<Found> TYPE = new Type<>(ExileFrontier.id("reckoning_found"));
        public static final StreamCodec<ByteBuf, Found> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Found::act,
                GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list(BossLadder.ACTS * 4)), Found::at, ByteBufCodecs.VAR_INT, Found::bosses, Found::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client's startup; a server never sets it. */
    public static volatile Consumer<Found> onFound = f -> {};

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1")
                .playToServer(Find.TYPE, Find.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p, answer(p, msg.act()));
                }))
                .playToClient(Found.TYPE, Found.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onFound.accept(msg)));
    }

    /** The kept arenas of the act's standing bosses, nearest the player; nothing for any act but the next. */
    static Found answer(ServerPlayer player, int act) {
        MinecraftServer server = player.getServer();
        if (server == null || act != next(server)) return new Found(act, List.of(), 0);
        GlobalPos from = GlobalPos.of(player.level().dimension(), player.blockPosition());
        List<GlobalPos> at = new ArrayList<>();
        int bosses = 0;
        for (BossLadder.Rung rung : BossLadder.rungs()) {
            if (rung.act() != act || BossLadder.fallen(server, rung)) continue;
            bosses++;
            ArenaIndex.get(server).nearest(rung.entity(), from).ifPresent(at::add);
        }
        return new Found(act, at, bosses);
    }

    /** The lowest act with a boss still standing, 0 when all have fallen. */
    static int next(MinecraftServer server) {
        int next = 0;
        for (BossLadder.Rung rung : BossLadder.rungs()) {
            if (!BossLadder.fallen(server, rung) && (next == 0 || rung.act() < next)) next = rung.act();
        }
        return next;
    }
}
