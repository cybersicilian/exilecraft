package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.RealmPages.Names;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The realms on the atlas (docs/realms.md R1, #1420): while the open atlas shows the overworld, the client asks for the
 * chunk square it covers ({@link Ask}, at most once a second) and the server answers with which realm holds each cell
 * of it and each of those realms' arms, name and seat ({@link Answer}). A cell is {@code step} chunks a side, chosen so
 * the answer is at most {@value #CELLS} cells each way (about four kilobytes) however far out the atlas is zoomed.
 * Read from the records the simulation last sent ({@link RealmTrade#index}), as the toll posts and the Ledger read
 * them; an empty answer without a history. Borders are common knowledge: a printed atlas shows them, so they are not
 * held back to the lands a character has walked. The client side is {@code realm.client.RealmMapLayer}.
 */
public final class RealmMap {
    /** Most cells a side of an answer. */
    public static final int CELLS = 64;
    /** Largest radius, in chunks, an answer covers: past it the atlas draws no washes anyway. */
    public static final int MOST = 512;
    private static final int MOST_REALMS = 255;
    private static final int EVERY_TICKS = 20;
    private static final Map<UUID, Long> ASKED = new HashMap<>();

    private RealmMap() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, name));
    }

    /** Client to server: the chunk square round ({@code chunkX, chunkZ}) the atlas shows. */
    public record Ask(int chunkX, int chunkZ, int radius) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = payloadType("realm_map_ask");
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

    /** A realm in an answer: its arms' two dye ids, its name as the Ledger writes it, and its seat's middle. */
    public record Realm(int field, int charge, String name, int seatX, int seatZ) {
        /** The arms' colour, not its metal: what reads on paper (white and yellow don't). */
        public int ink() {
            return Arms.metal(field) ? charge : field;
        }
    }

    /**
     * Server to client: the square from chunk ({@code x0, z0}), {@code side} cells a side of {@code step} chunks, row by
     * row; each cell is its realm's place in {@code realms} plus one, 0 where no realm holds it.
     */
    public record Answer(int x0, int z0, int step, int side, byte[] cells, List<Realm> realms) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = payloadType("realm_map");
        public static final Answer EMPTY = new Answer(0, 0, 1, 0, new byte[0], List.of());
        public static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.x0);
                    b.writeVarInt(a.z0);
                    b.writeVarInt(a.step);
                    b.writeVarInt(a.side);
                    b.writeByteArray(a.cells);
                    b.writeVarInt(a.realms.size());
                    for (Realm r : a.realms) {
                        b.writeByte(r.field);
                        b.writeByte(r.charge);
                        b.writeUtf(r.name, 256);
                        b.writeVarInt(r.seatX);
                        b.writeVarInt(r.seatZ);
                    }
                },
                b -> {
                    int x = b.readVarInt(), z = b.readVarInt();
                    int step = Mth.clamp(b.readVarInt(), 1, 2 * MOST + 1), side = Mth.clamp(b.readVarInt(), 0, CELLS);
                    byte[] cells = b.readByteArray(CELLS * CELLS);
                    int n = Math.min(b.readVarInt(), MOST_REALMS);
                    List<Realm> realms = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        realms.add(new Realm(b.readByte() & 15, b.readByte() & 15, b.readUtf(256), b.readVarInt(), b.readVarInt()));
                    }
                    return new Answer(x, z, step, side, cells, realms);
                });

        /** The cell a chunk lies in, as {@code {column, row}}; outside the square when either is out of 0..side-1. */
        public int[] cell(int chunkX, int chunkZ) {
            return new int[] {Math.floorDiv(chunkX - x0, step), Math.floorDiv(chunkZ - z0, step)};
        }

        /** The realm holding a cell, as its place in {@link #realms}; -1 for none or outside the square. */
        public int realmAt(int column, int row) {
            if (column < 0 || row < 0 || column >= side || row >= side || row * side + column >= cells.length) return -1;
            return (cells[row * side + column] & 0xFF) - 1;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Set by the client layer. */
    public static volatile Consumer<Answer> onAnswer = a -> {};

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
        PacketDistributor.sendToPlayer(p, survey(p.serverLevel(), ask));
    }

    /** Which realm holds each cell of the square asked for; {@link Answer#EMPTY} off the overworld or without a history. */
    static Answer survey(ServerLevel level, Ask ask) {
        Optional<Index> found = RealmTrade.index(level.getServer());
        Optional<RealmData.Made> made = RealmData.get(level.getServer()).made();
        if (level.dimension() != Level.OVERWORLD || found.isEmpty() || made.isEmpty()) return Answer.EMPTY;
        Index ix = found.get();
        LandSurvey lands = made.get().survey();
        Map<String, LandId> byRegion = new HashMap<>();
        for (Land l : ix.w.lands()) byRegion.put(l.regionKey(), l.id());
        int r = Mth.clamp(ask.radius(), 0, MOST), span = 2 * r + 1;
        int step = Math.max(1, Mth.positiveCeilDiv(span, CELLS)), side = Mth.positiveCeilDiv(span, step);
        int x0 = ask.chunkX() - r, z0 = ask.chunkZ() - r;
        Names names = null;
        Map<HouseId, Integer> placed = new HashMap<>();
        List<Realm> realms = new ArrayList<>();
        byte[] cells = new byte[side * side];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int row = 0; row < side; row++) {
            for (int col = 0; col < side; col++) {
                // The cell's middle block: a cell is whole chunks, a region whole 320-block cells, so one read a cell
                at.set(((x0 + col * step) << 4) + step * 8, 64, ((z0 + row * step) << 4) + step * 8);
                Optional<HouseId> house = ExileServices.lands().regionAt(level, at).map(byRegion::get).flatMap(ix::realmHouse);
                if (house.isEmpty()) continue;
                Integer i = placed.get(house.get());
                if (i == null) {
                    if (realms.size() >= MOST_REALMS) continue;
                    if (names == null) names = new Names(ix, level.getServer());
                    i = realms.size();
                    realms.add(realm(ix, names, lands, house.get()));
                    placed.put(house.get(), i);
                }
                cells[row * side + col] = (byte) (i + 1);
            }
        }
        return new Answer(x0, z0, step, side, cells, List.copyOf(realms));
    }

    private static Realm realm(Index ix, Names names, LandSurvey lands, HouseId id) {
        House h = ix.house(id);
        Arms arms = Arms.of(h == null ? id.v() : h.bannerSeed());
        Optional<Holding> realm = ix.realm(id);
        String name = realm.map(names::holding).map(t -> t + ", " + names.house(id)).orElse(names.house(id));
        LandSurvey.Spot seat = lands.middle(realm.map(ix::seat).orElse(LandId.NONE));
        return new Realm(arms.field(), arms.charge(), name, seat.x(), seat.z());
    }
}
