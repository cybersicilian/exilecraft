package com.cybersicilian.exile_wilderness.world.island;

import java.util.SplittableRandom;

/**
 * One floating island's form, in blocks from its centre: pure maths, no world (IslandShapeTest). Water stands at the
 * island's level (dy 0) and land is at least one block over it, so a lake or stream is held everywhere but where it
 * pours over the rim.
 *
 * <ul>
 *   <li><b>Outline</b>: an ellipse drawn out up to {@link #STRETCH_MAX} along a heading, bent by angular waves into
 *   bays and capes, with a ragged edge a block deep. Every ray from the centre leaves it once, so no stray columns
 *   float off the rim.</li>
 *   <li><b>Top</b>: rolling ground on a dome whose crest sits off the centre, falling to the rim. A lake sits in a
 *   basin with a shore one block over the water, its stream runs down a valley, and an aerie stands on a flat pad.</li>
 *   <li><b>Underside</b>: a rounded mass with a few hanging lobes, the deepest near the middle, roughened in blobs a
 *   few blocks across (never single spikes), and a rim a few blocks thick.</li>
 *   <li><b>Growth</b> for overgrown islands: vine curtains down the rim, hanging roots under the soil at the edge,
 *   glow berry vines under the stone. On every island, starmoss in clumps under the hanging rock (docs/sky-life.md).</li>
 *   <li><b>Updrafts</b> rise off the windward rim (docs/sky-life.md): a few columns just outside the outline on the side
 *   the island's long axis faces into the wind.</li>
 * </ul>
 */
public final class IslandShape {
    /** Most an outline is drawn out along its long axis (and in along its short one). */
    static final double STRETCH_MAX = 1.3;
    /** Angular waves (harmonics 2 to 7) that bend the outline into bays and capes. */
    private static final double[] WAVE_MAX = {0.13, 0.10, 0.07, 0.05, 0.035, 0.025};
    /** How far the edge wanders per column, in blocks either way. */
    private static final double RAGGED = 0.8;
    /** The underside's rounded mass under the centre, as a share of the depth. */
    private static final double MASS = 0.45;
    /** The deepest a lobe hangs under the mass, as a share of the depth. */
    private static final double LOBE_MAX = 0.95;
    /** Thickness of the rim under the level on a big island: at least this, up to twice it (less on islets). */
    private static final double RIM = 2;
    /** Room under the underside for hanging growth. */
    static final int HANG = 8;

    final long seed;
    final int radius;
    final int depth;
    private final double[] amp = new double[WAVE_MAX.length];
    private final double[] phase = new double[WAVE_MAX.length];
    private final double stretch;
    private final double cosHeading;
    private final double sinHeading;
    private final double peakX;
    private final double peakZ;
    /** Height of the rolling ground at its crest, before the noise. */
    private final double hills;
    private final double[][] lobes;
    private final Lake lake;
    private final Pad pad;
    private final Stream stream;
    private final int padTop;

    public IslandShape(long seed, int radius, int depth) {
        this(seed, radius, depth, null, null);
    }

    private IslandShape(long seed, int radius, int depth, Lake lake, Pad pad) {
        this.seed = seed;
        this.radius = Math.max(2, radius);
        this.depth = Math.max(2, depth);
        SplittableRandom r = new SplittableRandom(seed);
        for (int k = 0; k < WAVE_MAX.length; k++) {
            amp[k] = WAVE_MAX[k] * (0.35 + 0.65 * r.nextDouble());
            phase[k] = r.nextDouble() * Math.PI * 2;
        }
        stretch = 1 + (STRETCH_MAX - 1) * r.nextDouble();
        double heading = r.nextDouble() * Math.PI;
        cosHeading = Math.cos(heading);
        sinHeading = Math.sin(heading);
        double pa = r.nextDouble() * Math.PI * 2;
        double pd = this.radius * 0.3 * r.nextDouble();
        peakX = Math.cos(pa) * pd;
        peakZ = Math.sin(pa) * pd;
        hills = Math.max(0.8, this.radius / 5.0);
        lobes = lobes(r, this.radius, this.depth);
        this.lake = lake;
        this.stream = lake == null || lake.spill() < 0 ? null : new Stream(this, lake, r);
        this.pad = pad;
        this.padTop = pad == null ? 0 : (int) Math.round(1 + lowland(pad.cx(), pad.cz()));
    }

    /** The hanging lobes: one big one near the middle, a few smaller round it. Each is {x, z, reach, length}. */
    private static double[][] lobes(SplittableRandom r, int radius, int depth) {
        int n = 1 + radius / 10 + r.nextInt(2);
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            boolean main = i == 0;
            double d = radius * (main ? 0.15 * r.nextDouble() : 0.2 + 0.35 * r.nextDouble());
            double reach = radius * (main ? 0.45 + 0.15 * r.nextDouble() : 0.2 + 0.15 * r.nextDouble());
            double length = depth * (main ? 0.75 + 0.2 * r.nextDouble() : 0.35 + 0.4 * r.nextDouble());
            out[i] = new double[] {Math.cos(a) * d, Math.sin(a) * d, Math.max(2, reach), length};
        }
        return out;
    }

    /** This island with a lake (its basin and stream) and an aerie's pad; either may be null. */
    public IslandShape with(Lake lake, Pad pad) {
        return new IslandShape(seed, radius, depth, lake, pad);
    }

    // ------------------------------------------------------------------------------------------------ bounds

    /** The farthest any column of the island (or its vines) can lie from its centre, for bounding boxes. */
    public int extent() {
        double bend = 1;
        for (double w : WAVE_MAX) {
            bend += w;
        }
        return (int) Math.ceil(radius * STRETCH_MAX * bend + RAGGED) + 2;
    }

    /** The most the top can stand over the island's level. */
    public int maxAbove() {
        return 2 + (int) Math.ceil(hills * 1.25);
    }

    /** The farthest the underside and what hangs from it can reach under the level; no seed changes it. */
    public int maxBelow() {
        return (int) Math.ceil(RIM * 2 + depth * (MASS * 1.25 + LOBE_MAX * 1.15) + 1.2) + HANG + 1;
    }

    // ------------------------------------------------------------------------------------------------ outline

    /** How far a column is towards the rim: 0 at the centre, 1 on the rim; 1 or more is open air. */
    public double reach(double dx, double dz) {
        double u = (dx * cosHeading + dz * sinHeading) / stretch;
        double v = (-dx * sinHeading + dz * cosHeading) * stretch;
        double d = Math.sqrt(u * u + v * v);
        if (d < 0.5) {
            return 0;
        }
        double a = Math.atan2(v, u);
        double bend = 1;
        for (int k = 0; k < amp.length; k++) {
            bend += amp[k] * Math.sin((k + 2) * a + phase[k]);
        }
        double ragged = 2 * RAGGED * (noise(dx, dz, 3.5, 1) - 0.5);
        return Math.max(0, d + ragged) / (radius * bend);
    }

    public boolean inside(int dx, int dz) {
        return reach(dx, dz) < 1;
    }

    /** How far the rim lies from the centre along an angle (radians, 0 along +x), to half a block. */
    public double rim(double angle) {
        double ux = Math.cos(angle);
        double uz = Math.sin(angle);
        double d = 0;
        while (d < extent() && reach(ux * d, uz * d) < 1) {
            d += 0.5;
        }
        return d;
    }

    // ------------------------------------------------------------------------------------------------ top

    /** Depth of water standing in a column: the lake's, 1 in its stream, else 0. Only for columns inside. */
    public int water(int dx, int dz) {
        if (lake == null) {
            return 0;
        }
        int d = lake.depthAt(this, dx, dz);
        if (d > 0) {
            return d;
        }
        return stream != null && stream.distance(dx, dz) < Stream.HALF_WIDTH ? 1 : 0;
    }

    /** A stream column with open air beside it: where the water pours over the rim. */
    public boolean lip(int dx, int dz) {
        if (stream == null || !inside(dx, dz) || water(dx, dz) != 1) {
            return false;
        }
        return !inside(dx + 1, dz) || !inside(dx - 1, dz) || !inside(dx, dz + 1) || !inside(dx, dz - 1);
    }

    /**
     * The top's height over the island's level at a column inside it: 0 where water stands, else at least 1 and at
     * most {@link #maxAbove()}. On an aerie's pad it is the pad's height exactly.
     */
    public int top(int dx, int dz) {
        if (water(dx, dz) > 0) {
            return 0;
        }
        double h = 1 + lowland(dx, dz);
        if (pad != null) {
            double ring = Math.max(Math.abs(dx - pad.cx()), Math.abs(dz - pad.cz()));
            h = padTop + (h - padTop) * fade(ring, pad.half(), pad.half() + Pad.BLEND);
        }
        return Math.max(1, (int) Math.round(h));
    }

    /** The pad's height over the level (the aerie's floor), or 0 without a pad. */
    public int padTop() {
        return padTop;
    }

    /** The rolling ground over the level, brought down into the lake's basin and the stream's valley. */
    private double lowland(double dx, double dz) {
        double h = relief(dx, dz);
        if (lake != null) {
            double q = Math.hypot(dx - lake.cx(), dz - lake.cz()) / lake.radius();
            double bank = Math.max(3, lake.radius() * 0.7) / lake.radius();
            h *= fade(q, 1, 1 + bank);
        }
        if (stream != null) {
            h *= fade(stream.distance(dx, dz), Stream.HALF_WIDTH, 7);
        }
        return h;
    }

    /** The ground's natural rise over the level: a dome off the centre with rolling hills, down to 0 at the rim. */
    private double relief(double dx, double dz) {
        double t = reach(dx, dz);
        if (t >= 1) {
            return 0;
        }
        double dp = Math.hypot(dx - peakX, dz - peakZ) / (radius * 1.1);
        double dome = Math.max(0, 1 - dp * dp);
        double roll = noise(dx, dz, Math.max(6, radius / 2.2), 3);
        double knobs = noise(dx, dz, Math.max(4, radius / 5.0), 9) - 0.5;
        double h = hills * (0.6 * dome + 0.5 * roll + 0.25 * knobs);
        return Math.max(0, h) * fade(t, 1.0, 0.78);
    }

    // ------------------------------------------------------------------------------------------------ underside

    /** How far under the level the underside hangs at a column inside the island: at least 2. */
    public int bottom(int dx, int dz) {
        double t = Math.min(1, reach(dx, dz));
        double body = 1 - t * t;
        double rim = Math.min(RIM, radius / 4.0) * (1 + noise(dx, dz, 4, 10));
        double mass = depth * MASS * Math.pow(body, 0.7) * (0.75 + 0.5 * noise(dx, dz, Math.max(4, radius / 3.0), 4));
        double lobe = 0;
        for (double[] l : lobes) {
            double q = Math.hypot(dx - l[0], dz - l[1]) / l[2];
            if (q < 1) {
                lobe = Math.max(lobe, l[3] * Math.pow(1 - q, 1.4));
            }
        }
        lobe *= Math.min(1, 2.5 * (1 - t)) * (0.85 + 0.3 * noise(dx, dz, 3, 11));
        double crag = 2.4 * (noise(dx, dz, 2.5, 12) - 0.5) * Math.min(1, body * 3);
        return Math.max(2, (int) Math.round(rim + mass + lobe + crag));
    }

    /** Blocks of soil under the top block before the rock starts: 2 to 4, wandering. */
    public int soil(int dx, int dz) {
        return 2 + (int) Math.round(2 * noise(dx, dz, 5, 21));
    }

    /** The band of rock a block lies in (horizontal, gently warped): its strata index, any integer. */
    public int stratum(int dx, int dy, int dz) {
        return Math.floorDiv((int) Math.floor(dy + 4 * noise(dx, dz, 6, 15)), 3);
    }

    // ------------------------------------------------------------------------------------------------ growth

    /** Whether hanging roots grow under a column whose soil reaches the underside. */
    public boolean roots(int dx, int dz) {
        return hash(dx, dz, 16) < 0.45;
    }

    /**
     * Length of a gnarled hanging-root tendril under an island's rock belly (#3393), 0 for none, at most
     * {@link #HANG} so it stays inside {@link #maxBelow()}. Clustered in loose curtains near the rim and lobes.
     */
    public int rootTendril(int dx, int dz) {
        if (bottom(dx, dz) < 3) return 0;
        return noise(dx, dz, 3.5, 29) > 0.66 && hash(dx, dz, 30) < 0.35 ? 2 + (int) (hash(dx, dz, 31) * 4) : 0;
    }

    /** Length of a glow berry vine under a column of the hanging rock (not the rim), 0 for none. */
    public int glowVine(int dx, int dz) {
        return hash(dx, dz, 17) < 0.008 && bottom(dx, dz) >= 8 ? 2 + (int) (hash(dx, dz, 18) * 6) : 0;
    }

    /** Length of a vine down the rim from an open column beside it, 0 for none; vines hang in curtains. */
    public int vine(int dx, int dz) {
        return noise(dx, dz, 3, 19) > 0.64 ? 2 + (int) (hash(dx, dz, 20) * 7) : 0;
    }

    /**
     * The compass direction nearest the island's heading: the way naturally grown kitegrass leans (docs/sky-life.md).
     * Updrafts rise off the windward rim and may be offset along it.
     */
    public net.minecraft.core.Direction lean() {
        return net.minecraft.core.Direction.getNearest(cosHeading, 0, sinHeading);
    }

    /** Whether starmoss hangs under a column of the hanging rock: clumps a few blocks across, over about a fifth of it. */
    public boolean starmoss(int dx, int dz) {
        return bottom(dx, dz) >= 3 && noise(dx, dz, 4, 23) > 0.7 && hash(dx, dz, 24) < 0.75;
    }

    /**
     * Which of {@code kinds} wild plants stands on a column's top, or -1 for none: patches a few blocks across over
     * about one column in twenty-five, each patch of one kind (the kind is drawn per 8-block cell).
     */
    public int wild(int dx, int dz, int kinds) {
        if (kinds <= 0 || noise(dx, dz, 3, 26) < 0.78 || hash(dx, dz, 27) > 0.6) return -1;
        return (int) (hash(Math.floorDiv(dx, 8), Math.floorDiv(dz, 8), 28) * kinds);
    }

    /**
     * Whether an updraft rises from an open column just off the rim: beside the outline, on the windward side (the
     * end of the long axis that faces the heading), at about half of such columns.
     */
    public boolean updraft(int dx, int dz) {
        if (inside(dx, dz) || !(inside(dx + 1, dz) || inside(dx - 1, dz) || inside(dx, dz + 1) || inside(dx, dz - 1))) {
            return false;
        }
        double len = Math.sqrt(dx * dx + dz * dz);
        double facing = len == 0 ? 0 : (dx * cosHeading + dz * sinHeading) / len;
        return facing > 0.85 && hash(dx, dz, 25) < 0.5;
    }

    // ------------------------------------------------------------------------------------------------ noise

    /** Smooth noise in [0, 1) over this island's seed, at a scale in blocks; salt keeps the uses apart. */
    double noise(double x, double z, double scale, int salt) {
        double fx = x / scale;
        double fz = z / scale;
        int x0 = (int) Math.floor(fx);
        int z0 = (int) Math.floor(fz);
        double u = smooth(fx - x0);
        double v = smooth(fz - z0);
        double a = hash(x0, z0, salt);
        double b = hash(x0 + 1, z0, salt);
        double c = hash(x0, z0 + 1, salt);
        double d = hash(x0 + 1, z0 + 1, salt);
        return lerp(v, lerp(u, a, b), lerp(u, c, d));
    }

    /** A value in [0, 1) fixed by this island's seed, a lattice point and a salt. */
    double hash(int x, int z, int salt) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    /** 0 at {@code from}, 1 at {@code to} (either way round), smooth between. */
    static double fade(double x, double from, double to) {
        double t = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return smooth(t);
    }

    // ------------------------------------------------------------------------------------------------ parts

    /**
     * A lake set into an island's top, from the island's centre: its own centre, radius and depth, and the heading
     * of the stream that carries it over the rim (degrees, 0 along +x, 90 along +z; -1 keeps it). The bed is a bowl,
     * deepest in the middle, with a ragged shore.
     */
    public record Lake(int cx, int cz, int radius, int depth, int spill) {
        /** Water depth at a column (0 off the lake). */
        public int depthAt(IslandShape island, int dx, int dz) {
            double shore = radius * (1 + 0.15 * (island.noise(dx, dz, 3.0, 7) - 0.5));
            double q = Math.hypot(dx - cx, dz - cz) / shore;
            if (q >= 1) {
                return 0;
            }
            return Math.max(1, (int) Math.round(depth * (1 - q * q)));
        }

        /** Whether a lake of this radius at (cx, cz) keeps a bank all round on this island. */
        public static boolean fits(IslandShape island, int cx, int cz, int radius) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                double r = radius * 1.15 + 1;
                if (island.reach(cx + r * Math.cos(a), cz + r * Math.sin(a)) >= 0.75) {
                    return false;
                }
            }
            return true;
        }
    }

    /** A square of level ground for a building: its centre and half its width; the ground blends in round it. */
    public record Pad(int cx, int cz, int half) {
        static final int BLEND = 4;
    }

    /** A lake's stream: from the lake's middle out along its heading to the rim, meandering once past the shore. */
    private static final class Stream {
        static final double HALF_WIDTH = 0.85;
        final double cx;
        final double cz;
        final double ux;
        final double uz;
        final double start;
        final double sway;
        final double wave;
        final double phase;
        final double end;

        Stream(IslandShape island, Lake lake, SplittableRandom r) {
            cx = lake.cx();
            cz = lake.cz();
            double a = Math.toRadians(lake.spill());
            ux = Math.cos(a);
            uz = Math.sin(a);
            start = lake.radius() + 2;
            sway = Math.min(2.5, island.radius / 10.0) * (0.5 + 0.5 * r.nextDouble());
            wave = 12 + 8 * r.nextDouble();
            phase = r.nextDouble() * Math.PI * 2;
            double s = 0;
            double limit = island.extent() * 2.0;
            while (s < limit && island.reach(cx + ux * s - uz * offset(s), cz + uz * s + ux * offset(s)) < 1) {
                s += 0.5;
            }
            end = s;
        }

        /** The centre line's sideways offset at a distance along the heading. */
        double offset(double s) {
            return sway * Math.sin(2 * Math.PI * s / wave + phase) * fade(s, 0, start);
        }

        /** Distance from a column to the stream's centre line, or a large number off its run. */
        double distance(double dx, double dz) {
            double px = dx - cx;
            double pz = dz - cz;
            double s = px * ux + pz * uz;
            if (s < 0 || s > end + 1.5) {
                return Double.MAX_VALUE;
            }
            double side = -px * uz + pz * ux;
            double slope = sway * 2 * Math.PI / wave * Math.cos(2 * Math.PI * s / wave + phase) * fade(s, 0, start);
            return Math.abs(side - offset(s)) / Math.sqrt(1 + slope * slope);
        }
    }
}
