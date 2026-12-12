package com.cybersicilian.exile_frontier.dissonance;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * The shape of a sour chasm and its arteries, drawn from its seed alone, so every chunk the structure touches
 * computes the same chasm and carves its own share ({@link SourChasmPiece}). Pure geometry: no level, no blocks.
 *
 * <p><b>The chasm</b> (Ian, 2026-12-12: "deepen the Dissonance's chasms dramatically"): a crooked slot along a line
 * {@code 2 x halfLength} long, {@link #MIN_DEPTH} to {@link #MAX_DEPTH} blocks deep at its middle and shallower toward
 * its ends, wide at the lip and narrowing as it goes down, its line drifting sideways with depth so a player can't
 * see the floor from the rim. <b>The arteries</b> ("give way into a crimson like artery system that connects to the
 * biter tunnels"): two or three round tunnels leaving the chasm's floor, wandering outward and down for
 * {@link #MIN_ARTERY} to {@link #MAX_ARTERY} blocks and narrowing as they go, each ending in a brood chamber.
 *
 * <p>{@link #depthShare(List, int, int, int)} gives the colour ramp's position for any carved block: 0 at the lip, 1 at the chasm's floor,
 * and past 1 down the arteries to {@link #CHAMBER_SHARE} in the brood chambers (amethyst, then blood ruby, then the
 * hive).
 */
final class ChasmShape {
    static final int MIN_DEPTH = 56, MAX_DEPTH = 88;
    static final int MIN_ARTERY = 70, MAX_ARTERY = 120;
    /** Lowest y a chasm or artery may reach above the world's floor, so it never opens onto bedrock. */
    static final int FLOOR_MARGIN = 10;
    /** The depth share at an artery's far end and in its chamber: deep in the biter palette. */
    static final double CHAMBER_SHARE = 1.6;
    /** Node spacing along an artery. */
    private static final double STEP = 1.5;

    final int cx, cz, surface, floorY;
    final double ax, az, nx, nz;
    final double halfLength, lipWidth, wobble, bend, drift, driftPhase;
    final int depth;
    final List<Artery> arteries = new ArrayList<>();

    /** One artery: its nodes (x, y, z, radius) from the chasm floor out, and its chamber at the end. */
    record Artery(double[][] nodes, double chamberX, double chamberY, double chamberZ, double chamberRadius) {
    }

    ChasmShape(long seed, int cx, int surface, int cz, int minY) {
        RandomSource r = RandomSource.create(seed);
        this.cx = cx;
        this.cz = cz;
        this.surface = surface;
        double angle = r.nextDouble() * Math.PI;
        ax = Math.cos(angle);
        az = Math.sin(angle);
        nx = -az;
        nz = ax;
        halfLength = 14 + r.nextDouble() * 10;
        lipWidth = 3.5 + r.nextDouble() * 2.5;
        wobble = r.nextDouble() * Mth.TWO_PI;
        bend = 1.0 + r.nextDouble() * 2.0;
        drift = 2.0 + r.nextDouble() * 3.0;
        driftPhase = r.nextDouble() * Mth.TWO_PI;
        depth = Math.min(Mth.nextInt(r, MIN_DEPTH, MAX_DEPTH), surface - minY - FLOOR_MARGIN - 12);
        floorY = surface - depth;
        int count = 2 + r.nextInt(2);
        for (int i = 0; i < count; i++) {
            arteries.add(artery(r, i, count, minY));
        }
    }

    /** How deep the chasm runs at {@code t} along its line: full in the middle, steep ends. */
    double depthAt(double t) {
        double along = t / halfLength;
        return depth * Math.sqrt(Math.max(0, 1 - along * along * along * along));
    }

    /** The chasm's sideways offset at {@code t} along it and {@code share} of the way down. */
    double sideAt(double t, double share) {
        return Math.sin(wobble + t * 0.18) * bend + Math.sin(driftPhase + share * 3.2) * drift * share;
    }

    /** Half the chasm's width at {@code t} along it, {@code share} of the way down: wide at the lip, narrow below. */
    double halfWidthAt(double t, double share) {
        double along = t / halfLength;
        double taper = Math.sqrt(Math.max(0, 1 - along * along));
        return lipWidth * taper * (1 - 0.55 * share) + 0.7;
    }

    /** Whether the chasm itself (not an artery) holds this block; {@code top} is the column's ground. */
    boolean inChasm(int x, int y, int z, int top) {
        double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
        double t = dx * ax + dz * az;
        if (Math.abs(t) > halfLength) return false;
        double deep = depthAt(t);
        if (deep < 3) return false;
        double share = (surface - y) / deep;
        if (share > 1 || y > Math.max(top, surface) + 3) return false;
        share = Math.max(0, share);
        double s = dx * nx + dz * nz - sideAt(t, share);
        double hw = halfWidthAt(t, share);
        // Round the floor: the last eighth of the way down closes in.
        if (share > 0.875) hw *= Math.sqrt(Math.max(0, 1 - (share - 0.875) / 0.125));
        return Math.abs(s) <= hw;
    }

    /**
     * The arteries' nodes and chambers that come near the columns {@code minX..maxX, minZ..maxZ} (with a margin for
     * the lining), so a chunk tests a handful of spheres rather than every node of every artery. Each entry is
     * {x, y, z, radius, rampShare, yStretch}: the chambers are squashed (yStretch 1.5), the nodes round.
     */
    List<double[]> near(int minX, int minZ, int maxX, int maxZ) {
        List<double[]> out = new ArrayList<>();
        for (Artery a : arteries) {
            int n = a.nodes.length;
            for (int i = 0; i < n; i++) {
                double[] q = a.nodes[i];
                if (q[0] + q[3] + 2 < minX || q[0] - q[3] - 2 > maxX + 1 || q[2] + q[3] + 2 < minZ || q[2] - q[3] - 2 > maxZ + 1) continue;
                out.add(new double[] {q[0], q[1], q[2], q[3], 1 + (CHAMBER_SHARE - 1) * i / Math.max(1, n - 1), 1});
            }
            double cr = a.chamberRadius;
            if (a.chamberX + cr + 2 < minX || a.chamberX - cr - 2 > maxX + 1 || a.chamberZ + cr + 2 < minZ || a.chamberZ - cr - 2 > maxZ + 1) continue;
            out.add(new double[] {a.chamberX, a.chamberY, a.chamberZ, cr, CHAMBER_SHARE, 1.5});
        }
        return out;
    }

    /** Whether one of these spheres (from {@link #near}) holds this block. */
    static boolean inSpheres(List<double[]> spheres, int x, int y, int z) {
        double px = x + 0.5, py = y + 0.5, pz = z + 0.5;
        for (double[] q : spheres) {
            double ex = px - q[0], ey = (py - q[1]) * q[5], ez = pz - q[2];
            if (ex * ex + ey * ey + ez * ez <= q[3] * q[3]) return true;
        }
        return false;
    }

    /**
     * Where this block sits on the colour ramp: past 1 when it is near an artery (1 at the chasm's floor,
     * {@link #CHAMBER_SHARE} at its chamber), else its share of the chasm's depth (0 at the lip, 1 at the floor).
     */
    double depthShare(List<double[]> spheres, int x, int y, int z) {
        double best = -1, px = x + 0.5, py = y + 0.5, pz = z + 0.5;
        for (double[] q : spheres) {
            double ex = px - q[0], ey = (py - q[1]) * q[5], ez = pz - q[2], reach = q[3] + 1.5;
            if (ex * ex + ey * ey + ez * ez <= reach * reach) best = Math.max(best, q[4]);
        }
        if (best >= 0) return best;
        return Mth.clamp((surface - y) / (double) depth, 0, 1);
    }

    /** Whether the chasm's slot comes near the columns {@code minX..maxX, minZ..maxZ} at all. */
    boolean chasmNear(int minX, int minZ, int maxX, int maxZ) {
        double reach = halfLength + lipWidth + bend + drift + 3;
        return cx + reach >= minX && cx - reach <= maxX && cz + reach >= minZ && cz - reach <= maxZ;
    }

    /** The bounds every carved block lies in, as {minX, minY, minZ, maxX, maxY, maxZ}. */
    int[] bounds() {
        double reach = halfLength + lipWidth + bend + drift + 2;
        double minX = cx - reach, maxX = cx + reach, minZ = cz - reach, maxZ = cz + reach, minY = floorY - 2;
        for (Artery a : arteries) {
            for (double[] n : a.nodes) {
                minX = Math.min(minX, n[0] - n[3]);
                maxX = Math.max(maxX, n[0] + n[3]);
                minZ = Math.min(minZ, n[2] - n[3]);
                maxZ = Math.max(maxZ, n[2] + n[3]);
                minY = Math.min(minY, n[1] - n[3]);
            }
            minX = Math.min(minX, a.chamberX - a.chamberRadius);
            maxX = Math.max(maxX, a.chamberX + a.chamberRadius);
            minZ = Math.min(minZ, a.chamberZ - a.chamberRadius);
            maxZ = Math.max(maxZ, a.chamberZ + a.chamberRadius);
            minY = Math.min(minY, a.chamberY - a.chamberRadius);
        }
        return new int[] {Mth.floor(minX) - 2, Mth.floor(minY) - 2, Mth.floor(minZ) - 2,
                Mth.ceil(maxX) + 2, surface + 8, Mth.ceil(maxZ) + 2};
    }

    private Artery artery(RandomSource r, int index, int count, int minY) {
        // Leave from the floor at a spread of points along the chasm, heading off roughly across it, alternate sides.
        double t = halfLength * 0.6 * (count == 1 ? 0 : (2.0 * index / (count - 1) - 1));
        double startY = surface - depthAt(t) * 0.9;
        double x = cx + ax * t + nx * sideAt(t, 0.9), z = cz + az * t + nz * sideAt(t, 0.9), y = startY;
        double side = index % 2 == 0 ? 1 : -1;
        double heading = Math.atan2(nz * side, nx * side) + (r.nextDouble() - 0.5) * 1.4;
        int length = Mth.nextInt(r, MIN_ARTERY, MAX_ARTERY);
        double turnPhase = r.nextDouble() * Mth.TWO_PI, turn = 0.04 + r.nextDouble() * 0.05;
        double slope = 0.08 + r.nextDouble() * 0.18;
        double floor = minY + FLOOR_MARGIN + 6;
        List<double[]> nodes = new ArrayList<>();
        for (double d = 0; d <= length; d += STEP) {
            double f = d / length;
            double radius = 2.8 - 1.0 * f + 0.4 * Math.sin(d * 0.21 + turnPhase); // swells and pinches like a vessel
            nodes.add(new double[] {x, y, z, Math.max(1.6, radius)});
            heading += Math.sin(turnPhase + d * 0.07) * turn;
            x += Math.cos(heading) * STEP;
            z += Math.sin(heading) * STEP;
            y = Math.max(floor, y - slope * STEP + Math.sin(turnPhase * 2 + d * 0.11) * 0.25);
        }
        double radius = 5 + r.nextDouble() * 1.5;
        return new Artery(nodes.toArray(new double[0][]), x, Math.max(floor + radius / 1.5, y), z, radius);
    }
}
