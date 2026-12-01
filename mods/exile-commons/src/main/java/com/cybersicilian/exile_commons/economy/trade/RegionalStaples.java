package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What a town's land gives it (docs/realms.md R3, #1422): two or three staples it makes cheaply, and the goods it
 * can't make at all. Pure rules: the world glue passes in the biome tags round the town and the ore tags under it,
 * as plain ids ({@code c:is_plains}, {@code c:ores/iron}), so the same land always gives the same staples.
 *
 * <p>Cheap staples come from the land each day ({@link Staples#gather}), so their stock sits above target, their
 * price falls, and the town has a surplus to sell down its links. A regional good whose land the town lacks, and
 * every people's good, it can only buy. Those gaps are what town trade ({@link TownTrade}) and players fill.
 *
 * <p>Not yet called in game: sampling a town's land, the daily gather and {@code canMake} on production are #1459.
 */
public final class RegionalStaples {
    /** Most staples a town gets cheap, and the fewest. */
    public static final int MOST = 3;
    public static final int FEWEST = 2;
    /** A cheap staple's land gives this many days of the town's own use each day, so half a day's use is spare. */
    public static final double LAND_YIELD_DAYS = 1.5;
    /** Use per person a day assumed for a good townspeople don't use themselves, so the land still yields some. */
    public static final double MIN_USE = 0.05;
    /** What any land can be counted on for, when it shows too few staples of its own. */
    public static final List<String> FALLBACK = List.of("grain", "timber");

    /** The land round a town: biome tags and ore tags, as ids. */
    public record Land(Set<String> terrain, Set<String> ores) {
        public Land {
            terrain = Set.copyOf(terrain);
            ores = Set.copyOf(ores);
        }
    }

    /**
     * A good the land gives where any of {@code terrain} is round the town or an ore tag under it starts with one of
     * {@code orePrefixes}. Ore counts double: it is the real ground, not the biome over it.
     */
    public record Source(String commodity, Set<String> terrain, Set<String> orePrefixes) {
        public Source {
            Objects.requireNonNull(commodity);
            terrain = Set.copyOf(terrain);
            orePrefixes = Set.copyOf(orePrefixes);
        }

        int score(Land land) {
            int s = 0;
            for (String t : terrain) if (land.terrain().contains(t)) s++;
            for (String ore : land.ores()) for (String p : orePrefixes) if (ore.startsWith(p)) s += 2;
            return s;
        }
    }

    /** A town's staples: the goods it makes cheaply, best first, and the goods it can't make. */
    public record Staples(List<String> cheap, Set<String> cannotMake) {
        public Staples {
            cheap = List.copyOf(cheap);
            cannotMake = Set.copyOf(cannotMake);
        }

        public boolean canMake(String commodity) {
            return !cannotMake.contains(commodity);
        }

        /** The land's day: each cheap staple gives {@link #LAND_YIELD_DAYS} of the town's use. Returns units gathered. */
        public double gather(Market market, CommodityRegistry goods, int population) {
            double total = 0;
            for (String id : cheap) {
                Commodity c = goods.get(id).orElse(null);
                if (c == null) continue;
                double units = Math.max(c.dailyUse(), MIN_USE) * Math.max(1, population) * LAND_YIELD_DAYS;
                market.addStock(id, units);
                total += units;
            }
            return total;
        }
    }

    private final List<Source> sources;

    public RegionalStaples(List<Source> sources) {
        this.sources = List.copyOf(sources);
    }

    /** The pack's default land table, by the common biome and ore tags. */
    public static RegionalStaples defaults() {
        return new RegionalStaples(List.of(
                new Source("grain", Set.of("c:is_plains", "c:is_savanna", "c:is_river"), Set.of()),
                new Source("produce", Set.of("c:is_plains", "c:is_jungle", "c:is_lush"), Set.of()),
                new Source("timber", Set.of("c:is_forest", "c:is_taiga", "c:is_jungle", "c:is_old_growth",
                        "c:is_dark_forest", "c:is_birch_forest"), Set.of()),
                new Source("stone", Set.of("c:is_mountain", "c:is_mountain_slope", "c:is_hill", "c:is_stony_shores",
                        "c:is_badlands", "c:is_plateau"), Set.of()),
                new Source("fish", Set.of("c:is_ocean", "c:is_beach", "c:is_river", "c:is_stony_shores"), Set.of()),
                new Source("salt", Set.of("c:is_ocean", "c:is_beach", "c:is_desert", "c:is_badlands"), Set.of()),
                new Source("wool", Set.of("c:is_plains", "c:is_windswept", "c:is_savanna", "c:is_snowy_plains"), Set.of()),
                new Source("hides", Set.of("c:is_taiga", "c:is_snowy", "c:is_cold", "c:is_savanna"), Set.of()),
                new Source("fuel", Set.of("c:is_swamp"), Set.of("c:ores/coal")),
                new Source("ore", Set.of("c:is_mountain"), Set.of("c:ores/iron", "c:ores/copper", "c:ores/gold",
                        "c:ores/tin", "c:ores/zinc", "c:ores/lead", "c:ores/silver", "c:ores/nickel")),
                new Source("gems", Set.of(), Set.of("c:ores/diamond", "c:ores/lapis",
                        "c:ores/amethyst", "c:ores/ruby", "c:ores/sapphire", "c:ores/quartz"))));
    }

    /** The staples this land gives, among the goods in play. The same land and goods always give the same answer. */
    public Staples of(Land land, CommodityRegistry goods) {
        record Scored(String id, int score, int order) {
        }
        List<Scored> found = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) {
            Source s = sources.get(i);
            int score = s.score(land);
            if (score > 0 && goods.get(s.commodity()).isPresent()) found.add(new Scored(s.commodity(), score, i));
        }
        found.sort(Comparator.comparingInt(Scored::score).reversed().thenComparingInt(Scored::order));
        Set<String> cheap = new LinkedHashSet<>();
        for (Scored s : found) if (cheap.size() < MOST) cheap.add(s.id());
        for (String f : FALLBACK) if (cheap.size() < FEWEST && goods.get(f).isPresent()) cheap.add(f);

        Set<String> given = new LinkedHashSet<>();
        for (Scored s : found) given.add(s.id());
        Set<String> cannot = new LinkedHashSet<>();
        for (Commodity c : goods.all()) {
            if (c.kind() == CommodityKind.PEOPLES || (c.kind() == CommodityKind.REGIONAL && !given.contains(c.id()))) {
                cannot.add(c.id());
            }
        }
        return new Staples(List.copyOf(cheap), cannot);
    }
}
