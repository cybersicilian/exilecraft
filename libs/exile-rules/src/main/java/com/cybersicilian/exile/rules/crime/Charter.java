package com.cybersicilian.exile.rules.crime;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * One holding's law (docs/realms.md § R10, docs/crime/README.md): how much each {@link CrimeKind} weighs there and
 * what heat costs in coin and in time. Every town has one; a realm's ruler may set it (R2), otherwise its
 * {@link Temper} picks the defaults. Pure: no Minecraft types.
 *
 * @param temper             the holding's character, which picks the defaults
 * @param weights            each kind's weight (0: not a crime here; 1: the kind's own severity; 2: twice it)
 * @param copperPerHeat      the bounty on the board for each point of heat
 * @param fineShare          the fine a guard asks, as a share of the bounty (0.5: half of it)
 * @param jailSecondsPerHeat real seconds in a cell for each point of heat
 */
public record Charter(Temper temper, Map<CrimeKind, Double> weights, long copperPerHeat, double fineShare,
                      int jailSecondsPerHeat) {
    /** A holding's character. A strict duke hangs thieves; a free port shrugs at smuggling; the lawless have no law. */
    public enum Temper { STRICT, FAIR, LAX, FREE_PORT, LAWLESS }

    public Charter {
        Objects.requireNonNull(temper, "temper");
        weights = Map.copyOf(weights);
        if (copperPerHeat < 0 || fineShare < 0 || jailSecondsPerHeat < 0) throw new IllegalArgumentException("negative law");
    }

    /** The weight of {@code kind} here, times its severity: the heat one plain count of it adds. 0 when it isn't a crime. */
    public double weight(CrimeKind kind) {
        return weights.getOrDefault(kind, 1.0);
    }

    /** True when this holding counts {@code kind} at all. */
    public boolean counts(CrimeKind kind) {
        return weight(kind) > 0;
    }

    /** The defaults for a temper. Lane 1 of the law (#1427) owns the numbers; these are a sound start. */
    public static Charter of(Temper temper) {
        Map<CrimeKind, Double> w = new EnumMap<>(CrimeKind.class);
        for (CrimeKind k : CrimeKind.values()) w.put(k, 1.0);
        return switch (temper) {
            case STRICT -> {
                w.replaceAll((k, v) -> 1.5);
                yield new Charter(temper, w, 40, 0.6, 12);
            }
            case FAIR -> new Charter(temper, w, 25, 0.5, 8);
            case LAX -> {
                w.put(CrimeKind.TRESPASS, 0.0);
                w.put(CrimeKind.SMUGGLING, 0.5);
                w.put(CrimeKind.FRAUD, 0.5);
                yield new Charter(temper, w, 15, 0.4, 5);
            }
            case FREE_PORT -> {
                w.put(CrimeKind.TRESPASS, 0.0);
                w.put(CrimeKind.SMUGGLING, 0.0);
                w.put(CrimeKind.FRAUD, 0.0);
                yield new Charter(temper, w, 20, 0.5, 6);
            }
            case LAWLESS -> {
                w.replaceAll((k, v) -> 0.0);
                yield new Charter(temper, w, 0, 0, 0);
            }
        };
    }
}
