package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_command.ExileCommand;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client (#2440, #753): the town layer and town page of the post's strategy bar. Its work stations, each with
 * the hand working it (an entity id, -1 for none) and how it stands; its typed rooms with their floors' boxes and the
 * free bedrooms; its figures (people against beds, mood, safety, treasury, tier and what the next one lacks); and its
 * production chain readout (made, used, stock, makers, market volume and constraints). Sent on open and every 40 ticks while a view is open.
 */
public record TownView(List<Station> stations, List<Room> rooms, Figures figures, List<Good> goods)
        implements CustomPacketPayload {
    public static final Type<TownView> TYPE = new Type<>(ExileCommand.id("town_view"));
    public static final TownView NONE = new TownView(List.of(), List.of(), Figures.NONE, List.of());
    static final int MAX = 128;
    // A full market can have more lines than the town has rooms. Bound it independently.
    static final int MAX_GOODS = 256;
    public static final StreamCodec<FriendlyByteBuf, TownView> CODEC = StreamCodec.of(TownView::write, TownView::read);

    public TownView(List<Station> stations, List<Room> rooms, Figures figures) {
        this(stations, rooms, figures, List.of());
    }

    /** How a station stands: worked, its hand short of inputs, or nobody at it. */
    public enum State { WORKED, SHORT, IDLE }

    public record Station(BlockPos at, int hand, State state) {}

    /** A typed room ({@code type} is Commons' room id) and whether it is a bedroom nobody sleeps in. */
    public record Room(String type, BlockPos min, BlockPos max, boolean freeBed) {}

    /** One row of the goods chain readout (rates in tenths of a unit per day, #753). */
    public record Good(String id, int madeTenths, int usedTenths, int stock, int makers, long traded,
                       SupplyCause cause, String subject, int supply, int shortDays, int metPercent) {
        public int netTenths() { return madeTenths - usedTenths; }
    }

    /**
     * People and free bedrooms, mood (0 to 100, -1 unknown), safety (0 to 100, -1 unknown), treasury in copper,
     * the tier's id, the next tier's id ("" at the top) and what it lacks: {@code lacksPeople} more people, and the
     * features (mill, smithy) still to build.
     */
    public record Figures(int people, int freeBeds, int mood, int safety, long treasury, String tier, String next,
                          int lacksPeople, List<String> lacks) {
        public static final Figures NONE = new Figures(0, 0, -1, -1, 0L, "", "", 0, List.of());

        public Figures(int people, int freeBeds, int mood, String tier, String next, int lacksPeople, List<String> lacks) {
            this(people, freeBeds, mood, -1, 0L, tier, next, lacksPeople, lacks);
        }
    }

    @Override
    public Type<TownView> type() {
        return TYPE;
    }

    private static void write(FriendlyByteBuf b, TownView v) {
        List<Station> s = v.stations.subList(0, Math.min(MAX, v.stations.size()));
        b.writeVarInt(s.size());
        for (Station st : s) {
            b.writeBlockPos(st.at());
            b.writeVarInt(st.hand() + 1);
            b.writeEnum(st.state());
        }
        List<Room> r = v.rooms.subList(0, Math.min(MAX, v.rooms.size()));
        b.writeVarInt(r.size());
        for (Room room : r) {
            b.writeUtf(room.type(), 32);
            b.writeBlockPos(room.min());
            b.writeBlockPos(room.max());
            b.writeBoolean(room.freeBed());
        }
        Figures f = v.figures;
        b.writeVarInt(f.people());
        b.writeVarInt(f.freeBeds());
        b.writeVarInt(f.mood() + 1);
        b.writeVarInt(f.safety() + 1);
        b.writeVarLong(f.treasury());
        b.writeUtf(f.tier(), 32);
        b.writeUtf(f.next(), 32);
        b.writeVarInt(f.lacksPeople());
        b.writeVarInt(Math.min(8, f.lacks().size()));
        for (String l : f.lacks().subList(0, Math.min(8, f.lacks().size()))) b.writeUtf(l, 32);
        List<Good> g = v.goods.subList(0, Math.min(MAX_GOODS, v.goods.size()));
        b.writeVarInt(g.size());
        for (Good good : g) {
            b.writeUtf(good.id(), 48);
            b.writeVarInt(good.madeTenths());
            b.writeVarInt(good.usedTenths());
            b.writeVarInt(good.stock());
            b.writeVarInt(good.makers());
            b.writeVarLong(good.traded());
            b.writeEnum(good.cause());
            b.writeUtf(good.subject(), 64);
            b.writeVarInt(good.supply());
            b.writeVarInt(good.shortDays());
            b.writeByte(good.metPercent());
        }
    }

    private static TownView read(FriendlyByteBuf b) {
        int n = cap(b.readVarInt(), MAX);
        List<Station> stations = new ArrayList<>(n);
        for (int i = 0; i < n; i++) stations.add(new Station(b.readBlockPos(), b.readVarInt() - 1, b.readEnum(State.class)));
        n = cap(b.readVarInt(), MAX);
        List<Room> rooms = new ArrayList<>(n);
        for (int i = 0; i < n; i++) rooms.add(new Room(b.readUtf(32), b.readBlockPos(), b.readBlockPos(), b.readBoolean()));
        int people = b.readVarInt(), free = b.readVarInt(), mood = b.readVarInt() - 1, safety = b.readVarInt() - 1;
        long treasury = b.readVarLong();
        String tier = b.readUtf(32), next = b.readUtf(32);
        int lacksPeople = b.readVarInt();
        n = cap(b.readVarInt(), 8);
        List<String> lacks = new ArrayList<>(n);
        for (int i = 0; i < n; i++) lacks.add(b.readUtf(32));
        n = cap(b.readVarInt(), MAX_GOODS);
        List<Good> goods = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            goods.add(new Good(b.readUtf(48), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarLong(),
                    b.readEnum(SupplyCause.class), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readByte()));
        }
        return new TownView(List.copyOf(stations), List.copyOf(rooms),
                new Figures(people, free, mood, safety, treasury, tier, next, lacksPeople, List.copyOf(lacks)),
                List.copyOf(goods));
    }

    private static int cap(int n, int max) {
        if (n < 0 || n > max) throw new IllegalArgumentException("town view list of " + n);
        return n;
    }
}
