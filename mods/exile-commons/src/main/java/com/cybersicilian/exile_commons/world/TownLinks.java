package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * The links Commons keeps between towns (#171): opened when two towns in one dimension come within reach of the
 * best kind they could have, then planned and built every day by {@link Transport}, and saved with the settlements.
 * Towns of one realm are joined whatever the distance (Ian, 2026-12-03): each feeds the town its realm's
 * {@link FeederTree} names, nearer the capital, by a realm road the nearer town builds ({@link Transport.Link#trunk}).
 * Other mods read them through {@link SettlementData#links()} (Legends' roads send travelers along the ones in range).
 */
public final class TownLinks {
    /** The realms over the towns; Legends' while a world with a history is open ({@code realm/RealmRoads}). */
    public static TownRealms realms = TownRealms.NONE;
    /** The act that gates trains; Commons has no act source yet, so links stop at roads and rivers. */
    static final int ACT = 0;
    /** The profession whose people lay roads. */
    static final String BUILDER = "builder";

    private TownLinks() {
    }

    /** Key for the pair, the same whichever way round: the two ids in order. */
    static String key(UUID a, UUID b) {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    /** What went along the links on the last daily step, for the economy's web view (docs/economy.md). */
    static volatile List<TownTrade.Shipment> lastHaul = List.of();

    /** The goods that went along the links on the last daily step. */
    public static List<TownTrade.Shipment> lastHaul() {
        return lastHaul;
    }

    /** The daily step: open new links, drop those whose towns are gone, plan and build the rest. */
    static void step(SettlementData data, Map<String, Transport.Link> links) {
        List<TownTrade.Shipment> hauled = new ArrayList<>();
        List<SettlementData.Town> towns = new ArrayList<>();
        data.towns().forEach(towns::add);
        links.values().removeIf(l -> data.town(l.a).isEmpty() || data.town(l.b).isEmpty());
        Map<String, UUID> trunks = trunks(data);
        for (int i = 0; i < towns.size(); i++) {
            for (int j = i + 1; j < towns.size(); j++) {
                SettlementData.Town a = towns.get(i), b = towns.get(j);
                if (!a.dimension.equals(b.dimension)) continue;
                Transport.Ends ends = new Transport.Ends(a.settlement.tier, a.settlement.features,
                        b.settlement.tier, b.settlement.features, ACT, false);
                String key = key(a.settlement.id, b.settlement.id);
                UUID toward = trunks.get(key); // the end nearer the realm's capital, on a realm road
                Transport.Link link = links.get(key);
                if (link == null) {
                    // Counted on the ground the map stands for: the overworld is a sphere's map (#1617).
                    double straight = distance(a, b);
                    link = toward == null ? Transport.open(a.settlement.id, b.settlement.id, straight, ends)
                            : Transport.trunk(toward, toward.equals(a.settlement.id) ? b.settlement.id : a.settlement.id,
                            straight);
                    if (link == null) continue;
                    links.put(key, link);
                }
                boolean wasTrunk = link.trunk;
                link.trunk = toward != null;
                if (wasTrunk && Transport.idle(link, ends)) { // a realm road the realm no longer wants, never begun
                    links.remove(key);
                    continue;
                }
                SettlementData.Town from = link.a.equals(a.settlement.id) ? a : b;
                Transport.day(link, ends, builders(from), from.settlement.market);
                // the realms' law on the roads (docs/realms.md R3): free, tolled or shut each way; free with no history
                // towns the economy's database runs trade by its caravans (docs/economy.md § What runs where)
                if (Settlement.SIMULATED.test(a.settlement) && Settlement.SIMULATED.test(b.settlement)) continue;
                hauled.addAll(TownTrade.haul(link, stall(a), stall(b), DailyTick.goods, TownTrade.law()));
            }
        }
        lastHaul = List.copyOf(hauled);
    }

    /**
     * The realm roads wanted today: for each feed of every realm's tree, the pair's key and the town nearer the
     * capital. Feeds between dimensions are left out (realms hold the overworld).
     */
    static Map<String, UUID> trunks(SettlementData data) {
        Map<String, UUID> out = new HashMap<>();
        List<FeederTree.Group<UUID>> groups = realms.realms(data);
        if (groups.isEmpty()) return out;
        for (FeederTree.Feed<UUID> f : FeederTree.feeds(groups, (x, y) -> distance(data.town(x), data.town(y)))) {
            Optional<SettlementData.Town> from = data.town(f.from()), to = data.town(f.to());
            if (from.isEmpty() || to.isEmpty() || !from.get().dimension.equals(to.get().dimension)) continue;
            out.put(key(f.from(), f.to()), f.to());
        }
        return out;
    }

    private static double distance(Optional<SettlementData.Town> a, Optional<SettlementData.Town> b) {
        if (a.isEmpty() || b.isEmpty() || !a.get().dimension.equals(b.get().dimension)) return Double.POSITIVE_INFINITY;
        return distance(a.get(), b.get());
    }

    /** Straight distance between two towns of one dimension, on the ground the map stands for. */
    private static double distance(SettlementData.Town a, SettlementData.Town b) {
        return ExileServices.surface(a.dimension).distance(a.center.getX(), a.center.getZ(), b.center.getX(),
                b.center.getZ());
    }

    private static TownTrade.Stall stall(SettlementData.Town t) {
        return new TownTrade.Stall(t.settlement.id, t.settlement.market, t.settlement::target);
    }

    private static int builders(SettlementData.Town t) {
        int n = 0;
        for (Townsperson p : t.settlement.people) if (BUILDER.equals(p.profession)) n++;
        return n;
    }

    static ListTag write(Map<String, Transport.Link> links) {
        ListTag list = new ListTag();
        for (Transport.Link l : links.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("a", l.a);
            c.putUUID("b", l.b);
            c.putInt("length", l.length);
            c.putString("built", l.built.name());
            if (l.building != null) c.putString("building", l.building.name());
            c.putDouble("laid", l.laid);
            if (l.route != null) c.putIntArray("route", l.route.flat());
            if (!l.paved.isEmpty()) c.putLongArray("paved", l.paved.toLongArray());
            if (l.charted) c.putBoolean("charted", true);
            if (l.trunk) c.putBoolean("trunk", true);
            if (l.sea) c.putBoolean("sea", true);
            if (l.surveyed) c.putBoolean("surveyed", true);
            if (l.owed != 0) c.putLong("owed", l.owed);
            list.add(c);
        }
        return list;
    }

    static void read(ListTag list, Map<String, Transport.Link> into) {
        for (Tag raw : list) {
            CompoundTag c = (CompoundTag) raw;
            if (!c.hasUUID("a") || !c.hasUUID("b")) continue;
            Transport.Link l = new Transport.Link(c.getUUID("a"), c.getUUID("b"), c.getInt("length"));
            l.built = kind(c.getString("built"), Transport.Kind.TRAIL);
            l.building = c.contains("building") ? kind(c.getString("building"), null) : null;
            l.laid = c.getDouble("laid");
            l.route = Route.fromFlat(c.getIntArray("route"));
            if (l.route != null) {
                l.paved.or(java.util.BitSet.valueOf(c.getLongArray("paved")));
                l.charted = c.getBoolean("charted");
            }
            l.owed = c.getLong("owed");
            l.trunk = c.getBoolean("trunk");
            l.sea = c.getBoolean("sea");
            l.surveyed = c.getBoolean("surveyed"); // links saved before #1950 are read for open sea again
            into.put(key(l.a, l.b), l);
        }
    }

    private static Transport.Kind kind(String name, Transport.Kind fallback) {
        if ("RAIL".equals(name)) return Transport.Kind.ROAD; // towns lay no rails since 1 Dec 2026: a rail link is a road
        for (Transport.Kind k : Transport.Kind.values()) if (k.name().equals(name)) return k;
        return fallback;
    }
}
