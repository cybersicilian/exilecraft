package com.cybersicilian.exile.rules.forging;

import java.util.Locale;
import java.util.Optional;

/**
 * The temper of a quenched steel part (design doc, "Quench and temper"): how long you wait before quenching leaves a
 * temper colour on the steel and trades hardness against toughness. Quenched hot, the steel is hard and keeps an
 * edge (straw); quenched after a wait it is tougher (bronze, then blue). Below the hardening point the quench does
 * nothing and the steel stays soft ({@link #SOFT}), as real steel does below about 727 °C.
 *
 * <p>Only steels take a temper; other metals work-harden instead and never get one.
 */
public enum Temper {
    /** Not hardened: never quenched, or quenched too cold. */
    SOFT,
    /** Hard, holds an edge; brittle. */
    STRAW,
    /** Between the two. */
    BRONZE,
    /** Tough, springy; softer edge. */
    BLUE;

    /** Real steel's hardening point, near enough. */
    public static final double HARDENING = 727.0;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Temper> byId(String id) {
        for (Temper t : values()) {
            if (t.id().equals(id)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    /**
     * Straw steel can shock in a harsh bath. Let the hottest half of its band cool for a safe quench.
     * Reading the colours extends that safe window up to working heat. Hotter steel can still crack.
     */
    public static boolean shockRisk(double temp, double workTemp, boolean readsColours) {
        double span = Math.max(1.0, workTemp - HARDENING);
        return temp > HARDENING + span * (readsColours ? 1.0 : 5.0 / 6.0);
    }

    /**
     * The temper of steel quenched at {@code temp}, for a metal worked from {@code workTemp}: the span from
     * {@link #HARDENING} up to the working heat is split in thirds, hottest third straw.
     */
    public static Temper at(double temp, double workTemp) {
        if (temp < HARDENING) {
            return SOFT;
        }
        double span = Math.max(1.0, workTemp - HARDENING);
        double f = (temp - HARDENING) / span;
        if (f >= 2.0 / 3.0) {
            return STRAW;
        }
        return f >= 1.0 / 3.0 ? BRONZE : BLUE;
    }
}
