package com.cybersicilian.exile_wilderness.world.gazetteer;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.RegionSurvey;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: one region's gazetteer entry, as the asking player knows it. A region they haven't walked
 * carries only its name ({@code walked} false, everything else empty). Towns are those the player has found or dealt
 * with; {@code unseen} counts the rest. The client keeps the latest in {@link #latest()} for the atlas.
 *
 * The holding, law and trade, and history sections (realms R1 to R6) join this record as those phases land (#1452).
 */
public record RegionReport(int x, int z, String name, String kind, String ring, boolean walked, RegionSurvey land,
                           String peak, int peakY, List<Water> waters, List<RegionTowns.Town> towns, int unseen)
        implements CustomPacketPayload {
    public static final Type<RegionReport> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "region_report"));
    public static final StreamCodec<FriendlyByteBuf, RegionReport> CODEC = StreamCodec.of((buf, r) -> r.write(buf), RegionReport::read);
    private static final RegionSurvey NO_LAND = new RegionSurvey(0, 0, 0, List.of());

    /** A river or lake in the region, and a river's length along its course in blocks (0 for a lake). */
    public record Water(WaterBody.Kind kind, String name, int length) {
    }

    /** The entry for ground the player hasn't walked: its name, and nothing else. */
    static RegionReport unwalked(int x, int z, String name) {
        return new RegionReport(x, z, name, "", "", false, NO_LAND, "", 0, List.of(), List.of(), 0);
    }

    @Override
    public Type<RegionReport> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(x).writeVarInt(z);
        buf.writeUtf(name).writeUtf(kind).writeUtf(ring).writeBoolean(walked);
        buf.writeVarLong(land.area()).writeVarInt(land.low()).writeVarInt(land.high());
        buf.writeCollection(land.ground(), (b, s) -> b.writeEnum(s.ground()).writeVarInt(s.percent()));
        buf.writeUtf(peak).writeVarInt(peakY);
        buf.writeCollection(waters, (b, w) -> b.writeEnum(w.kind()).writeUtf(w.name()).writeVarInt(w.length()));
        buf.writeCollection(towns, (b, t) -> {
            b.writeUtf(t.name()).writeUtf(t.tier()).writeVarInt(t.population()).writeUtf(t.wealth());
            b.writeDouble(t.foodDays()).writeDouble(t.mood()).writeDouble(t.standing());
            b.writeBoolean(t.acquainted()).writeVarInt(t.x()).writeVarInt(t.z());
            b.writeUtf(t.bans()).writeVarInt(t.fencePays());
        });
        buf.writeVarInt(unseen);
    }

    private static RegionReport read(FriendlyByteBuf buf) {
        int x = buf.readVarInt();
        int z = buf.readVarInt();
        String name = buf.readUtf();
        String kind = buf.readUtf();
        String ring = buf.readUtf();
        boolean walked = buf.readBoolean();
        long area = buf.readVarLong();
        int low = buf.readVarInt();
        int high = buf.readVarInt();
        List<RegionSurvey.Share> ground = buf.readList(b -> new RegionSurvey.Share(b.readEnum(Ground.class), b.readVarInt()));
        String peak = buf.readUtf();
        int peakY = buf.readVarInt();
        List<Water> waters = buf.readList(b -> new Water(b.readEnum(WaterBody.Kind.class), b.readUtf(), b.readVarInt()));
        List<RegionTowns.Town> towns = buf.readList(b -> new RegionTowns.Town(b.readUtf(), b.readUtf(), b.readVarInt(),
                b.readUtf(), b.readDouble(), b.readDouble(), b.readDouble(), b.readBoolean(),
                b.readVarInt(), b.readVarInt(), b.readUtf(), b.readVarInt()));
        return new RegionReport(x, z, name, kind, ring, walked, new RegionSurvey(area, low, high, ground), peak, peakY,
                waters, towns, buf.readVarInt());
    }

    private static volatile RegionReport latest;

    /** Client side: the last entry the server sent, or null. */
    public static RegionReport latest() {
        return latest;
    }

    /** Client side: a new entry arrived. */
    static void arrived(RegionReport r) {
        latest = r;
    }

    /** Client side: forget it (the atlas closed, or a new entry was asked for). */
    public static void clear() {
        latest = null;
    }
}
