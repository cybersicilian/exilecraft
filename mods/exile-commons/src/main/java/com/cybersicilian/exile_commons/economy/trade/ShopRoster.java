package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.Tier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * A town's roster of shops (#2281, docs/plans/town-npc-life.md): which shops it has follows its size, what its land
 * gives ({@link RegionalStaples}), its people, and whether trade reaches it. A coast town has a fishmonger and a
 * chandler, a mountain town a smelter and a gem dealer, a capital specialists. Pure rules: the same town always
 * lists the same roster, and two towns of one size on different land, or of different peoples, don't share one.
 *
 * <p>The working folk's own shops (a trade's product and inputs, {@code world/TownShop}) are not on the roster; a
 * hamlet has only those. Roster shops are kept by townsfolk on top of their trade ({@code world/TownShops}).
 */
public final class ShopRoster {
    /** Days an odd lot stays before the next takes its place. */
    public static final int CURIO_DAYS = 2;

    /** A kind of shop: the land's good it follows (null for a specialist), the size it needs, and its line of goods. */
    public enum Kind {
        FISHMONGER("fish", Tier.VILLAGE, "fish"),
        CHANDLER("salt", Tier.VILLAGE, "salt", "fuel"),
        SMELTER("ore", Tier.VILLAGE, "ore", "ingots"),
        GEM_DEALER("gems", Tier.VILLAGE, "gems"),
        SAWYER("timber", Tier.VILLAGE, "timber"),
        MASON("stone", Tier.VILLAGE, "stone"),
        CORN_FACTOR("grain", Tier.VILLAGE, "grain"),
        GREENGROCER("produce", Tier.VILLAGE, "produce"),
        DRAPER("wool", Tier.VILLAGE, "wool", "cloth"),
        TANNER("hides", Tier.VILLAGE, "hides"),
        COLLIER("fuel", Tier.VILLAGE, "fuel"),
        VICTUALLER(null, Tier.VILLAGE, "meals", "drink"),
        IRONMONGER(null, Tier.VILLAGE, "tools", "arrow_parts"),
        GLAZIER(null, Tier.TOWN, "glass"),
        JOINER(null, Tier.TOWN, "furniture"),
        STATIONER(null, Tier.CITY, "paper", "books"),
        APOTHECARY(null, Tier.CITY, "flasks", "dyes"),
        ARMOURER(null, Tier.CITY, "armor_parts", "blade_parts"),
        /** Sells whatever comes in down the town's links that no other shop here carries. */
        IMPORTER(null, Tier.VILLAGE);

        /** The staple whose land brings this shop, or null for a specialist a town's size and people bring. */
        public final String staple;
        public final Tier minTier;
        /** The commodities this shop sells, when the town has them. */
        public final List<String> goods;

        Kind(String staple, Tier minTier, String... goods) {
            this.staple = staple;
            this.minTier = minTier;
            this.goods = List.of(goods);
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean opensIn(Tier tier, boolean capital) {
            return capital || tier.ordinal() >= minTier.ordinal();
        }
    }

    private ShopRoster() {
    }

    /** Roster shops a town of this size keeps; a capital keeps two more. A hamlet has only its working folk's shops. */
    public static int slots(Tier tier, boolean capital) {
        int base = switch (tier) {
            case HAMLET -> 0;
            case VILLAGE -> 2;
            case TOWN -> 4;
            case CITY -> 6;
        };
        return base == 0 ? 0 : base + (capital ? 2 : 0);
    }

    /** Odd lots a shop in a town of this size shows at once. */
    public static int curios(Tier tier, boolean capital) {
        return capital || tier == Tier.CITY ? 2 : 1;
    }

    /**
     * The town's roster, in the order its shops are staffed. The land's shops come first, best staple first; then,
     * where trade reaches the town, an importer (the land's shops leave it a place); then the specialist its people favour ({@code peopleSeed}); then the
     * other specialists its size opens, in an order of the town's own ({@code townSeed}). A capital opens every
     * specialist whatever its size.
     *
     * @param linked whether any trade link reaches the town
     */
    public static List<Kind> roster(long townSeed, long peopleSeed, Tier tier, boolean capital,
                                    RegionalStaples.Staples staples, boolean linked) {
        int slots = slots(tier, capital);
        if (slots == 0) return List.of();
        Set<Kind> out = new LinkedHashSet<>();
        int land = linked ? slots - 1 : slots;   // a town trade reaches always has room for its importer
        for (String staple : staples.cheap()) {
            for (Kind k : Kind.values()) {
                if (staple.equals(k.staple) && k.opensIn(tier, capital) && out.size() < land) out.add(k);
            }
        }
        if (linked) out.add(Kind.IMPORTER);
        List<Kind> specialists = new ArrayList<>();
        for (Kind k : Kind.values()) if (k.staple == null && k != Kind.IMPORTER && k.opensIn(tier, capital)) specialists.add(k);
        if (!specialists.isEmpty()) {
            out.add(specialists.get((int) Math.floorMod(peopleSeed * 0x9E3779B97F4A7C15L >>> 33, (long) specialists.size())));
            Collections.shuffle(specialists, new Random(townSeed));
            out.addAll(specialists);
        }
        List<Kind> roster = new ArrayList<>(out);
        return List.copyOf(roster.subList(0, Math.min(slots, roster.size())));
    }

    /**
     * Which of {@code pool} (goods the town holds that the shop does not carry, in a fixed order) are the shop's odd
     * lots on {@code day}: {@code count} of them, moving one place along the pool every {@link #CURIO_DAYS} from a
     * start of the shop's own, so the odd lots change while the pool holds more than they show.
     */
    public static List<String> curios(List<String> pool, long shopSeed, long day, int count) {
        if (pool.isEmpty() || count <= 0) return List.of();
        List<String> order = new ArrayList<>(pool);
        Collections.shuffle(order, new Random(shopSeed));
        int start = (int) Math.floorMod(Math.floorDiv(day, (long) CURIO_DAYS), (long) order.size());
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(count, order.size()); i++) out.add(order.get((start + i) % order.size()));
        return out;
    }

    /**
     * What an import costs over its price where it was made: a tenth more at the least, and a quarter more for every
     * {@link #FAR} blocks it came, to at most three times.
     */
    public static double importFactor(double blocks) {
        return Math.min(3.0, 1.1 + 0.25 * Math.max(0, blocks) / FAR);
    }

    /** The distance, in blocks, that adds a quarter to an import's price. */
    public static final double FAR = 512;

    /** Days until an import that has run out is expected again: a day for every {@link #DAY_BLOCKS} blocks it travels. */
    public static int daysAway(double blocks) {
        return Math.max(1, (int) Math.ceil(Math.max(0, blocks) / DAY_BLOCKS));
    }

    /** Blocks a caravan covers in a day. */
    public static final double DAY_BLOCKS = 384;
}
