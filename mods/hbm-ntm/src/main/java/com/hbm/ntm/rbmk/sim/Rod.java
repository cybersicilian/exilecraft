package com.hbm.ntm.rbmk.sim;

/**
 * One fuel rod's state while it sits in a column: what is left of it, its xenon and its two heats. Upstream kept these
 * on the item stack's NBT ({@code ItemRBMKRod.getYield}, {@code getPoison}, {@code getCoreHeat}, {@code getHullHeat});
 * here the column holds a {@code Rod} and writes it back to the stack when the rod is taken out or saved.
 */
public final class Rod {
    /** Below this hull heat a hand may pull the rod (upstream {@code coldEnoughForManual}). */
    public static final double HAND_SAFE = 200;

    public final RodSpec spec;
    /** In-flux the rod can still take; the rod's enrichment is this over {@link RodSpec#yield}. */
    public double yield;
    /** Xenon poison, 0 to 100. */
    public double xenon;
    public double core = 20, hull = 20;

    public Rod(RodSpec spec, double yield, double xenon, double core, double hull) {
        this.spec = spec;
        this.yield = yield;
        this.xenon = xenon;
        this.core = core;
        this.hull = hull;
    }

    /** A fresh rod. */
    public static Rod fresh(RodSpec spec) { return new Rod(spec, spec.yield, 0, 20, 20); }

    /** What is left, 0 to 1. */
    public double enrichment() { return spec.yield <= 0 ? 0 : yield / spec.yield; }

    /** Spent: nothing left to burn. */
    public boolean spent() { return yield <= 0; }

    /** Whether a hand may lift it out. */
    public boolean handSafe() { return hull <= HAND_SAFE; }

    /**
     * Upstream {@code ItemRBMKRod.burn}: takes {@code inFlux} (its own self-rate added), poisons and burns xenon, and
     * returns the out-flux; the core heats by out-flux times the rod's heat. {@code burnup} multiplies how much of the
     * rod one unit of flux uses (the efficiency upgrade lowers it).
     */
    public double burn(double inFlux, double burnup) {
        inFlux += spec.selfRate;
        xenon -= inFlux * inFlux / spec.xenonBurn;
        inFlux *= 1 - xenon / 100;
        xenon += inFlux * spec.xenonGen;
        xenon = Math.max(0, Math.min(100, xenon));
        double out = spec.reactivity(inFlux, enrichment());
        yield = Math.max(0, yield - inFlux * burnup);
        core = rectify(core + out * spec.heat);
        return out;
    }

    /**
     * A breeder's tick (#2775): it catches {@code inFlux} and sends nothing on. Each unit counts {@code yieldMult}
     * toward its dose (the yield upgrade raises it), and the core warms by capture heat. Returns 0, the out-flux.
     */
    public double breed(double inFlux, double yieldMult) {
        yield = Math.max(0, yield - inFlux * yieldMult);
        core = rectify(core + inFlux * spec.heat);
        return 0;
    }

    /** Share of a breeder's dose taken, 0 to 1. */
    public double bredShare() { return 1 - enrichment(); }

    /**
     * What this rod is once out of the core: a fully bred breeder is a fresh rod of what it breeds into, at the
     * breeder's heat (so a hot one still burns a hand); every other rod is itself.
     */
    public Rod takenOut() {
        RodSpec into = spec.bredInto();
        return into == null || !spent() ? this : new Rod(into, into.yield, 0, core, hull);
    }

    /** Upstream {@code updateHeat}: the core heats the hull. */
    public void diffuse() {
        if (core <= hull) return;
        double move = (core - hull) / 2 * spec.diffusion;
        core = rectify(core - move);
        hull = rectify(hull + move);
    }

    /**
     * Upstream {@code provideHeat}: one tick's heat into a column at {@code columnHeat}. A hull past its melting point
     * melts: core, hull and column even out at a third of their sum each, and the rest goes into the column.
     */
    public double provide(double columnHeat, double provision) {
        if (hull > spec.meltingPoint) {
            double avg = (columnHeat + hull + core) / 3;
            core = avg;
            hull = avg;
            return avg - columnHeat;
        }
        if (hull <= columnHeat) return 0;
        double give = (hull - columnHeat) / 2 * provision;
        hull -= give;
        return give;
    }

    private static double rectify(double v) {
        if (Double.isNaN(v) || v < 20) return 20;
        return Math.min(v, 1_000_000);
    }
}
