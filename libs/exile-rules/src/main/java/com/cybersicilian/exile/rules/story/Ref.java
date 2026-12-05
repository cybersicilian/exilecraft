package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.BeastId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;

/**
 * A pointer into the ledger a questline is built from. Every role, objective, deed and reward names one, so nothing a
 * questline says can point outside the history (docs/exile-ai.md, rule 2). Refs sort by kind, then id.
 */
public sealed interface Ref extends Comparable<Ref> {
    int v();

    record PersonRef(PersonId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    record HouseRef(HouseId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    record HoldingRef(HoldingId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    record LandRef(LandId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    record TownRef(TownId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    record ArtifactRef(ArtifactId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    record WarRef(WarId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    /** A place the history made (#1680): a tomb, a battlefield, a ruin, a lair. */
    record SiteRef(SiteId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    /** A beast the history knows (#1682). */
    record BeastRef(BeastId id) implements Ref {
        @Override public int v() { return id.v(); }
    }

    static PersonRef of(PersonId id) { return new PersonRef(id); }

    static HouseRef of(HouseId id) { return new HouseRef(id); }

    static HoldingRef of(HoldingId id) { return new HoldingRef(id); }

    static LandRef of(LandId id) { return new LandRef(id); }

    static TownRef of(TownId id) { return new TownRef(id); }

    static ArtifactRef of(ArtifactId id) { return new ArtifactRef(id); }

    static WarRef of(WarId id) { return new WarRef(id); }

    static SiteRef of(SiteId id) { return new SiteRef(id); }

    static BeastRef of(BeastId id) { return new BeastRef(id); }

    private int rank() {
        return switch (this) {
            case PersonRef r -> 0;
            case HouseRef r -> 1;
            case HoldingRef r -> 2;
            case LandRef r -> 3;
            case TownRef r -> 4;
            case ArtifactRef r -> 5;
            case WarRef r -> 6;
            case SiteRef r -> 7;
            case BeastRef r -> 8;
        };
    }

    @Override
    default int compareTo(Ref o) {
        int k = Integer.compare(rank(), o.rank());
        return k != 0 ? k : Integer.compare(v(), o.v());
    }
}
