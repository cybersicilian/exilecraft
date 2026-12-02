package com.cybersicilian.exile.rules.realm.people;

import com.cybersicilian.exile.rules.realm.world.Feature;

import java.util.List;

/**
 * A kind of beast in the config's roster, as a people is (docs/lore-generation.md, "Beasts and their lairs"): where it
 * dens (the land features it wakes at, and whether it takes a ruin), how hard it is to kill ({@code might}, against a
 * hero's valour), how far it raids (land hops from its lair), how often it wakes and raids (permille a season) and the
 * epithet its slayer earns (a lang key). Lands lead: a kind wakes only where the land offers its den.
 */
public record BeastKind(String id, List<Feature.Kind> dens, boolean ruins, int might, int reach, int wakePermille,
                        int raidPermille, String epithet) {
    public BeastKind {
        dens = List.copyOf(dens);
    }

    /** Whether it dens at this feature. */
    public boolean densAt(Feature.Kind k) {
        return dens.contains(k);
    }
}
