package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.List;

/**
 * A region as the realm layer sees it (Wilderness maps {@code geo.Region} to this). {@code capacity} is how many
 * people its land feeds; {@code freeSites} are the flat, watered spots worldgen marked for founding. {@code name} is
 * the region's display name as whoever builds the snapshot supplies it (in game, Exile Wilderness's named geography),
 * so a holding renders as the Steading of Hartmoor, never by its key.
 */
public record Land(LandId id, String regionKey, String name, int ring, String kindTag, int capacity,
                   List<LandId> neighbours, List<SiteSlot> freeSites) {
    public record SiteSlot(int index, String kindTag) {
    }

    public Land {
        name = name == null || name.isBlank() ? regionKey : name;
        neighbours = List.copyOf(neighbours);
        freeSites = List.copyOf(freeSites);
    }
}
