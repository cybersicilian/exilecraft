package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.RoadGrade;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * The links Commons keeps between towns (#171): opened when two towns in one dimension come within reach of the
 * best kind they could have, then planned and built every day by {@link Transport}, and saved with the settlements.
 * Towns of one realm are joined whatever the distance (Ian, 2026-12-03): each feeds the town its realm's
 * {@link FeederTree} names, nearer the capital, by a realm road the nearer town builds ({@link Transport.Link#trunk}).
 * Outside a realm, towns in the same mapped region feed their own chief. Between realms, links open only by reach (Ian's card, 2026-12-05: "By reach only"), except
 * along the generated settlements' tree of {@link #hubs} (#2699): a hamlet or steading feeds its nearest hub and a hub
 * the next hub toward the Foundry, as realm roads do, whatever the distance.
 * Other mods read them through {@link SettlementData#links()} (Legends' roads send travelers along the ones in range).
 */
public final class TownLinks {
    /** The realms over the towns; Legends' while a world with a history is open ({@code realm/RealmRoads}). */
    public static TownRealms realms = TownRealms.NONE;
    /**
     * The generated settlements' tree (#2699, docs/worldgen.md § Paths): each hub's group of the hamlets and steadings
     * nearest it, under the hub nearest the Foundry; Exile Command's {@code compat/SettlementHubs}. Read after the realms:
     * a town a realm holds keeps the realm's roads and lays none of these.
     */
    public static TownRealms hubs = TownRealms.NONE;
    /**
     * Roads the world's history laid (#3197): each feed joins the founded towns at two neighbouring living seats of the
     * Annal pre-history, {@code to} the one that held more people; Exile Command's {@code compat/HistoryRoads}. Read
     * after the realms and before {@link #hubs}: a town a realm holds keeps the realm's roads and lays none of these.
     */
    public static Function<SettlementData, List<FeederTree.Feed<UUID>>> history = data -> List.of();
    /** The act that gates trains; Commons has no act source yet, so links stop at roads and rivers. */
    static final int ACT = 0;
    /** The profession whose people lay roads. */
    static final String BUILDER = "builder";
    /** A town puts one hand on its road for every this many townsfolk, when it has fewer builders than that. */
    static final int GANG_PER = 8;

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

    /**
     * The read side of a town's trade (#1926, for the Command Post's trade orders): its links, either end. Today's flows
     * are {@link #flowsOf}, its keep levels {@code Settlement.keeps} and their setter {@code Settlement.setKeep}.
     */
    public static List<Transport.Link> linksOf(SettlementData data, UUID town) {
        List<Transport.Link> out = new ArrayList<>();
        for (Transport.Link l : data.links()) if (l.a.equals(town) || l.b.equals(town)) out.add(l);
        return out;
    }

    /**
     * What went to or from {@code town} along its links on the last daily step. A town the economy's database runs
     * trades by its caravans there, which this doesn't list.
     */
    public static List<TownTrade.Shipment> flowsOf(UUID town) {
        List<TownTrade.Shipment> out = new ArrayList<>();
        for (TownTrade.Shipment s : lastHaul) if (s.from().equals(town) || s.to().equals(town)) out.add(s);
        return out;
    }

    /** The daily step: open new links, drop those whose towns are gone, plan and build the rest. */
    static void step(SettlementData data, Map<String, Transport.Link> links) {
        step(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer(), data, links);
    }

    /** The daily step with explicit server context for announcing finished links. */
    static void step(@javax.annotation.Nullable net.minecraft.server.MinecraftServer server,
            SettlementData data, Map<String, Transport.Link> links) {
        step(server,data,links,-1);
    }

    static void step(@javax.annotation.Nullable net.minecraft.server.MinecraftServer server,
            SettlementData data,Map<String,Transport.Link> links,long day) {
        List<TownTrade.Shipment> hauled = new ArrayList<>();
        List<SettlementData.Town> towns = new ArrayList<>();
        // An export may spend the same units a keeper counted on a shelf. Record
        // the net draw once across all links, including goods received in transit.
        Map<SettlementData.Town, Map<String, Long>> backed = new HashMap<>();
        for (var town : data.towns()) {
            towns.add(town);
            var held = town.shelves.beforeWork(town.settlement.market.stockView(), good -> true);
            if (!held.isEmpty()) backed.put(town, held);
        }
        links.values().removeIf(l -> data.town(l.a).isEmpty() || data.town(l.b).isEmpty());
        Map<String, UUID> trunks = trunks(server, data);
        for (int i = 0; i < towns.size(); i++) {
            for (int j = i + 1; j < towns.size(); j++) {
                SettlementData.Town a = towns.get(i), b = towns.get(j);
                if (!a.dimension.equals(b.dimension)) continue;
                String key = key(a.settlement.id, b.settlement.id);
                UUID toward = trunks.get(key); // the end nearer the realm's capital, on a realm road
                Transport.Ends ends = ends(a, b, toward);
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
                if (link.trunk && from.settlement.tier == Tier.HAMLET) {
                    // A former local link may have the hamlet first. Keep route, progress and debts in their saved order.
                    SettlementData.Town other = from == a ? b : a;
                    if (other.settlement.tier != Tier.HAMLET) from = other;
                }
                // Between two towns the economy's database runs, it plans and builds the link and EconomyLink reads
                // how far back (#2326); here it is only opened and paved. It also runs their trade, by its caravans
                // (docs/economy.md § What runs where).
                boolean database = Settlement.SIMULATED.test(a.settlement) && Settlement.SIMULATED.test(b.settlement);
                if (database) continue;
                com.cybersicilian.exile_commons.town.Transport.Kind was = link.built;
                Transport.day(link, ends, builders(from), from.settlement.market);
                if (link.built != was) TownCrier.linkBuilt(server, a, b, link.built);
                // the realms' law on the roads (docs/realms.md R3): free, tolled or shut each way; free with no history
                if(link.sea && day>=0 && server!=null && CountingHouse.local()) {
                    var level=DailyTick.level(server,a.dimension);
                    boolean storm=level.isPresent() && level.get().getDayTime()/24000L==day && level.get().isThundering();
                    hauled.addAll(com.cybersicilian.exile_commons.economy.trade.SeaPassage.haul(link,stall(a),stall(b),
                        DailyTick.goods,TownTrade.law(),day,server.overworld().getSeed(),storm));
                } else hauled.addAll(TownTrade.haul(link, stall(a), stall(b), DailyTick.goods, TownTrade.law()));
            }
        }
        backed.forEach((town, held) -> town.shelves.afterWork(held, town.settlement.market.stockView()));
        lastHaul = List.copyOf(hauled);
    }

    /**
     * What the two towns can do. On a feed (a realm road, the history's or the settlement tree's), the town it feeds
     * toward builds the road, so its tier stands for both ends: a hub paves the road to its hamlets and steadings at once
     * instead of leaving a footpath until the hamlet grows into a village (Ian, 2026-12-11, #2745: "pave the roads
     * now"). Each end keeps its own buildings, so a dock or a station still wants both.
     */
    static Transport.Ends ends(SettlementData.Town a, SettlementData.Town b, UUID toward) {
        Tier tierA = a.settlement.tier;
        Tier tierB = b.settlement.tier;
        if (toward != null) {
            boolean inwardA = toward.equals(a.settlement.id);
            Tier builder = inwardA ? tierA : tierB;
            if (builder == Tier.HAMLET) builder = inwardA ? tierB : tierA;
            tierA = builder;
            tierB = builder;
        }
        return new Transport.Ends(tierA, a.settlement.features, tierB, b.settlement.features, ACT, false);
    }

    /**
     * The realm and regional roads wanted today, then the history's ({@link #history}), then the settlement tree's ({@link #hubs}): for each feed, the pair's key and the
     * town nearer the capital. Feeds between dimensions are left out (realms hold the overworld), and so are the tree's
     * feeds from a town a realm holds.
     */
    static Map<String, UUID> trunks(@javax.annotation.Nullable net.minecraft.server.MinecraftServer server,
                                    SettlementData data) {
        Map<String, UUID> out = new HashMap<>();
        List<FeederTree.Group<UUID>> groups = realms.realms(data);
        Set<UUID> held = new HashSet<>();
        groups.forEach(g -> members(g, held));
        feeds(data, groups, Set.of(), out);
        // The live realms cover only surveyed holdings. Elsewhere keep local roads even without a generated hub.
        // Geography supplies known keys without forcing generation. Pending regions join on a later dawn.
        if (server != null) {
            feeds(data, RegionalRoads.unheld(data.towns(), held, t -> DailyTick.level(server, t.dimension)
                    .flatMap(level -> ExileServices.lands().regionAt(level, t.center))), Set.of(), out);
        }
        for (FeederTree.Feed<UUID> f : history.apply(data)) {
            Optional<SettlementData.Town> from = data.town(f.from()), to = data.town(f.to());
            if (held.contains(f.from()) || from.isEmpty() || to.isEmpty() || !from.get().dimension.equals(to.get().dimension)) continue;
            out.putIfAbsent(key(f.from(), f.to()), f.to());
        }
        feeds(data, hubs.realms(data), held, out);
        return out;
    }

    private static void feeds(SettlementData data, List<FeederTree.Group<UUID>> groups, Set<UUID> skip, Map<String, UUID> out) {
        if (groups.isEmpty()) return;
        for (FeederTree.Feed<UUID> f : FeederTree.feeds(groups, (x, y) -> distance(data.town(x), data.town(y)))) {
            Optional<SettlementData.Town> from = data.town(f.from()), to = data.town(f.to());
            if (skip.contains(f.from()) || from.isEmpty() || to.isEmpty() || !from.get().dimension.equals(to.get().dimension)) continue;
            out.putIfAbsent(key(f.from(), f.to()), f.to());
        }
    }

    /** Every town of a group and the groups under it. */
    private static void members(FeederTree.Group<UUID> g, Set<UUID> into) {
        into.addAll(g.members());
        g.parts().forEach(p -> members(p, into));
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
        return TownTrade.stall(t.settlement); // with its keep levels (#1926)
    }

    /**
     * Hands on the town's road: its builders, or a road gang of one per {@link #GANG_PER} townsfolk (at least one) when
     * that is more (Ian's card, 2026-12-05: "Gang scales with size", like the watch). A builder is a market trade
     * (furniture, in a workshop) that a fresh village rarely has, and without one its links stayed trails for good:
     * never paved, charted or walked as roads. Off a feed, hamlets lay no road ({@code Transport.Kind.ROAD} wants a
     * village at both ends); on a feed the end fed toward builds it ({@link #ends}).
     */
    static int builders(SettlementData.Town t) {
        int n = 0;
        for (Townsperson p : t.settlement.people) if (BUILDER.equals(p.profession)) n++;
        int people = t.settlement.people.size();
        return Math.max(n, people == 0 ? 0 : (people + GANG_PER - 1) / GANG_PER);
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
            if (!l.worn.isEmpty()) c.putLongArray("worn", l.worn.toLongArray());
            if (l.charted) c.putBoolean("charted", true);
            if (l.heights != null) c.putIntArray("heights", l.heights);
            if (l.signA != Transport.Link.NO_SIGN) c.putLong("signA", l.signA);
            if (l.signB != Transport.Link.NO_SIGN) c.putLong("signB", l.signB);
            if (l.grade != null) c.putString("roadGrade", l.grade.name());
            if (l.trunk) c.putBoolean("trunk", true);
            if (l.sea) c.putBoolean("sea", true);
            if (l.surveyed) c.putBoolean("surveyed", true);
            if (l.owed != 0) c.putLong("owed", l.owed);
            c.putDouble("terrain", l.terrain);
            if (l.pass) c.putBoolean("pass", true);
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
                l.worn.or(java.util.BitSet.valueOf(c.getLongArray("worn")));
                l.charted = c.getBoolean("charted");
                int[] h = c.getIntArray("heights");
                if (h.length == l.route.size()) l.heights = h;
                if (c.contains("signA")) l.signA = c.getLong("signA");
                if (c.contains("signB")) l.signB = c.getLong("signB");
            }
            l.owed = c.getLong("owed");
            l.grade = RoadGrade.saved(c.getString("roadGrade"), !l.paved.isEmpty());
            l.trunk = c.getBoolean("trunk");
            l.sea = c.getBoolean("sea");
            l.surveyed = c.getBoolean("surveyed"); // links saved before #1950 are read for open sea again
            if (c.contains("terrain")) {
                l.terrain = c.getDouble("terrain");
                l.pass = c.getBoolean("pass");
            } else if (l.charted) {
                Transport.relieve(l, l.heights); // saved before #2206: a charted road's heights are all read
            } else {
                l.surveyed = false; // saved before #2206: surveyed again for its ground
            }
            into.put(key(l.a, l.b), l);
        }
    }

    private static Transport.Kind kind(String name, Transport.Kind fallback) {
        if ("RAIL".equals(name)) return Transport.Kind.ROAD; // towns lay no rails since 1 Dec 2026: a rail link is a road
        for (Transport.Kind k : Transport.Kind.values()) if (k.name().equals(name)) return k;
        return fallback;
    }
}
