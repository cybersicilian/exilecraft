package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.List;
import java.util.Optional;

/**
 * A region as the realm layer sees it (Wilderness maps {@code geo.Region} to this). {@code capacity} is how many
 * people its land feeds; {@code freeSites} are the flat, watered spots worldgen marked for founding. {@code name} is
 * the region's display name as whoever builds the snapshot supplies it (in game, Exile Wilderness's named geography),
 * so a holding renders as the Steading of Hartmoor, never by its key.
 *
 * <p>{@code features} are what the land holds (rivers, fords, passes, peaks, coasts, ore, caves, marsh, craters), and
 * each {@link Link} says how it meets a neighbour: over open ground, across a ford or bridge, through a pass or by
 * sea. The history reads both (docs/lore-generation.md): houses settle by them, wars cross them, floods and fevers
 * start in them.
 */
public record Land(LandId id, String regionKey, String name, int ring, String kindTag, int capacity,
                   List<Link> links, List<SiteSlot> freeSites, List<Feature> features) {
    /**
     * A free site. {@code feature} is the index in the land's {@link #features} it sits on (a ford, a harbour, an ore
     * body), empty for open ground.
     */
    public record SiteSlot(int index, String kindTag, Optional<Integer> feature) {
        public SiteSlot(int index, String kindTag) {
            this(index, kindTag, Optional.empty());
        }
    }

    /** How two lands meet. */
    public enum Crossing {
        OPEN, FORD, BRIDGE, PASS, SEA;

        /** Defence of a town reached only across this, permille: a crossing favours whoever holds it. */
        public int defence() {
            return switch (this) {
                case OPEN -> 1000;
                case FORD, BRIDGE, SEA -> 1250;
                case PASS -> 1500;
            };
        }
    }

    /**
     * A neighbour and the way to it. {@code feature} is the index in this land's {@link #features} where the crossing
     * is (the ford, the pass), empty when it has no one place.
     */
    public record Link(LandId to, Crossing crossing, Optional<Integer> feature) {
        public static Link open(LandId to) {
            return new Link(to, Crossing.OPEN, Optional.empty());
        }
    }

    public Land {
        name = name == null || name.isBlank() ? regionKey : name;
        links = List.copyOf(links);
        freeSites = List.copyOf(freeSites);
        features = List.copyOf(features);
        for (SiteSlot s : freeSites) checkFeature(s.feature(), features);
        for (Link l : links) checkFeature(l.feature(), features);
    }

    /** A land with only open links and no features, as the realm rules saw lands before #1632. */
    public Land(LandId id, String regionKey, String name, int ring, String kindTag, int capacity,
                List<LandId> neighbours, List<SiteSlot> freeSites) {
        this(id, regionKey, name, ring, kindTag, capacity, neighbours.stream().map(Link::open).toList(), freeSites,
                List.of());
    }

    public List<LandId> neighbours() {
        return links.stream().map(Link::to).toList();
    }

    /** The link to {@code other}, if they are neighbours. */
    public Optional<Link> link(LandId other) {
        return links.stream().filter(l -> l.to().equals(other)).findFirst();
    }

    public boolean has(Feature.Kind kind) {
        return features.stream().anyMatch(f -> f.is(kind));
    }

    public Feature feature(int index) {
        return features.get(index);
    }

    private static void checkFeature(Optional<Integer> i, List<Feature> features) {
        if (i.isPresent() && (i.get() < 0 || i.get() >= features.size())) {
            throw new IllegalArgumentException("feature index " + i.get() + " outside " + features.size());
        }
    }
}
