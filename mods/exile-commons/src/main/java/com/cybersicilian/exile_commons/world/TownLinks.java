package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * The links Commons keeps between towns (#171): opened when two towns in one dimension come within reach of the
 * best kind they could have, then planned and built every day by {@link Transport}, and saved with the settlements.
 * Other mods read them through {@link SettlementData#links()} (Legends' roads send travelers along the ones in range).
 */
public final class TownLinks {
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

    /** The daily step: open new links, drop those whose towns are gone, plan and build the rest. */
    static void step(SettlementData data, Map<String, Transport.Link> links) {
        List<SettlementData.Town> towns = new ArrayList<>();
        data.towns().forEach(towns::add);
        links.values().removeIf(l -> data.town(l.a).isEmpty() || data.town(l.b).isEmpty());
        for (int i = 0; i < towns.size(); i++) {
            for (int j = i + 1; j < towns.size(); j++) {
                SettlementData.Town a = towns.get(i), b = towns.get(j);
                if (!a.dimension.equals(b.dimension)) continue;
                Transport.Ends ends = new Transport.Ends(a.settlement.tier, a.settlement.features,
                        b.settlement.tier, b.settlement.features, ACT, false);
                String key = key(a.settlement.id, b.settlement.id);
                Transport.Link link = links.get(key);
                if (link == null) {
                    // Counted on the ground the map stands for: the overworld is a sphere's map (#1617).
                    double straight = ExileServices.surface(a.dimension).distance(a.center.getX(), a.center.getZ(),
                            b.center.getX(), b.center.getZ());
                    link = Transport.open(a.settlement.id, b.settlement.id, straight, ends);
                    if (link == null) continue;
                    links.put(key, link);
                }
                SettlementData.Town from = link.a.equals(a.settlement.id) ? a : b;
                Transport.day(link, ends, builders(from), from.settlement.market);
                // the realms' law on the roads (docs/realms.md R3): free, tolled or shut each way; free with no history
                TownTrade.haul(link, stall(a), stall(b), DailyTick.goods, TownTrade.law());
            }
        }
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
            into.put(key(l.a, l.b), l);
        }
    }

    private static Transport.Kind kind(String name, Transport.Kind fallback) {
        if ("RAIL".equals(name)) return Transport.Kind.ROAD; // towns lay no rails since 1 Dec 2026: a rail link is a road
        for (Transport.Kind k : Transport.Kind.values()) if (k.name().equals(name)) return k;
        return fallback;
    }
}
