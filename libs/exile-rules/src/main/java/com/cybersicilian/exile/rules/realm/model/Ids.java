package com.cybersicilian.exile.rules.realm.model;

/**
 * Typed ids over dense ints. One counter ({@link RealmState#nextId()}) hands out every realm id and every event id;
 * {@link LandId} and {@link TownId} come from the world. UUIDs stay in the glue's id table.
 */
public final class Ids {
    private Ids() {
    }

    /** Any dense int id; lists of them sort by {@link #v()}. */
    public interface Id {
        int v();
    }

    public record HouseId(int v) implements Id, Comparable<HouseId> {
        @Override public int compareTo(HouseId o) { return Integer.compare(v, o.v); }
    }

    public record PersonId(int v) implements Id, Comparable<PersonId> {
        @Override public int compareTo(PersonId o) { return Integer.compare(v, o.v); }
    }

    public record HoldingId(int v) implements Id, Comparable<HoldingId> {
        @Override public int compareTo(HoldingId o) { return Integer.compare(v, o.v); }
    }

    public record WarId(int v) implements Id, Comparable<WarId> {
        @Override public int compareTo(WarId o) { return Integer.compare(v, o.v); }
    }

    public record ArtifactId(int v) implements Id, Comparable<ArtifactId> {
        @Override public int compareTo(ArtifactId o) { return Integer.compare(v, o.v); }
    }

    public record GrudgeId(int v) implements Id, Comparable<GrudgeId> {
        @Override public int compareTo(GrudgeId o) { return Integer.compare(v, o.v); }
    }

    /** A place the history made ({@link Site}): a seat, a hamlet, a battlefield, a tomb. */
    public record SiteId(int v) implements Id, Comparable<SiteId> {
        @Override public int compareTo(SiteId o) { return Integer.compare(v, o.v); }
    }

    /** A beast the history knows ({@link Beast}): it wakes at a lair, raids the towns in reach, and is slain or lives on. */
    public record BeastId(int v) implements Id, Comparable<BeastId> {
        @Override public int compareTo(BeastId o) { return Integer.compare(v, o.v); }
    }

    /** A figure's secret design on another house ({@link Plot}): murder or theft, found or struck. */
    public record PlotId(int v) implements Id, Comparable<PlotId> {
        @Override public int compareTo(PlotId o) { return Integer.compare(v, o.v); }
    }

    /** A world region (Wilderness {@code Region}); {@link #NONE} for events that happen nowhere in particular. */
    public record LandId(int v) implements Id, Comparable<LandId> {
        public static final LandId NONE = new LandId(-1);
        @Override public int compareTo(LandId o) { return Integer.compare(v, o.v); }
    }

    /** A settlement (Commons {@code Settlement}). */
    public record TownId(int v) implements Id, Comparable<TownId> {
        @Override public int compareTo(TownId o) { return Integer.compare(v, o.v); }
    }

    /** A people's data key, as in {@code data/exile_legends/realm/peoples/<key>.json}. */
    public record CultureId(String v) implements Comparable<CultureId> {
        @Override public int compareTo(CultureId o) { return v.compareTo(o.v); }
    }
}
