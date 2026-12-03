package com.cybersicilian.exile.rules.alchemy;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Finishing at the rack beside the cauldron (Alchemy tab, "Finishing: splash, lingering, longer, stronger"). Each
 * finish changes a bottled brew's form or strength, most with a trade-off. Finishes stack in the order added; the
 * same finish can't be added twice; a vial has one slot at first, two at Alchemy 45, three at 85 (four with the
 * Finisher capstone). The numbers below are the tab's table.
 */
public enum AlchemyFinish {
    /** Beeswax: lasts 50% longer (Clean Seal: 100%), slightly weaker. */
    SEALED(EnumSet.allOf(BrewKind.class), 1),
    /** Distilled in the alembic: one grade higher, lasts half as long. */
    CONCENTRATED(EnumSet.allOf(BrewKind.class), 2),
    /** Black powder: thrown, hits everyone in a small area, weaker on each. */
    SPLASH(EnumSet.of(BrewKind.DRAUGHT), 1),
    /** Sulfur and resin: thrown, leaves a cloud for 30 seconds, much weaker per second. */
    LINGERING(EnumSet.of(BrewKind.DRAUGHT), 4),
    /** Alum: doesn't count against draught tolerance, lasts a third less. */
    STABILISED(EnumSet.of(BrewKind.DRAUGHT), 3),
    /** A drop of quicksilver: the flask acts instantly instead of over 2 seconds, one fewer charge. */
    QUICK(EnumSet.of(BrewKind.FLASK), 2),
    /** A larger cast flask body: one more charge, slower to drink. */
    DEEP(EnumSet.of(BrewKind.FLASK), 3),
    /** Pine resin: a coating lasts twice as many hits. */
    TACKY(EnumSet.of(BrewKind.COATING), 1),
    /** Resonium dust: doubles a splash or lingering brew's radius. */
    RESONANT(EnumSet.of(BrewKind.DRAUGHT), 7),
    /**
     * Gilt, brushed from a gilded critter (#488): the draught is shared. Drinking it gives its effects to every
     * player within {@link #SHARED_RADIUS} blocks as well, without counting against their tolerance; the dose is
     * split, so everyone's lasts half as long. Drunk, never thrown.
     */
    GILDED(EnumSet.of(BrewKind.DRAUGHT), 1);

    public static final double SEALED_DURATION = 1.5;
    public static final double SEALED_STRENGTH = 0.9;
    public static final double CONCENTRATED_DURATION = 0.5;
    public static final double SPLASH_STRENGTH = 0.75;
    public static final double LINGERING_STRENGTH = 0.25;
    public static final double LINGERING_CLOUD_SECONDS = 30;
    public static final double STABILISED_DURATION = 2.0 / 3.0;
    public static final double DEEP_DRINK_TIME = 1.5;
    public static final double TACKY_HITS = 2.0;
    public static final double RESONANT_RADIUS = 2.0;
    public static final double SHARED_RADIUS = 6.0;
    public static final double SHARED_DURATION = 0.5;

    private final Set<BrewKind> kinds;
    private final int act;

    AlchemyFinish(Set<BrewKind> kinds, int act) {
        this.kinds = kinds;
        this.act = act;
    }

    public boolean fits(BrewKind kind) { return kinds.contains(kind); }

    public int act() { return act; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<AlchemyFinish> byId(String id) {
        try {
            return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Why a finish can't be added, or OK. */
    public enum Check { OK, NO_SLOT, DUPLICATE, WRONG_KIND, NOT_THROWN, ALREADY_THROWN, SLUDGE, SHARED }

    /** Whether {@code finish} can go on a vial that already has {@code existing}. */
    public static Check canAdd(List<AlchemyFinish> existing, AlchemyFinish finish, BrewKind kind, boolean sludge,
                               int slots) {
        if (sludge) return Check.SLUDGE;
        if (existing.contains(finish)) return Check.DUPLICATE;
        if (existing.size() >= slots) return Check.NO_SLOT;
        if (!finish.fits(kind)) return Check.WRONG_KIND;
        boolean thrown = existing.contains(SPLASH) || existing.contains(LINGERING);
        if ((finish == SPLASH || finish == LINGERING) && thrown) return Check.ALREADY_THROWN;
        if (finish == RESONANT && !thrown) return Check.NOT_THROWN;
        boolean throwing = finish == SPLASH || finish == LINGERING;
        if ((finish == GILDED && thrown) || (throwing && existing.contains(GILDED))) return Check.SHARED;
        return Check.OK;
    }

    /**
     * What a vial's finishes add up to.
     *
     * @param drinkTimeMult   flask drinking time multiplier (Deep)
     * @param radiusMult      splash or cloud radius multiplier (Resonant)
     * @param shared          drinking it doses every player nearby too (Gilded)
     * @param cloudSeconds    lingering cloud time, 0 when not lingering
     */
    public record Stats(double durationMult, double strengthMult, int gradeDelta, boolean thrown, boolean lingering,
                        double cloudSeconds, boolean countsTolerance, boolean instant, int chargeDelta,
                        double hitsMult, double radiusMult, double drinkTimeMult, boolean shared) {
        public static final Stats NONE = new Stats(1, 1, 0, false, false, 0, true, false, 0, 1, 1, 1, false);
    }

    /**
     * Folds the finishes in order. {@code keepsStrength} is the Finisher's Volatile Mastery (Alchemy 70): splash and
     * lingering forms lose none of the brew's strength.
     */
    public static Stats stats(List<AlchemyFinish> finishes, boolean keepsStrength) {
        double dur = 1, str = 1, hits = 1, radius = 1, drink = 1, cloud = 0;
        int grade = 0, charges = 0;
        boolean thrown = false, lingering = false, counts = true, instant = false, shared = false;
        for (AlchemyFinish f : finishes) {
            switch (f) {
                case SEALED -> {
                    dur *= SEALED_DURATION;
                    str *= SEALED_STRENGTH;
                }
                case CONCENTRATED -> {
                    grade += 1;
                    dur *= CONCENTRATED_DURATION;
                }
                case SPLASH -> {
                    thrown = true;
                    if (!keepsStrength) str *= SPLASH_STRENGTH;
                }
                case LINGERING -> {
                    thrown = true;
                    lingering = true;
                    cloud = LINGERING_CLOUD_SECONDS;
                    if (!keepsStrength) str *= LINGERING_STRENGTH;
                }
                case STABILISED -> {
                    counts = false;
                    dur *= STABILISED_DURATION;
                }
                case QUICK -> {
                    instant = true;
                    charges -= 1;
                }
                case DEEP -> {
                    charges += 1;
                    drink *= DEEP_DRINK_TIME;
                }
                case TACKY -> hits *= TACKY_HITS;
                case RESONANT -> radius *= RESONANT_RADIUS;
                case GILDED -> {
                    shared = true;
                    dur *= SHARED_DURATION;
                }
            }
        }
        return new Stats(dur, str, grade, thrown, lingering, cloud, counts, instant, charges, hits, radius, drink, shared);
    }
}
