package com.cybersicilian.exile_wilderness.geo;

import java.util.ArrayList;
import java.util.List;

/**
 * Where region sites stand: slots on a lattice half a region apart, grouped three by three into blocks. Each block
 * keeps one site for certain (so no ground is far from one); its other slots hold a site with a chance drawn from a
 * slow seeded density field. Where the density is low the sites stand up to 1.5 region sizes apart (broad plains);
 * where it is high, half a region apart (a crowd of small ones). Each site also has a reach weight, so neighbours
 * of equal spacing still grow to different sizes. All of it is a pure function of the seed.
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

    /** size: the mean spacing the layout is tuned round; slots stand size / 2 apart. */
    RegionSites(long seed, int size) {
        this.seed = seed;
        this.pitch = Math.max(16, size / 2);
    }

    /** True when the slot holds a site. */
    boolean occupied(int sx, int sz) {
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

    /** Every occupied slot whose jitter box comes within radius blocks of (x, z). */
    List<Site> near(double x, double z, double radius, SiteSource source) {
        int r = (int) Math.ceil(radius / pitch) + 1;
        int cx = (int) Math.floor(x / pitch);
        int cz = (int) Math.floor(z / pitch);
        List<Site> out = new ArrayList<>();
        for (int i = cx - r; i <= cx + r; i++) {
            for (int j = cz - r; j <= cz + r; j++) {
                if (occupied(i, j)) {
                    Site s = source.site(i, j);
                    if (Math.hypot(s.x() - x, s.z() - z) <= radius) {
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

    /** The density field at a slot: smooth value noise, squared so open country is commoner than crowded. */
    double density(int sx, int sz) {
        double n = Seeded.noise(seed, sx / DENSITY_SCALE, sz / DENSITY_SCALE, 114);
        return MAX_DENSITY * n * n;
    }
}
