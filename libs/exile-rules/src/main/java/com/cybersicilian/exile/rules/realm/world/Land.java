package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.List;

/**
 * A region as the realm layer sees it (Wilderness maps {@code geo.Region} to this). {@code capacity} is how many
 * people its land feeds; {@code freeSites} are the flat, watered spots worldgen marked for founding.
 */
public record Land(LandId id, String regionKey, int ring, String kindTag, int capacity, List<LandId> neighbours,
                   List<SiteSlot> freeSites) {
    public record SiteSlot(int index, String kindTag) {
    }

    public Land {
        neighbours = List.copyOf(neighbours);
        freeSites = List.copyOf(freeSites);
    }
}
