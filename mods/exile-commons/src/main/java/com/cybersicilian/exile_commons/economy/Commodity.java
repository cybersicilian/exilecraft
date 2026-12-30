package com.cybersicilian.exile_commons.economy;

import java.util.List;
import java.util.Objects;

/**
 * A good a settlement counts in its stockpile. Items map to commodities by tag (data, loaded by the mod), so a
 * commodity is a tag group of real items, {@code exile_commons:commodities/<id>}, and any mod's items join by tag.
 *
 * @param id            e.g. "grain", "meals", "create_parts"
 * @param baseValue     price in copper when stock is exactly at target
 * @param dailyUse      units one townsperson uses per day (0 for goods only some jobs consume)
 * @param food          true when townspeople can eat it
 * @param minTier       the settlement tier from which towns want it
 * @param kind          where it comes from (#1422)
 * @param spoil         share of a town's stock that spoils a day in summer; the season scales it (docs/seasons.md § N2)
 * @param orderSize     minimum depth of a funded workshop order, 0 for ordinary traveller goods
 * @param minAct        earliest town act for retail availability
 * @param seasonYield   twelve monthly yields from the land, Thaw to Hunger, averaging 1; empty for the same all year
 *                      ({@link com.cybersicilian.exile.rules.economy.SeasonYield}, docs/seasons.md § N1)
 */
public record Commodity(String id, long baseValue, double dailyUse, boolean food, Tier minTier, CommodityKind kind,
                        double spoil, List<Double> seasonYield, int orderSize, int minAct) {
    /** Local orders are real units of inventory. A vendor cannot buy their overflow with a bottomless purse. */
    public boolean localOrder() { return orderSize > 0; }

    /** Keep the traditional small-village outlet for a craftsperson's own staples. */
    public boolean canSupply(Tier tier, int act) {
        return minAct <= act && (!localOrder() || minTier.compareTo(tier) <= 0);
    }

    public Commodity(String id, long baseValue, double dailyUse, boolean food, Tier minTier, CommodityKind kind,
                     double spoil, List<Double> seasonYield) {
        this(id, baseValue, dailyUse, food, minTier, kind, spoil, seasonYield, 0, 0);
    }

    public Commodity {
        if (orderSize < 0 || orderSize > 64 || minAct < 0 || minAct > 10)
            throw new IllegalArgumentException("invalid order size or act: " + id);
        Objects.requireNonNull(id);
        Objects.requireNonNull(minTier);
        Objects.requireNonNull(kind);
        seasonYield = seasonYield == null ? List.of() : List.copyOf(seasonYield);
        if (baseValue <= 0) {
            throw new IllegalArgumentException("base value must be positive: " + id);
        }
        if (!(spoil >= 0 && spoil <= 1)) {
            throw new IllegalArgumentException("spoil must be a share of a day: " + id);
        }
        if (!seasonYield.isEmpty() && (seasonYield.size() != 12
                || seasonYield.stream().anyMatch(v -> !Double.isFinite(v) || v < 0))) {
            throw new IllegalArgumentException("season_yield needs twelve yields of zero or more: " + id);
        }
    }

    /** A good that keeps and yields the same all year. */
    public Commodity(String id, long baseValue, double dailyUse, boolean food, Tier minTier, CommodityKind kind) {
        this(id, baseValue, dailyUse, food, minTier, kind, 0, List.of());
    }

    /** A staple, the kind every good had before trade kinds (#1422). */
    public Commodity(String id, long baseValue, double dailyUse, boolean food, Tier minTier) {
        this(id, baseValue, dailyUse, food, minTier, CommodityKind.STAPLE);
    }
}
