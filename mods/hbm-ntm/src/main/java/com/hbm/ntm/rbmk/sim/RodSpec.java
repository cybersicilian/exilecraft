package com.hbm.ntm.rbmk.sim;

/**
 * A fuel rod's physics, ported from upstream {@code items/machine/ItemRBMKRod} (its fields, burn functions and depletion
 * curves) with the stats of the rods {@code ModItems} registers for the fuels the pack keeps (docs/plans/hbm-port.md
 * § 2.1: reactor-grade uranium, thorium, plutonium MOX, and the two neutron sources that start a cold core). Pure
 * Java: no game classes, so the reactor's rules read and test on their own.
 */
public enum RodSpec {
    /** Upstream {@code rbmk_fuel_meu}: the pack's reactor-grade uranium. */
    MEU(1e8, 20, 0, Burn.LOG_TEN, Deplete.RAISING_SLOPE, 0.65, 2865, 0.02, 0.5, 50, Neutron.SLOW, Neutron.FAST),
    /** Upstream {@code rbmk_fuel_thmeu}: thorium with reactor-grade uranium, the safer plateau. */
    THMEU(1e8, 20, 0, Burn.PLATEAU, Deplete.BOOSTED_SLOPE, 0.65, 3350, 0.02, 0.5, 50, Neutron.SLOW, Neutron.FAST),
    /** Upstream {@code rbmk_fuel_mox}: plutonium and depleted uranium, twice the reactivity. */
    MOX(1e8, 40, 0, Burn.LOG_TEN, Deplete.RAISING_SLOPE, 1.0, 2815, 0.02, 0.5, 50, Neutron.SLOW, Neutron.FAST),
    /** Upstream {@code rbmk_fuel_ra226be}: radium-beryllium, the cold start's neutron source. */
    RA226BE(1e8, 0, 20, Burn.PASSIVE, Deplete.LINEAR, 0.035, 700, 0.5, 0.0, 50, Neutron.SLOW, Neutron.SLOW),
    /** Upstream {@code rbmk_fuel_po210be}: polonium-beryllium, a stronger, shorter source from the outgasser's polonium. */
    PO210BE(2.5e7, 0, 50, Burn.PASSIVE, Deplete.LINEAR, 0.1, 1287, 0.05, 0.0, 50, Neutron.SLOW, Neutron.SLOW),
    /**
     * After upstream {@code rbmk_fuel_heu233}: uranium-233, bred only (a thorium breeder comes out as one). Linear burn:
     * it never levels off, so four around one another run away without rods. The hot fuel thorium buys. Checked
     * against upstream line by line (#2805): upstream sets no depletion function, so it takes the default gentle slope.
     */
    HEU233(1e8, 27.5, 0, Burn.LINEAR, Deplete.GENTLE_SLOPE, 1.25, 2865, 0.02, 0.5, 50, Neutron.SLOW, Neutron.FAST),
    /**
     * Breeder (#2775): depleted uranium-238. It burns nothing and gives off nothing: every neutron it catches (fast or
     * slow) counts toward its dose ({@link #yield}), and a fully bred one comes out as a fresh {@link #MOX} rod.
     */
    U238(RodSpec.BREED_DOSE, 0, 0, Burn.LINEAR, Deplete.STATIC, RodSpec.BREED_HEAT, 2865, 0.02, 0, 50, Neutron.ANY, Neutron.SLOW),
    /** Breeder (#2775): thorium-232 blanket. Breeds on slow neutrons only, and comes out as {@link #HEU233}. */
    TH232(RodSpec.BREED_DOSE, 0, 0, Burn.LINEAR, Deplete.STATIC, RodSpec.BREED_HEAT, 3350, 0.02, 0, 50, Neutron.SLOW, Neutron.SLOW);

    /**
     * In-flux a breeder takes before it is fully bred: half a fuel rod's life (#2775). Every stream carries the rod's
     * whole out-flux, so in a steady lattice where each fuel rod has {@code k} fuel neighbours its in-flux is {@code k}
     * streams, and over its life it sends {@code (4 - k) / k} lives of flux into breeders: {@code 2 (4 - k) / k} bred
     * rods per fuel rod burnt, whatever the fuel's reactivity (2 in rows of fuel between rows of breeders, 2/3 at
     * {@code k = 3}); less at the shield, half for Th-232 without a moderator between, more with yield upgrades (#2805).
     */
    public static final double BREED_DOSE = 5e7;
    /** A breeder's core heat per unit of in-flux: capture heat only, about an absorber's. */
    public static final double BREED_HEAT = 0.05;

    /** Upstream {@code EnumBurnFunc}: out-flux from in-flux. */
    public enum Burn { PASSIVE, LOG_TEN, PLATEAU, ARCH, SIGMOID, SQUARE_ROOT, LINEAR, QUADRATIC }

    /** Upstream {@code EnumDepleteFunc}: reactivity by how much of the rod is left. */
    public enum Deplete { LINEAR, RAISING_SLOPE, BOOSTED_SLOPE, GENTLE_SLOPE, STATIC }

    /** Upstream {@code NType}: the neutrons a rod burns best on and the ones it gives off. */
    public enum Neutron { SLOW, FAST, ANY }

    /** Total in-flux a fresh rod takes in its life. */
    public final double yield;
    /** The burn function's endpoint. */
    public final double reactivity;
    /** Flux a rod gives itself (neutron sources). */
    public final double selfRate;
    public final Burn burn;
    public final Deplete deplete;
    /** Core heat per unit of out-flux. */
    public final double heat;
    /** The hull's limit: past it the rod dumps its heat into the column, which is always fatal. */
    public final double meltingPoint;
    /** How fast the core heats the hull. */
    public final double diffusion;
    /** Xenon made per unit of flux, and the divisor of the xenon burned off. */
    public final double xenonGen, xenonBurn;
    public final Neutron burnsOn, givesOff;

    RodSpec(double yield, double reactivity, double selfRate, Burn burn, Deplete deplete, double heat, double meltingPoint,
            double diffusion, double xenonGen, double xenonBurn, Neutron burnsOn, Neutron givesOff) {
        this.yield = yield;
        this.reactivity = reactivity;
        this.selfRate = selfRate;
        this.burn = burn;
        this.deplete = deplete;
        this.heat = heat;
        this.meltingPoint = meltingPoint;
        this.diffusion = diffusion;
        this.xenonGen = xenonGen;
        this.xenonBurn = xenonBurn;
        this.burnsOn = burnsOn;
        this.givesOff = givesOff;
    }

    /** Upstream {@code reactivityModByEnrichment}: how the rod's reactivity follows what is left of it (0 to 1). */
    public double byEnrichment(double e) {
        return switch (deplete) {
            case LINEAR -> e;
            case STATIC -> 1;
            case BOOSTED_SLOPE -> e + Math.sin((e - 1) * (e - 1) * Math.PI);
            case RAISING_SLOPE -> e + Math.sin(e * Math.PI) / 2;
            case GENTLE_SLOPE -> e + Math.sin(e * Math.PI) / 3;
        };
    }

    /** Upstream {@code reactivityFunc}: out-flux for {@code in} at {@code enrichment}, before xenon. */
    public double reactivity(double in, double enrichment) {
        double flux = in * byEnrichment(enrichment);
        return switch (burn) {
            case PASSIVE -> selfRate * enrichment;
            case LOG_TEN -> Math.log10(flux + 1) * 0.5 * reactivity;
            case PLATEAU -> (1 - Math.exp(-flux / 25)) * reactivity;
            case ARCH -> Math.max((flux - flux * flux / 10000) / 100 * reactivity, 0);
            case SIGMOID -> reactivity / (1 + Math.exp(-(flux - 50) / 10));
            case SQUARE_ROOT -> Math.sqrt(flux) * reactivity / 10;
            case LINEAR -> flux / 100 * reactivity;
            case QUADRATIC -> flux * flux / 10000 * reactivity;
        };
    }

    /** Whether this is a neutron source (it burns on its own flux, and stays cool). */
    public boolean source() { return burn == Burn.PASSIVE; }

    /** What a fully bred breeder comes out as; null for every rod that is not a breeder (#2775). */
    public RodSpec bredInto() {
        return switch (this) {
            case U238 -> MOX;
            case TH232 -> HEU233;
            default -> null;
        };
    }

    /** A breeder: catches neutrons toward its dose instead of burning (#2775). */
    public boolean breeder() { return bredInto() != null; }

    /** Fission fuel: neither a neutron source nor a breeder. */
    public boolean fissile() { return !source() && !breeder(); }
}
