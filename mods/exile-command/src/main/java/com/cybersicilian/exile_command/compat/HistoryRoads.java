package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_command.role.growth.AnnalSeats;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownLinks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.level.Level;

/**
 * The Annal pre-history's roads as Commons' {@link TownLinks#history} (#3197): each road between two neighbouring
 * living seats ({@link AnnalSeats}) becomes a feed between the overworld towns founded at those seats, toward the
 * one that held more people. A seat's town is the nearest town within {@link #REACH} blocks of the seat, so a road
 * waits until a settlement stands at both ends; Commons then opens it whatever the distance and builds it as it does
 * the realm roads (a worn path, paved and charted once both ends can lay a road, Via Romana's road map with it). A
 * world without seats lays none. Only called once {@code ModList} says Commons is loaded.
 */
public final class HistoryRoads {
    /** A town this near a seat (blocks) is that seat's town: the seat's reach in worldgen and a hub's spread round it. */
    static final int REACH = 256;
    private static final String OVERWORLD = Level.OVERWORLD.location().toString();

    private HistoryRoads() {
    }

    public static void install() {
        TownLinks.history = data -> AnnalSeats.loaded().map(seats -> feeds(seats, data)).orElse(List.of());
    }

    static List<FeederTree.Feed<UUID>> feeds(AnnalSeats seats, SettlementData data) {
        Map<Integer, UUID> towns = new HashMap<>();
        List<FeederTree.Feed<UUID>> out = new ArrayList<>();
        for (AnnalSeats.Road r : seats.roads()) {
            Optional<AnnalSeats.Seat> a = seats.seat(r.a()), b = seats.seat(r.b());
            if (a.isEmpty() || b.isEmpty()) continue;
            UUID ta = towns.computeIfAbsent(r.a(), k -> town(data, a.get())), tb = towns.computeIfAbsent(r.b(), k -> town(data, b.get()));
            if (ta == null || tb == null || ta.equals(tb)) continue;
            boolean toB = b.get().people() > a.get().people() || (b.get().people() == a.get().people() && r.b() < r.a());
            out.add(toB ? new FeederTree.Feed<>(ta, tb) : new FeederTree.Feed<>(tb, ta));
        }
        return out;
    }

    /** The overworld town nearest the seat within {@link #REACH}, or null (a map value of null is not kept). */
    private static UUID town(SettlementData data, AnnalSeats.Seat seat) {
        UUID best = null;
        long bestD = (long) REACH * REACH;
        for (SettlementData.Town t : data.towns()) {
            if (!t.dimension.equals(OVERWORLD)) continue;
            long dx = t.center.getX() - seat.x(), dz = t.center.getZ() - seat.z(), d = dx * dx + dz * dz;
            if (d <= bestD) {
                bestD = d;
                best = t.settlement.id;
            }
        }
        return best;
    }
}
