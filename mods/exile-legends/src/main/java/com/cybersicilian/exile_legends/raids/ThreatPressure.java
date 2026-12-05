package com.cybersicilian.exile_legends.raids;

import java.util.Optional;
import java.util.UUID;

/**
 * How much a town draws raiders, 0 and up (Living world tab, idea 6). Pluggable: the {@link RaidDirector} sums every
 * installed source: town size ({@link #SIZE}), what it hoards ({@link #WEALTH}), Exile Core's pollution over the town
 * ({@link #POLLUTION}) and the level's cumulative pollution ({@link #EVOLUTION}). No Minecraft types.
 */
@FunctionalInterface
public interface ThreatPressure {
    /**
     * A town as raid pressure sees it. {@code tier} is Commons' tier ordinal (hamlet 0 to city 3); {@code pollution}
     * is Exile Core's air pressure over the town, 0 (clean) to 1 (heavy); {@code evolution} is its level's raid
     * evolution from all the smoke ever made, 0 to 1 (#1115); {@code riches} is what the town holds above its needs, in
     * garnets ({@code Settlement.riches}, #1719).
     */
    record TownThreat(UUID id, String name, int tier, int population, double safety, double pollution, double evolution,
                      double riches) {
        public TownThreat(UUID id, String name, int tier, int population, double safety, double pollution, double evolution) {
            this(id, name, tier, population, safety, pollution, evolution, 0);
        }

        public TownThreat(UUID id, String name, int tier, int population, double safety, double pollution) {
            this(id, name, tier, population, safety, pollution, 0);
        }

        public TownThreat(UUID id, String name, int tier, int population, double safety) {
            this(id, name, tier, population, safety, 0);
        }
    }

    double pressure(TownThreat town);

    /** What a raid this source draws most of says drew it; empty for a source that goes untold. */
    default Optional<RaidCause> cause() {
        return Optional.empty();
    }

    /** A source told as {@code cause}. */
    static ThreatPressure of(RaidCause cause, ThreatPressure source) {
        return new ThreatPressure() {
            @Override
            public double pressure(TownThreat town) {
                return source.pressure(town);
            }

            @Override
            public Optional<RaidCause> cause() {
                return Optional.of(cause);
            }
        };
    }

    /**
     * A default source: bigger towns draw more eyes. A hamlet of 4 sits near 6, a village of 10 near 32, a
     * town of 20 near 58, a city of 35 near 89; safety above 50 (walls, light, guards) takes some off.
     */
    ThreatPressure SIZE = of(RaidCause.SIZE,
            t -> Math.max(0, t.tier() * 18 + t.population() * 1.5 - (t.safety() - 50) * 0.3));

    /** The most riches draw (full smoke's weight), and the riches that draw it: ten sapphires. */
    double WEALTH_CAP = 40, RICHES_AT_CAP = 100_000;
    /** Where the curve bends: below ten topaz riches hardly show. */
    double RICHES_BEND = 1_000;

    /**
     * Riches draw raiders, needs don't (#1719, RimWorld's wealth): a log curve over what a town holds above its needs.
     * Ten topaz draw about 6, a sapphire about 21, ten sapphires or more 40. A town whose stock is at its target and
     * whose treasury is empty draws nothing by it.
     */
    ThreatPressure WEALTH = of(RaidCause.RICHES, t -> Math.min(WEALTH_CAP,
            WEALTH_CAP * Math.log1p(Math.max(0, t.riches()) / RICHES_BEND) / Math.log1p(RICHES_AT_CAP / RICHES_BEND)));

    /**
     * Smoke draws raiders (#173): a town under heavy air (pressure 1) draws 40 more, enough on its own to bring a
     * band on a hamlet; clean air adds nothing. Installed by RaidsInit with {@link RaidDirector#addSource}.
     */
    ThreatPressure POLLUTION = of(RaidCause.SMOKE, t -> Math.max(0, Math.min(1, t.pollution())) * 40);

    /**
     * Raids grow with all the smoke ever made (Factorio's evolution, #1115): full evolution adds 30, which raises the
     * chance and adds two or three raiders to every band, clean town or not. It never falls, so a factory's past
     * follows it; the air over the town ({@link #POLLUTION}) is what cleaning answers.
     */
    ThreatPressure EVOLUTION = of(RaidCause.OLD_SMOKE, t -> Math.max(0, Math.min(1, t.evolution())) * 30);
}
