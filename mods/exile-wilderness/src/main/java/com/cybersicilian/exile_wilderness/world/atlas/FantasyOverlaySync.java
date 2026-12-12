package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile_core.api.AtlasRoads;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.BorderGrid;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.RoadLine;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.SeatKind;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.SeatMark;
import com.cybersicilian.exile_wilderness.geo.FantasyPlate.StreamLine;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.Regions;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.places.Places;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server-to-client bundle sync for the Ledger's fantasy Atlas page (#3207): while the player views the overworld plate,
 * the client asks for the block box in view ({@link Ask}, at most once a second) and the server answers with:
 * <ul>
 *   <li>the region-border grid from {@link Places} (known regions, never blocking the server tick),</li>
 *   <li>width-classified river polylines from {@link Drainage#now()},</li>
 *   <li>Annal &amp; town roads from {@link ExileServices#atlasRoads()}, and</li>
 *   <li>Annal seats, fallen delves, shrines, watchtowers and live settlements from {@link ExileServices#realmSites()}
 *   and {@link ExileServices#atlasRoads()}.</li>
 * </ul>
 */
public final class FantasyOverlaySync {
    private static final int EVERY_TICKS = 20;
    private static final int MAX_SPAN = 32768;
    private static final int MAX_STREAMS = 160;
    private static final int MAX_ROADS = 128;
    private static final int MAX_SEATS = 192;
    private static final int MAX_POINTS = 128;
    private static final Map<UUID, Long> ASKED = new HashMap<>();

    /** Set by {@code client.FantasyOverlays}. */
    public static volatile Consumer<Answer> onAnswer = a -> {};

    private FantasyOverlaySync() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, name));
    }

    /** Client to server: block box currently shown on the Ledger's fantasy atlas plate. */
    public record Ask(int x0, int z0, int x1, int z1) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = payloadType("fantasy_overlay_ask");
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.x0);
                    b.writeVarInt(a.z0);
                    b.writeVarInt(a.x1);
                    b.writeVarInt(a.z1);
                },
                b -> new Ask(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: borders, rivers by width, roads and Annal seats for the queried box. */
    public record Answer(int x0, int z0, int x1, int z1, BorderGrid borders, List<StreamLine> streams,
                         List<RoadLine> roads, List<SeatMark> seats) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = payloadType("fantasy_overlay");
        public static final Answer EMPTY = new Answer(0, 0, 0, 0, BorderGrid.EMPTY, List.of(), List.of(), List.of());

        public static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of(
                (b, a) -> {
                    b.writeVarInt(a.x0);
                    b.writeVarInt(a.z0);
                    b.writeVarInt(a.x1);
                    b.writeVarInt(a.z1);
                    b.writeVarInt(a.borders.x0());
                    b.writeVarInt(a.borders.z0());
                    b.writeVarInt(a.borders.step());
                    b.writeVarInt(a.borders.side());
                    b.writeByteArray(a.borders.ids());
                    b.writeVarInt(a.streams.size());
                    for (StreamLine s : a.streams) {
                        int m = Math.min(s.points(), MAX_POINTS);
                        b.writeVarInt(m);
                        b.writeByte(s.maxWidth());
                        for (int i = 0; i < m; i++) {
                            b.writeVarInt(s.xzw()[i * 3]);
                            b.writeVarInt(s.xzw()[i * 3 + 1]);
                            b.writeByte(s.xzw()[i * 3 + 2]);
                        }
                    }
                    b.writeVarInt(a.roads.size());
                    for (RoadLine r : a.roads) {
                        int m = Math.min(r.points(), MAX_POINTS);
                        b.writeVarInt(m);
                        b.writeBoolean(r.dotted());
                        for (int i = 0; i < m; i++) {
                            b.writeVarInt(r.xz()[i * 2]);
                            b.writeVarInt(r.xz()[i * 2 + 1]);
                        }
                    }
                    b.writeVarInt(a.seats.size());
                    for (SeatMark s : a.seats) {
                        b.writeVarInt(s.x());
                        b.writeVarInt(s.z());
                        b.writeByte(s.kind().ordinal());
                        b.writeUtf(s.name(), 128);
                    }
                },
                b -> {
                    int x0 = b.readVarInt(), z0 = b.readVarInt(), x1 = b.readVarInt(), z1 = b.readVarInt();
                    int bx0 = b.readVarInt(), bz0 = b.readVarInt();
                    int step = Math.max(1, b.readVarInt());
                    int side = Mth.clamp(b.readVarInt(), 0, FantasyPlate.MAX_BORDER_SIDE);
                    byte[] ids = b.readByteArray(FantasyPlate.MAX_BORDER_SIDE * FantasyPlate.MAX_BORDER_SIDE);
                    BorderGrid borders = new BorderGrid(bx0, bz0, step, side, ids);

                    int ns = Mth.clamp(b.readVarInt(), 0, MAX_STREAMS);
                    List<StreamLine> streams = new ArrayList<>(ns);
                    for (int i = 0; i < ns; i++) {
                        int m = Mth.clamp(b.readVarInt(), 0, MAX_POINTS);
                        int maxW = Mth.clamp(b.readByte() & 0xFF, 1, 6);
                        int[] xzw = new int[m * 3];
                        for (int j = 0; j < m; j++) {
                            xzw[j * 3] = b.readVarInt();
                            xzw[j * 3 + 1] = b.readVarInt();
                            xzw[j * 3 + 2] = Mth.clamp(b.readByte() & 0xFF, 1, 6);
                        }
                        if (m >= 2) streams.add(new StreamLine(xzw, maxW));
                    }

                    int nr = Mth.clamp(b.readVarInt(), 0, MAX_ROADS);
                    List<RoadLine> roads = new ArrayList<>(nr);
                    for (int i = 0; i < nr; i++) {
                        int m = Mth.clamp(b.readVarInt(), 0, MAX_POINTS);
                        boolean dotted = b.readBoolean();
                        int[] xz = new int[m * 2];
                        for (int j = 0; j < m; j++) {
                            xz[j * 2] = b.readVarInt();
                            xz[j * 2 + 1] = b.readVarInt();
                        }
                        if (m >= 2) roads.add(new RoadLine(xz, dotted));
                    }

                    int nk = Mth.clamp(b.readVarInt(), 0, MAX_SEATS);
                    List<SeatMark> seats = new ArrayList<>(nk);
                    for (int i = 0; i < nk; i++) {
                        int sx = b.readVarInt(), sz = b.readVarInt();
                        SeatKind kind = SeatKind.byOrdinal(b.readByte() & 0xFF);
                        String name = b.readUtf(128);
                        seats.add(new SeatMark(sx, sz, kind, name));
                    }
                    return new Answer(x0, z0, x1, z1, borders, List.copyOf(streams), List.copyOf(roads), List.copyOf(seats));
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) answer(p, msg);
                }))
                .playToClient(Answer.TYPE, Answer.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onAnswer.accept(msg)));
    }

    private static void answer(ServerPlayer player, Ask ask) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        Long last = ASKED.get(player.getUUID());
        if (last != null && now - last < EVERY_TICKS && now >= last) return;
        ASKED.put(player.getUUID(), now);
        PacketDistributor.sendToPlayer(player, collect(level, ask));
    }

    static Answer collect(ServerLevel level, Ask ask) {
        if (level.dimension() != Level.OVERWORLD) return Answer.EMPTY;
        int minX = Math.min(ask.x0(), ask.x1()), maxX = Math.max(ask.x0(), ask.x1());
        int minZ = Math.min(ask.z0(), ask.z1()), maxZ = Math.max(ask.z0(), ask.z1());
        int cx = minX + (maxX - minX) / 2, cz = minZ + (maxZ - minZ) / 2;
        int halfX = Math.min(MAX_SPAN / 2, Math.max(128, (maxX - minX) / 2));
        int halfZ = Math.min(MAX_SPAN / 2, Math.max(128, (maxZ - minZ) / 2));
        int x0 = cx - halfX, x1 = cx + halfX, z0 = cz - halfZ, z1 = cz + halfZ;

        BorderGrid borders = borders(level, x0, z0, x1, z1);
        Drainage.Planned planned = Drainage.now();
        double tol = Math.max(8.0, Math.max(x1 - x0, z1 - z0) / 180.0);
        List<StreamLine> streams = planned == null ? List.of()
                : FantasyPlate.extractStreams(planned.plan(), x0, z0, x1, z1, tol, MAX_STREAMS);

        AtlasRoads.Snapshot roadSnap = ExileServices.atlasRoads().inBounds(level.getServer(), x0, z0, x1, z1);
        List<RoadLine> roads = new ArrayList<>();
        for (AtlasRoads.Line line : roadSnap.roads()) {
            if (roads.size() >= MAX_ROADS) break;
            int[] simp = FantasyPlate.simplifyRoad(line.xz(), Math.max(6.0, tol * 0.75));
            if (simp.length >= 4) roads.add(new RoadLine(simp, line.dotted()));
        }

        List<SeatMark> seats = collectSeats(roadSnap.towns(), x0, z0, x1, z1);
        return new Answer(x0, z0, x1, z1, borders, streams, List.copyOf(roads), seats);
    }

    /** Samples already-known region keys across the view window without ever blocking the server tick. */
    private static BorderGrid borders(ServerLevel level, int x0, int z0, int x1, int z1) {
        Geography geo = Places.of(level);
        if (geo == null) return BorderGrid.EMPTY;
        Regions regions = geo.regions();
        int span = Math.max(x1 - x0, z1 - z0);
        int side = FantasyPlate.MAX_BORDER_SIDE;
        int step = Math.max(32, Mth.positiveCeilDiv(span, side));
        int ox = Math.floorDiv(x0, step) * step;
        int oz = Math.floorDiv(z0, step) * step;
        byte[] ids = new byte[side * side];
        Map<Region.Key, Integer> local = new HashMap<>();
        for (int row = 0; row < side; row++) {
            int bz = oz + row * step + step / 2;
            for (int col = 0; col < side; col++) {
                int bx = ox + col * step + step / 2;
                Region.Key key = regions.known(bx, bz);
                if (key == null || key.equals(Regions.BOUNDARY_SEAS)) continue;
                Integer id = local.get(key);
                if (id == null) {
                    if (local.size() >= 255) continue;
                    id = local.size() + 1;
                    local.put(key, id);
                }
                ids[row * side + col] = (byte) id.intValue();
            }
        }
        return local.size() < 2 ? BorderGrid.EMPTY : new BorderGrid(ox, oz, step, side, ids);
    }

    /** Combines Annal's history sites with live towns (deduplicating towns that stand on their seat). */
    private static List<SeatMark> collectSeats(List<AtlasRoads.Town> towns, int x0, int z0, int x1, int z1) {
        List<SeatMark> out = new ArrayList<>();
        for (AtlasRoads.Town t : towns) {
            if (out.size() >= MAX_SEATS) break;
            out.add(new SeatMark(t.x(), t.z(), SeatKind.forPeople(t.people()), t.name()));
        }
        for (RealmSites.Placed placed : ExileServices.realmSites().sites()) {
            if (out.size() >= MAX_SEATS) break;
            int sx = placed.at().x(), sz = placed.at().z();
            if (sx < x0 || sx > x1 || sz < z0 || sz > z1) continue;
            SeatKind kind = seatKind(placed.site());
            if (kind == null) continue;
            if (placed.site().standing() && placed.site().settlement() && nearLiveTown(towns, sx, sz)) {
                continue; // the live town mark already shows this seat with its current population size
            }
            out.add(new SeatMark(sx, sz, kind, placed.name()));
        }
        return List.copyOf(out);
    }

    private static boolean nearLiveTown(List<AtlasRoads.Town> towns, int x, int z) {
        for (AtlasRoads.Town t : towns) {
            long dx = t.x() - x, dz = t.z() - z;
            if (dx * dx + dz * dz <= 160L * 160L) return true;
        }
        return false;
    }

    private static SeatKind seatKind(Site site) {
        if (!site.standing()) {
            return site.settlement() ? SeatKind.DELVE : null;
        }
        return switch (site.kind()) {
            case SEAT -> SeatKind.TOWN;
            case HAMLET -> SeatKind.HAMLET;
            case SHRINE, ORDER_HOUSE -> SeatKind.SHRINE;
            case WATCHTOWER -> SeatKind.TOWER;
            default -> null;
        };
    }
}
