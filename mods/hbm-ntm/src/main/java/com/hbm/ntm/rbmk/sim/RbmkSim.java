package com.hbm.ntm.rbmk.sim;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * One tick of an RBMK core, ported from upstream's per-column logic onto one pass over the whole grid: fuel burn and
 * heat ({@code TileEntityRBMKRod}, {@code ItemRBMKRod}), neutron streams ({@code RBMKNeutronHandler}), heat flow and
 * passive cooling ({@code TileEntityRBMKBase.moveHeat}, {@code coolPassively}), control rods ({@code
 * TileEntityRBMKControl}, {@code ...Manual}'s surge, {@code ...Auto}'s linear function), the outgasser and the boiler.
 * The dials ({@code RBMKDials}) are fixed at upstream's defaults, as constants here. Pure Java: the grid is plain
 * state, so the rules read and test without a world.
 *
 * <p>Changes from upstream: the grid is the formed reactor's, so a stream that leaves it or meets a gap ends at the
 * shield (upstream let it irradiate the chunk); the boiler is a Create boiler heater (its draw is {@link #BOILER_DRAW}
 * per heater level while the tank above has water) instead of a steam tank; the ReaSim modes are not ported.
 */
public final class RbmkSim {
    /** A column's heat limit before upgrades (upstream {@code maxHeat}, about steel's melting point). */
    public static final double MAX_HEAT = 1500;
    /** Hottest a column's heat is clamped to. */
    public static final double CLAMP = 10_000;
    /** Upstream dials at their defaults. */
    public static final double PASSIVE_COOLING = 2.5, PASSIVE_COOLING_INNER = 0.1, HEAT_FLOW = 0.2, HEAT_PROVISION = 0.2,
            ABSORBER_HEAT = 0.05, SURGE = 1.0;
    /** How far a stream travels, in columns (upstream {@code dialFluxRange}). */
    public static final int FLUX_RANGE = 5;
    /** A control rod's stroke per tick: about 18 seconds end to end (upstream {@code speed}). */
    public static final double ROD_SPEED = 0.00277;
    /** Flux one outgasser batch needs (upstream {@code duration}). */
    public static final double OUTGAS_DURATION = 10_000;
    /** Heat a boiler column draws per Create heater level per tick, before capacity. */
    public static final double BOILER_DRAW = 8;
    /** Boiling starts here; the heater's levels step up at {@link #BOILER_HOT} and {@link #BOILER_SEETHING}. */
    public static final double BOILING = 100, BOILER_HOT = 400, BOILER_SEETHING = 700;

    /** A grid {@code width} by {@code depth}; a null cell is a gap. Index {@code x + z * width}. */
    public static final class Grid {
        public final int width, depth;
        public final ColumnState[] cells;

        public Grid(int width, int depth) {
            this.width = width;
            this.depth = depth;
            this.cells = new ColumnState[width * depth];
        }

        @Nullable
        public ColumnState at(int x, int z) {
            return x < 0 || z < 0 || x >= width || z >= depth ? null : cells[x + z * width];
        }
    }

    /**
     * What a tick came to: the column that failed ({@code -1} none), the flux burned across the core, the hottest
     * column's heat and the heat drawn by boilers.
     */
    public record Result(int meltdownAt, double flux, double hottest, double boiled) {
        public boolean meltdown() { return meltdownAt >= 0; }
    }

    /** The automatic rods' band: withdrawn below {@code low}, fully in above {@code high}, linear between. */
    public record Band(double low, double high) {
        public static final Band DEFAULT = new Band(300, 900);

        public double levelAt(double heat) {
            double lo = Math.min(low, high), hi = Math.max(low, high);
            if (heat <= lo) return 1;
            if (heat >= hi) return 0;
            return 1 - (heat - lo) / (hi - lo);
        }
    }

    private record Stream(int origin, int dx, int dz, double flux, double ratio) {}

    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private RbmkSim() {}

    /** Steps the grid one tick under {@code boost}, the automatic rods on {@code band}. */
    public static Result step(Grid g, Boost boost, Band band) {
        ColumnState[] c = g.cells;
        drive(c, boost, band);

        List<Stream> streams = new ArrayList<>();
        double flux = 0;
        for (int i = 0; i < c.length; i++) {
            ColumnState s = c[i];
            if (s == null) continue;
            s.leaked = 0;
            s.outgasDone = 0;
            if (s.type == ColumnType.FUEL) flux += burn(s, i, boost, streams);
            else if (s.type == ColumnType.STORAGE) for (Rod r : s.stored) cool(s, r);
        }
        for (Stream st : streams) run(g, st, boost);

        for (int i = 0; i < c.length; i++) if (c[i] != null) moveHeat(g, i);
        double boiled = 0;
        for (ColumnState s : c) if (s != null && s.type == ColumnType.BOILER) boiled += boil(s, boost);

        int melt = -1;
        double hottest = 0, limit = MAX_HEAT * boost.capacity();
        for (int i = 0; i < c.length; i++) {
            ColumnState s = c[i];
            if (s == null) continue;
            if (s.heat > CLAMP) s.heat = CLAMP;
            if (s.heat > hottest) hottest = s.heat;
            if (melt < 0 && s.heat > limit) melt = i;
        }
        return new Result(melt, flux, hottest, boiled);
    }

    /** Moves every control rod toward its target; automatic rods first take theirs from their own heat. */
    private static void drive(ColumnState[] c, Boost boost, Band band) {
        double step = ROD_SPEED * boost.rodSpeed();
        for (ColumnState s : c) {
            if (s == null || s.type.role != ColumnType.Role.CONTROL) continue;
            if (s.type == ColumnType.CONTROL_AUTO) s.drive(band.levelAt(s.heat));
            if (s.level < s.target) s.level = Math.min(s.target, s.level + step);
            else if (s.level > s.target) s.level = Math.max(s.target, s.level - step);
        }
    }

    /**
     * A fuel column's tick: the rod burns on last tick's flux, heats the column, and sends four streams; a breeder
     * (#2775) catches the flux toward its dose under the yield upgrade and sends none.
     */
    private static double burn(ColumnState s, int i, Boost boost, List<Stream> out) {
        Rod rod = s.rod;
        if (rod == null) {
            s.fluxIn = s.fastRatio = s.lastFlux = 0;
            return 0;
        }
        double fast = s.fluxIn * s.fastRatio, slow = s.fluxIn - fast;
        double in = switch (rod.spec.burnsOn) {
            case SLOW -> slow + fast * 0.5;
            case FAST -> fast + slow * 0.3;
            case ANY -> s.fluxIn;
        };
        double outFlux = rod.spec.breeder() ? rod.breed(in, boost.yield()) : rod.burn(in, boost.burnup());
        double ratio = rod.spec.givesOff == RodSpec.Neutron.SLOW ? 0 : 1;
        rod.diffuse();
        s.heat += rod.provide(s.heat, HEAT_PROVISION);
        s.lastFlux = s.fluxIn;
        s.fluxIn = 0;
        s.fastRatio = 0;
        if (outFlux > 0) for (int[] d : DIRS) out.add(new Stream(i, d[0], d[1], outFlux, ratio));
        return s.lastFlux;
    }

    /** A stored rod only gives its heat to the column (it burns nothing). */
    private static void cool(ColumnState s, Rod r) {
        r.diffuse();
        s.heat += r.provide(s.heat, HEAT_PROVISION);
    }

    /** Upstream {@code RBMKNeutronStream.runStreamInteraction}, along the grid. */
    private static void run(Grid g, Stream st, Boost boost) {
        int ox = st.origin() % g.width, oz = st.origin() / g.width;
        double flux = st.flux(), ratio = st.ratio();
        int moderated = 0;
        for (int step = 1; step <= FLUX_RANGE && flux > 0; step++) {
            ColumnState s = g.at(ox + st.dx() * step, oz + st.dz() * step);
            if (s == null) return;   // the shield, or a gap: the stream ends there
            if (!s.lidded) s.leaked += flux;
            if (s.type.role == ColumnType.Role.MODERATOR) {
                moderated++;
                ratio = 0;   // moderator efficiency 1: every fast neutron slowed
            }
            switch (s.type.role) {
                case ROD -> {
                    if (s.rod != null) {
                        receive(s, flux, ratio);
                        return;
                    }
                }
                case OUTGASSER -> {
                    if (s.canOutgas) {
                        s.outgasProgress += flux * Math.min(1 - ratio * 0.8, 1) * boost.yield();
                        while (s.outgasProgress >= OUTGAS_DURATION) {
                            s.outgasProgress -= OUTGAS_DURATION;
                            s.outgasDone++;
                        }
                        return;
                    }
                }
                case CONTROL -> {
                    if (s.level <= 0) return;
                    flux *= s.mult(SURGE);
                }
                case REFLECTOR -> {
                    if (ratio > 0 && moderated > 0) ratio = 0;
                    receive(g.cells[st.origin()], flux, ratio);
                    return;
                }
                case ABSORBER -> {
                    s.heat += ABSORBER_HEAT * flux;
                    return;
                }
                default -> {}
            }
        }
    }

    private static void receive(ColumnState s, double flux, double ratio) {
        double fast = s.fluxIn * s.fastRatio + flux * ratio;
        s.fluxIn += flux;
        s.fastRatio = s.fluxIn > 0 ? fast / s.fluxIn : 0;
    }

    /** Upstream {@code moveHeat} and {@code coolPassively}: even out with the four neighbours, then lose a little. */
    private static void moveHeat(Grid g, int i) {
        int x = i % g.width, z = i / g.width;
        ColumnState self = g.cells[i];
        ColumnState[] around = new ColumnState[4];
        int n = 0;
        double total = self.heat;
        for (int[] d : DIRS) {
            ColumnState o = g.at(x + d[0], z + d[1]);
            if (o == null) continue;
            around[n++] = o;
            total += o.heat;
        }
        if (n > 0) {
            double avg = total / (n + 1);
            self.heat += (avg - self.heat) * HEAT_FLOW;
            for (int k = 0; k < n; k++) around[k].heat += (avg - around[k].heat) * HEAT_FLOW;
        }
        self.heat -= PASSIVE_COOLING_INNER + (PASSIVE_COOLING - PASSIVE_COOLING_INNER) * (4 - n) / 4.0;
        if (self.heat < 20) self.heat = 20;
    }

    /** A boiler column: its Create heater level by its heat, and the heat it draws while the boiler above has water. */
    private static double boil(ColumnState s, Boost boost) {
        s.boilerLevel = s.heat < BOILING ? -1 : s.heat < BOILER_HOT ? 1 : s.heat < BOILER_SEETHING ? 2 : 3;
        s.boiled = 0;
        if (!s.boilerWet || s.boilerLevel < 1) return 0;
        s.boiled = Math.min(s.heat - BOILING, s.boilerLevel * BOILER_DRAW * boost.capacity());
        s.heat -= s.boiled;
        return s.boiled;
    }
}
