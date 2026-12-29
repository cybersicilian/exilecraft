package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Tier;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Links between towns, which townspeople build themselves (Ian, 28 Nov 2026): trails wear in on their own,
 * builders lay roads, river towns run boats, and cities with stations run Create trains. Each kind reaches further,
 * carries more and loses less. Roads are Via Romana roads (Ian, 1 Dec 2026): the world glue (RoadWorks) lays them
 * along {@link Link#route} as {@link Link#nextBlock()} advances and charts the finished road so players can travel
 * it, and a road a player charts between two towns counts as theirs ({@link #charted}). Towns no longer lay
 * minecart rails. A realm road ({@link Link#trunk}, Ian, 2026-12-03) joins two towns of one realm on the way to its
 * capital ({@code world/TownRealms}): it opens and is built whatever its length, and once a road it carries trade the
 * whole way. A link whose route crosses open sea ({@link Link#sea}, #1950) is a sea lane: no road or rails are laid
 * over the water, and boats carry it ({@link Kind#RIVER}) from the day both towns could lay a road, docks or no. Two
 * towns that each keep a quay (a cargo hoist at the water) send barges along their sea lane instead
 * ({@link Kind#BARGE}; calls dashboard csea-2, 2026-12-14): far further, with several times the cargo. This class
 * decides what gets built, how fast, and what it costs.
 */
public final class Transport {
    /**
     * A kind of link, from worst to best. Barges come last so the kinds before them keep their ordinals (the economy
     * database stores one); a barge and a train never contend, since barges run only over sea and trains never do.
     */
    public enum Kind {
        //    tier            act feature            range  cargo/day loss   blocks/builder-day  materials per block
        TRAIL(Tier.HAMLET,    0, null,              384,   8,        0.15,  0,                  Map.of()),
        ROAD(Tier.VILLAGE,    0, null,              768,   32,       0.05,  24,                 Map.of("stone", 0.5)),
        RIVER(Tier.VILLAGE,   0, "dock",            1024,  48,       0.05,  0,                  Map.of()),
        TRAIN(Tier.CITY,      5, "train_station",   4096,  256,      0.0,   12,                 Map.of("ingots", 0.25, "create_parts", 0.02)),
        BARGE(Tier.VILLAGE,   2, "quay",            3072,  160,      0.02,  0,                  Map.of());

        public final Tier minTier;
        public final int minAct;
        /** A building both towns must have (null = none). */
        public final String feature;
        public final double range;
        public final double cargoPerDay;
        public final double loss;
        /** Blocks one builder lays per day; 0 = nothing to build (trails wear in, rivers are already there). */
        public final double blocksPerBuilderDay;
        public final Map<String, Double> materialsPerBlock;

        Kind(Tier minTier, int minAct, String feature, double range, double cargoPerDay, double loss,
             double blocksPerBuilderDay, Map<String, Double> materialsPerBlock) {
            this.minTier = minTier;
            this.minAct = minAct;
            this.feature = feature;
            this.range = range;
            this.cargoPerDay = cargoPerDay;
            this.loss = loss;
            this.blocksPerBuilderDay = blocksPerBuilderDay;
            this.materialsPerBlock = materialsPerBlock;
        }

        public boolean needsBuilding() {
            return blocksPerBuilderDay > 0;
        }
    }

    /** One link between two towns, possibly still being built. */
    public static final class Link {
        public static final int NO_HEIGHT = Integer.MIN_VALUE;
        public static final long NO_SIGN = Long.MIN_VALUE;
        public final UUID a;
        public final UUID b;
        /** Path length in blocks (from the world glue's path finder). */
        public final int length;
        /** The best kind finished end to end. */
        public Kind built = Kind.TRAIL;
        /** The kind under construction, or null. */
        public Kind building;
        /** Blocks of {@link #building} laid so far, from town a outward. */
        public double laid;
        /** The line the road takes on the ground, from town a to town b; null until the world glue sets one. */
        public Route route;
        /** Route points whose road blocks are in the world (the glue lays only in loaded chunks, so gaps fill later). */
        public final java.util.BitSet paved = new java.util.BitSet();
        /** Town paving standard, locked at the first laid segment. Unstarted roads have none yet. */
        public RoadGrade grade;
        /** Route points a trail has worn to a footpath (#2699): one block of dirt path, before any road is laid. */
        public final java.util.BitSet worn = new java.util.BitSet();
        /** The finished road is charted as a Via Romana road, with a signpost at each town. */
        public boolean charted;
        /**
         * Ground height at each route point, read while its chunk was loaded (paving, or a pass that found it loaded);
         * {@link #NO_HEIGHT} where unread. A road is charted from these, so neither end need be loaded with the other.
         */
        public int[] heights;
        /** The signposts at town a's and town b's ends (packed block positions), or {@link #NO_SIGN}. */
        public long signA = NO_SIGN;
        public long signB = NO_SIGN;
        /**
         * A realm road: town b feeds town a on the way to their realm's capital ({@code world/TownRealms}). Built
         * whatever its length, from town a outward, and in range the whole way once it is a road.
         */
        public boolean trunk;
        /**
         * The route crosses open sea ({@code RoutePlanner.crossesSea}, #1950): a sea lane, which boats carry and no
         * builder paves. Set when the route is surveyed ({@link #surveyed}); a road a player charts is never one.
         */
        public boolean sea;
        /** The route has been read for open sea, so {@link #sea} holds. */
        public boolean surveyed;
        /**
         * The tab between the two towns: copper town b owes town a for staples sent on credit (negative when a owes
         * b). Paid down from the debtor's treasury before each day's trade (economy.trade.TownTrade, #1422).
         */
        public long owed;
        /**
         * How much longer the ground makes the way than the flat, 1 or more, and whether it climbs over the snow line
         * ({@link #relief}, #2206). Read with the survey; the economy's caravans go by them.
         */
        public double terrain = 1;
        public boolean pass;

        public Link(UUID a, UUID b, int length) {
            this.a = a;
            this.b = b;
            this.length = length;
        }

        /** Index along the path where builders place the next block, or -1 when nothing is being built. */
        public int nextBlock() {
            return building == null ? -1 : (int) Math.floor(laid);
        }

        public double progress() {
            return building == null ? 1 : Math.min(1, laid / length);
        }

        /** Does this link carry trade and migrants at all? A realm road does once it is a road. */
        public boolean inRange() {
            return length <= built.range || (trunk && built.ordinal() >= Kind.ROAD.ordinal());
        }

        /** Can a link of this kind span it? Any kind can span a realm road. */
        boolean spans(Kind k) {
            return trunk || length <= k.range;
        }
    }

    /** What the towns at each end can do. */
    public record Ends(Tier tierA, Set<String> featuresA, Tier tierB, Set<String> featuresB, int act, boolean riverConnects) {
        boolean allows(Kind k) {
            if (k == Kind.RIVER && !riverConnects) {
                return false;
            }
            return grown(k) && (k.feature == null || (featuresA.contains(k.feature) && featuresB.contains(k.feature)));
        }

        /** Are both towns big enough, and the act far enough on, for this kind (buildings aside)? */
        boolean grown(Kind k) {
            Tier low = tierA.ordinal() < tierB.ordinal() ? tierA : tierB;
            return low.ordinal() >= k.minTier.ordinal() && act >= k.minAct;
        }
    }

    /** Paths wind: a link's length is the straight distance times this (until a path finder measures it). */
    public static final double DETOUR = 1.2;

    private Transport() {
    }

    /**
     * A new link between towns {@code straight} blocks apart, or null when even the best kind they could have now
     * wouldn't reach. It starts as a worn trail ({@link Link#built}); {@link #day} builds it up.
     */
    public static Link open(UUID a, UUID b, double straight, Ends ends) {
        Link link = new Link(a, b, (int) Math.round(straight * DETOUR));
        return link.length <= best(link, ends).range ? link : null;
    }

    /**
     * A realm road from town {@code from} to {@code toward}, the town it feeds on the way to the realm's capital,
     * {@code straight} blocks apart: opened whatever the distance, as a worn trail that {@link #day} builds up from
     * {@code toward}'s end.
     */
    public static Link trunk(UUID toward, UUID from, double straight) {
        Link link = new Link(toward, from, (int) Math.round(straight * DETOUR));
        link.trunk = true;
        return link;
    }

    /**
     * A realm road the realm no longer wants that nothing was ever done on: no road begun, no tab between the towns,
     * and too far apart for any kind the towns could have to open it by reach. It can be dropped.
     */
    public static boolean idle(Link link, Ends ends) {
        if (link.trunk || link.built != Kind.TRAIL || link.building != null || link.owed != 0 || link.charted) {
            return false;
        }
        return link.length > best(link, ends).range;
    }

    /** One day on a link: plan the best kind the ends now allow, and let town a's builders lay it from its market. */
    public static double day(Link link, Ends ends, int builders, Market market) {
        plan(link, ends);
        return build(link, builders, 1.0, market);
    }

    /** The best kind these two towns could have, or the one already built if that's better. */
    public static Kind best(Link link, Ends ends) {
        Kind best = link.built;
        for (Kind k : Kind.values()) {
            if (k.ordinal() > best.ordinal() && allows(link, ends, k) && link.spans(k)) {
                best = k;
            }
        }
        return best;
    }

    /**
     * Can the towns have this kind on this link? Over open sea only boats (#1950): no road or rails are laid over the
     * water, and a sea lane needs no dock, since a boat puts in at any shore. Barges ply a sea lane between two quays,
     * and nowhere else.
     */
    private static boolean allows(Link link, Ends ends, Kind k) {
        if (!link.sea) return k != Kind.BARGE && ends.allows(k);
        if (k == Kind.BARGE) return ends.allows(k);
        return k == Kind.RIVER && ends.grown(k);
    }

    /**
     * Daily planning: start building the best kind the towns can now have. Kinds that need no building
     * (a river with docks at both ends) open at once.
     */
    public static void plan(Link link, Ends ends) {
        if (link.sea && link.building != null) { // found to cross open sea: the builders stop (#1950)
            link.building = null;
            link.laid = 0;
        }
        Kind target = best(link, ends);
        if (target == link.built || target == link.building) {
            return;
        }
        if (!target.needsBuilding()) {
            link.built = target;
            link.building = null;
            link.laid = 0;
            return;
        }
        link.building = target;
        link.laid = 0;
    }

    /**
     * One day of building: {@code builders} townspeople lay blocks, paid from {@code market} (the town that
     * builds). Stops early when materials run out. Returns blocks laid today.
     */
    public static double build(Link link, int builders, double builderOutputFactor, Market market) {
        if (link.building == null || builders <= 0) {
            return 0;
        }
        Kind k = link.building;
        double blocks = Math.min(builders * k.blocksPerBuilderDay * builderOutputFactor, link.length - link.laid);
        for (Map.Entry<String, Double> m : k.materialsPerBlock.entrySet()) {
            if (m.getValue() > 0) {
                blocks = Math.min(blocks, market.stock(m.getKey()) / m.getValue());
            }
        }
        if (blocks <= 0) {
            return 0;
        }
        for (Map.Entry<String, Double> m : k.materialsPerBlock.entrySet()) {
            market.addStock(m.getKey(), -blocks * m.getValue());
        }
        link.laid += blocks;
        if (link.laid >= link.length) {
            link.built = k;
            link.building = null;
            link.laid = 0;
        }
        return blocks;
    }

    /**
     * A road someone charted end to end between the two towns (a player with Via Romana's charting map): the link
     * is a road from today, along that route, and its builders stop laying one of their own.
     */
    public static void charted(Link link, Route route) {
        link.route = route;
        link.charted = true;
        link.sea = false; // the player's road is on the ground, whatever it crosses
        link.surveyed = true;
        link.grade = RoadGrade.PAVED; // player-charted surfaces stay exactly as laid
        link.paved.set(0, route.size());
        if (link.built.ordinal() < Kind.ROAD.ordinal()) link.built = Kind.ROAD;
        if (link.building != null && link.building.ordinal() <= Kind.ROAD.ordinal()) {
            link.building = null;
            link.laid = 0;
        }
    }

    /** Extra way per block climbed or descended per block walked; the most the ground can cost; the snow line. */
    public static final double CLIMB_COST = 4;
    public static final double TERRAIN_MAX = 3;
    public static final int SNOW_LINE = 256;

    /** A route's ground: how much longer it makes the way than the flat, and whether it crosses the snow line. */
    public record Relief(double terrain, boolean pass) {
        public static final Relief FLAT = new Relief(1, false);
    }

    /**
     * The relief of {@code route} given the ground height at each of its points ({@link Link#NO_HEIGHT} where
     * unknown, skipped): 1 plus {@link #CLIMB_COST} times the height gained and lost per block walked, at most
     * {@link #TERRAIN_MAX} (#2206). A road rising one block in eight takes half as long again; the flat costs nothing.
     */
    public static Relief relief(Route route, int[] heights) {
        if (route == null || heights == null || heights.length != route.size()) return Relief.FLAT;
        double climbed = 0, walked = 0;
        boolean pass = false;
        for (int i = 0; i < heights.length; i++) {
            if (heights[i] == Link.NO_HEIGHT) continue;
            pass |= heights[i] >= SNOW_LINE;
            if (i == 0 || heights[i - 1] == Link.NO_HEIGHT) continue;
            climbed += Math.abs(heights[i] - heights[i - 1]);
            walked += Math.hypot(route.x(i) - route.x(i - 1), route.z(i) - route.z(i - 1));
        }
        double terrain = walked <= 0 ? 1 : Math.min(TERRAIN_MAX, 1 + CLIMB_COST * climbed / walked);
        return new Relief(terrain, pass);
    }

    /** Sets a link's {@link Link#terrain} and {@link Link#pass} from the ground heights along its route. */
    public static void relieve(Link link, int[] heights) {
        Relief r = relief(link.route, heights);
        link.terrain = r.terrain();
        link.pass = r.pass();
    }

    // Trade along a link, priced and tolled, is economy.trade.TownTrade (#1422).

    /** Goods that arrive when {@code units} are sent along a link today: capped by cargo, minus losses. */
    public static double deliver(Link link, double units) {
        if (!link.inRange()) {
            return 0;
        }
        return Math.min(units, link.built.cargoPerDay) * (1 - link.built.loss);
    }
}
