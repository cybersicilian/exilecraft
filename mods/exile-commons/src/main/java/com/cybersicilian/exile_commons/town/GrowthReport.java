package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Tier;
import java.util.List;
import java.util.Optional;

/** The last survey. A spare bunk can admit a newcomer, a spare bed in a family's room cannot. */
public record GrowthReport(int residents, int openings, int unhoused, boolean closed, boolean fed,
                           boolean content, Optional<String> trade, Optional<Expansion> expansion) {
    public record Expansion(Tier tier, int shortBy, List<String> missing) {
        public int radius() { return TownGround.radius(tier.ordinal()); }
        public boolean ready() { return shortBy == 0 && missing.isEmpty(); }
    }

    public static Optional<Expansion> expansion(Settlement s) {
        int index = s.tier.ordinal() + 1;
        Tier[] tiers = Tier.values();
        if (index >= tiers.length) return Optional.empty();
        Tier next = tiers[index];
        return Optional.of(new Expansion(next, Math.max(0, next.population - s.population()),
                next.features.stream().filter(f -> !s.features.contains(f)).sorted().toList()));
    }

    public static GrowthReport of(Settlement s, CommodityRegistry goods) {
        boolean closed = Settlement.SHUT.test(s);
        int unhoused = (int) s.people.stream().filter(p -> !p.housed && p.post == null).count();
        return new GrowthReport(s.population(), closed ? 0 : Math.max(0, s.freeBedrooms), unhoused,
                closed, s.fed(goods), s.averageMood() >= Mood.GROW_AT_LEAST, s.openTrade(), expansion(s));
    }
}
