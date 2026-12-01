package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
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
 * minecart rails. This class decides what gets built, how fast, and what it costs.
 */
public final class Transport {
    /** A kind of link, from worst to best. */
    public enum Kind {
        //    tier            act feature            range  cargo/day loss   blocks/builder-day  materials per block
        TRAIL(Tier.HAMLET,    0, null,              384,   8,        0.15,  0,                  Map.of()),
        ROAD(Tier.VILLAGE,    0, null,              768,   32,       0.05,  24,                 Map.of("stone", 0.5)),
        RIVER(Tier.VILLAGE,   0, "dock",            1024,  48,       0.05,  0,                  Map.of()),
        TRAIN(Tier.CITY,      5, "train_station",   4096,  256,      0.0,   12,                 Map.of("ingots", 0.25, "create_parts", 0.02));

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
        /** The finished road is charted as a Via Romana road, with a signpost at each town. */
        public boolean charted;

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

        /** Does this link carry trade and migrants at all? */
        public boolean inRange() {
            return length <= built.range;
        }
    }

    /** What the towns at each end can do. */
    public record Ends(Tier tierA, Set<String> featuresA, Tier tierB, Set<String> featuresB, int act, boolean riverConnects) {
        boolean allows(Kind k) {
            if (k == Kind.RIVER && !riverConnects) {
                return false;
            }
            Tier low = tierA.ordinal() < tierB.ordinal() ? tierA : tierB;
            return low.ordinal() >= k.minTier.ordinal() && act >= k.minAct
                    && (k.feature == null || (featuresA.contains(k.feature) && featuresB.contains(k.feature)));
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

    /** One day on a link: plan the best kind the ends now allow, and let town a's builders lay it from its market. */
    public static double day(Link link, Ends ends, int builders, Market market) {
        plan(link, ends);
        return build(link, builders, 1.0, market);
    }

    /** The best kind these two towns could have, or the one already built if that's better. */
    public static Kind best(Link link, Ends ends) {
        Kind best = link.built;
        for (Kind k : Kind.values()) {
            if (k.ordinal() > best.ordinal() && ends.allows(k) && link.length <= k.range) {
                best = k;
            }
        }
        return best;
    }

    /**
     * Daily planning: start building the best kind the towns can now have. Kinds that need no building
     * (a river with docks at both ends) open at once.
     */
    public static void plan(Link link, Ends ends) {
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
        link.paved.set(0, route.size());
        if (link.built.ordinal() < Kind.ROAD.ordinal()) link.built = Kind.ROAD;
        if (link.building != null && link.building.ordinal() <= Kind.ROAD.ordinal()) {
            link.building = null;
            link.laid = 0;
        }
    }

    /** Move surplus stock toward a town below its target, sharing the link's daily cargo capacity. */
    public static double trade(Link link, Market a, int populationA, Market b, int populationB,
                               CommodityRegistry goods) {
        if (!link.inRange()) return 0;
        double remaining = link.built.cargoPerDay;
        double delivered = 0;
        for (Commodity commodity : goods.all()) {
            double targetA = Market.target(commodity, populationA, 0);
            double targetB = Market.target(commodity, populationB, 0);
            double excessA = a.stock(commodity.id()) - targetA;
            double excessB = b.stock(commodity.id()) - targetB;
            Market source = excessA > 0 && excessB < 0 ? a : excessB > 0 && excessA < 0 ? b : null;
            if (source == null) continue;
            Market destination = source == a ? b : a;
            double excess = source == a ? excessA : excessB;
            double deficit = source == a ? -excessB : -excessA;
            double sent = Math.min(remaining, Math.min(excess, deficit / (1 - link.built.loss)));
            double received = sent * (1 - link.built.loss);
            source.addStock(commodity.id(), -sent);
            destination.addStock(commodity.id(), received);
            remaining -= sent;
            delivered += received;
            if (remaining <= 0) break;
        }
        return delivered;
    }

    /** Goods that arrive when {@code units} are sent along a link today: capped by cargo, minus losses. */
    public static double deliver(Link link, double units) {
        if (!link.inRange()) {
            return 0;
        }
        return Math.min(units, link.built.cargoPerDay) * (1 - link.built.loss);
    }
}
