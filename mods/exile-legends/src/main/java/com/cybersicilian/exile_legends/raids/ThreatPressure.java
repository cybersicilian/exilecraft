package com.cybersicilian.exile_legends.raids;

import java.util.UUID;

/**
 * How much a town draws raiders, 0 and up (Living world tab, idea 6). Pluggable: the {@link RaidDirector} sums every
 * installed source: town size ({@link #SIZE}) and Exile Core's pollution ({@link #POLLUTION}). No Minecraft
 * types.
 */
@FunctionalInterface
public interface ThreatPressure {
    /**
     * A town as raid pressure sees it. {@code tier} is Commons' tier ordinal (hamlet 0 to city 3); {@code pollution}
     * is Exile Core's air pressure over the town, 0 (clean) to 1 (heavy).
     */
    record TownThreat(UUID id, String name, int tier, int population, double safety, double pollution) {
        public TownThreat(UUID id, String name, int tier, int population, double safety) {
            this(id, name, tier, population, safety, 0);
        }
    }

    double pressure(TownThreat town);

    /**
     * The default source: bigger, richer towns draw more eyes. A hamlet of 4 sits near 6, a village of 10 near 32, a
     * town of 20 near 58, a city of 35 near 89; safety above 50 (walls, light, guards) takes some off.
     */
    ThreatPressure SIZE = t -> Math.max(0, t.tier() * 18 + t.population() * 1.5 - (t.safety() - 50) * 0.3);

    /**
     * Smoke draws raiders (#173): a town under heavy air (pressure 1) draws 40 more, enough on its own to bring a
     * band on a hamlet; clean air adds nothing. Installed by RaidsInit with {@link RaidDirector#addSource}.
     */
    ThreatPressure POLLUTION = t -> Math.max(0, Math.min(1, t.pollution())) * 40;
}
