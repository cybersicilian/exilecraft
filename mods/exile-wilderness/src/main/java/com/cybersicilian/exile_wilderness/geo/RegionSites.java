package com.cybersicilian.exile_wilderness.geo;

import java.util.ArrayList;
import java.util.List;

/**
 * Where region sites stand: slots on a lattice half a region apart, grouped three by three into blocks. Each block
 * keeps one site for certain (so no ground is far from one); its other slots hold a site with a chance drawn from a
 * slow seeded density field. Where the density is low the sites stand up to 1.5 region sizes apart (broad plains);
 * where it is high, half a region apart (a crowd of small ones). Each site also has a reach weight, so neighbours
 * of equal spacing still grow to different sizes. All of it is a pure function of the seed.
 *
 * <p>On the ball (docs/globe.md § Generated on the sphere) a slot r out stands for areaScale(r) as much ball as one
 * at the Foundry, so it is kept with that chance, and sites stand as thick per area of ball from the Wake to the
 * Outlands; reach is great-circle distance.
 */
final class RegionSites {
    /** A site: its slot (the region key's sx, sz), its position in blocks, and its reach weight. */
    record Site(int sx, int sz, double x, double z, double weight) {
    }

    /** Slots per block side: a block always holds one site, so spacing tops out at BLOCK slots. */
    static final int BLOCK = 3;
    /** Most chance an optional slot holds a site, in the densest country. */
    static final double MAX_DENSITY = 0.5;
    /** Slots per side of a density-field cell: how far the crowded or open country runs. */
    static final double DENSITY_SCALE = 8.0;

    private final long seed;
    private final int pitch;
    private final Ball ball;

    /** size: the mean spacing the layout is tuned round; slots stand size / 2 apart, on the map. */
    RegionSites(long seed, int size, Ball ball) {
        this.seed = seed;
        this.pitch = Math.max(16, size / 2);
        this.ball = ball;
    }

    /** True when the slot holds a site. */
    boolean occupied(int sx, int sz) {
        if (!ball.flat() && Seeded.unit(Seeded.hash(seed, sx, sz, 118)) >= ball.keep((sx + 0.5) * pitch, (sz + 0.5) * pitch)) {
            return false; // thinned by the rim's shrink, so sites stand evenly on the ball
        }
        int bx = Math.floorDiv(sx, BLOCK);
        int bz = Math.floorDiv(sz, BLOCK);
        int pick = Seeded.index(Seeded.hash(seed, bx, bz, 111), BLOCK * BLOCK);
        if (sx - bx * BLOCK == pick % BLOCK && sz - bz * BLOCK == pick / BLOCK) {
            return true;
        }
        return Seeded.unit(Seeded.hash(seed, sx, sz, 112)) < density(sx, sz);
    }

    /** The slot's site, the try-th jitter of it (Regions steps off a river with a later try). */
    Site at(int sx, int sz, int attempt) {
        int salt = 101 + attempt * 7;
        double x = (sx + 0.1 + 0.8 * Seeded.unit(Seeded.hash(seed, sx, sz, salt))) * pitch;
        double z = (sz + 0.1 + 0.8 * Seeded.unit(Seeded.hash(seed, sx, sz, salt + 1))) * pitch;
        double w = 0.75 + 0.6 * Seeded.unit(Seeded.hash(seed, sx, sz, 113));
        return new Site(sx, sz, x, z, w);
    }

    /** Every occupied slot whose site stands within radius blocks of (x, z), on the ball. */
    List<Site> near(double x, double z, double radius, SiteSource source) {
        double[] box = ball.box(x, z, radius);
        List<Site> out = new ArrayList<>();
        for (int i = (int) Math.floor(box[0] / pitch) - 1; i <= (int) Math.floor(box[2] / pitch) + 1; i++) {
            for (int j = (int) Math.floor(box[1] / pitch) - 1; j <= (int) Math.floor(box[3] / pitch) + 1; j++) {
                if (occupied(i, j)) {
                    Site s = source.site(i, j);
                    if (ball.dist(x, z, s.x(), s.z()) <= radius) {
                        out.add(s);
                    }
                }
            }
        }
        return out;
    }

    /** Resolves an occupied slot to its settled site (Regions' cache, which steps sites off rivers). */
    interface SiteSource {
        Site site(int sx, int sz);
    }

    /**
     * The density field at a slot: smooth value noise (on the ball, on a sphere's map), squared so open country is
     * commoner than crowded.
     */
    double density(int sx, int sz) {
        double n = ball.flat() ? Seeded.noise(seed, sx / DENSITY_SCALE, sz / DENSITY_SCALE, 114)
                : ball.field(seed, (sx + 0.5) * pitch, (sz + 0.5) * pitch, DENSITY_SCALE * pitch, 114);
        return MAX_DENSITY * n * n;
    }
}
