package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.geo.Seeded;

/** A jittered regional centre supplies one tradition to each market and nearby crossing. */
public final class Districts {
    private Districts() {}
    private static final Section[] SECTIONS = Section.values();

    public static Section at(long seed, int x, int z) {
        int cx = x >> 9, cz = z >> 9;
        long nearest = Long.MAX_VALUE, selected = 0;
        for (int i=cx-1; i<=cx+1; i++) for (int j=cz-1; j<=cz+1; j++) {
            long key = Seeded.hash(seed,i,j,7817);
            long dx = x-(i*512+128+Seeded.index(key,256));
            long dz = z-(j*512+128+Seeded.index(Seeded.mix(key,1),256));
            long d = dx*dx+dz*dz;
            if (d < nearest) {
                nearest = d;
                selected = key;
            }
        }
        return SECTIONS[Seeded.index(Seeded.mix(selected,2),SECTIONS.length)];
    }
}
