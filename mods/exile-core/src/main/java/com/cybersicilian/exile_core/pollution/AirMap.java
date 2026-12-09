package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The air and the charted nests round a map (#2105): while the atlas or its minimap is shown, the client asks for the
 * chunk square it covers ({@link Ask}), at most once a second, and the server answers with each chunk's air as a
 * pressure byte (0 to 255 of {@code PollutionTable}'s 0 to 1) and the nests a radar charted there ({@link NestChart}).
 * The square is at most {@value #MOST} chunks each way, so an answer is about a kilobyte. The client side is
 * {@code pollution.client.AirLayer}.
 */
public final class AirMap {
    /** Largest radius, in chunks, an answer covers. */
    public static final int MOST = 16;
    private static final int EVERY_TICKS = 20;
    private static final Map<UUID, Long> ASKED = new HashMap<>();

    private AirMap() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name));
    }

    /** Client to server: the chunk square round ({@code chunkX, chunkZ}) the map shows. */
    public record Ask(int chunkX, int chunkZ, int radius) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = payloadType("air_map_ask");
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.chunkX);
                    b.writeVarInt(a.chunkZ);
                    b.writeVarInt(a.radius);
                },
                b -> new Ask(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: the square's air, row by row from its north-west chunk, and its charted nests. */
    public record Answer(int chunkX, int chunkZ, int radius, byte[] air, List<NestChart.Nest> nests) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = payloadType("air_map");
        public static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.chunkX);
                    b.writeVarInt(a.chunkZ);
                    b.writeVarInt(a.radius);
                    b.writeByteArray(a.air);
                    b.writeVarInt(a.nests.size());
                    for (NestChart.Nest n : a.nests) {
                        b.writeLong(n.pos());
                        b.writeResourceLocation(n.block());
                    }
                },
                b -> {
                    int x = b.readVarInt(), z = b.readVarInt(), r = Mth.clamp(b.readVarInt(), 0, MOST);
                    byte[] air = b.readByteArray((2 * MOST + 1) * (2 * MOST + 1));
                    int n = Math.min(b.readVarInt(), 4096);
                    List<NestChart.Nest> nests = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) nests.add(new NestChart.Nest(b.readLong(), b.readResourceLocation()));
                    return new Answer(x, z, r, air, nests);
                });

        /** A chunk's pressure, 0 to 1; 0 outside the square. */
        public float at(int cx, int cz) {
            int dx = cx - chunkX + radius, dz = cz - chunkZ + radius, side = 2 * radius + 1;
            if (dx < 0 || dz < 0 || dx >= side || dz >= side || dz * side + dx >= air.length) return 0;
            return (air[dz * side + dx] & 0xFF) / 255f;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client layer. */
    public static volatile Consumer<Answer> onAnswer = a -> {
    };

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) answer(p, msg);
                }))
                .playToClient(Answer.TYPE, Answer.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onAnswer.accept(msg))));
    }

    private static void answer(ServerPlayer p, Ask ask) {
        long now = p.serverLevel().getGameTime();
        Long last = ASKED.get(p.getUUID());
        if (last != null && now - last < EVERY_TICKS && now >= last) return;
        ASKED.put(p.getUUID(), now);
        int r = Mth.clamp(ask.radius(), 0, MOST), side = 2 * r + 1;
        PollutionData data = PollutionData.get(p.serverLevel());
        byte[] air = new byte[side * side];
        for (int dz = 0; dz < side; dz++) {
            for (int dx = 0; dx < side; dx++) {
                double pressure = PollutionTable.INSTANCE.effects().pressure(data.at(ChunkPos.asLong(ask.chunkX() - r + dx, ask.chunkZ() - r + dz)));
                air[dz * side + dx] = (byte) Math.round(Mth.clamp(pressure, 0, 1) * 255);
            }
        }
        int x0 = (ask.chunkX() - r) << 4, z0 = (ask.chunkZ() - r) << 4;
        List<NestChart.Nest> nests = NestChart.get(p.serverLevel()).within(x0, z0, x0 + side * 16 - 1, z0 + side * 16 - 1);
        ToClient.send(p, new Answer(ask.chunkX(), ask.chunkZ(), r, air, nests));
    }
}
