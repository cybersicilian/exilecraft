package com.cybersicilian.exile_wilderness.geo;

/**
 * A named region: a patch of the map from a single ring cell to a few kilometres across, grown over the terrain from
 * its site (Regions), made of whole ring cells (so its border is where the biomes change) and never straddling two
 * rings. Its kind comes from its terrain, its name from the seed in the voice of its ring. (x, z) is the middle of its land; peak is its highest point when it is high ground, else null.
 */
public record Region(Key key, RegionKind kind, String voice, String stem, String name, int x, int z, Peak peak) {
    /** Which region: its site's slot on the region lattice (RegionSites) and its ring. */
    public record Key(int sx, int sz, int ring) {
        public String id() {
            return sx + "," + sz + "," + ring;
        }
    }

    /** A region's highest point, named. */
    public record Peak(String name, int x, int y, int z) {
    }

    /** The name as a title reads it: "The Greywether Fells". */
    public String title() {
        return Voice.capitalise(name);
    }
}
