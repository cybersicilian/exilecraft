package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.Comparator;

/** An alliance or truce between two houses, a &lt; b, until a turn. */
public record Pact(HouseId a, HouseId b, Kind kind, int untilTurn, boolean marriage) {
    public enum Kind { ALLIANCE, TRUCE }

    public static final Comparator<Pact> ORDER = Comparator.comparing(Pact::a).thenComparing(Pact::b)
            .thenComparing(Pact::kind);

    public Pact {
        if (a.compareTo(b) > 0) {
            HouseId t = a;
            a = b;
            b = t;
        }
    }

    public boolean between(HouseId x, HouseId y) {
        return (a.equals(x) && b.equals(y)) || (a.equals(y) && b.equals(x));
    }

    public boolean sameKey(Pact o) {
        return a.equals(o.a) && b.equals(o.b) && kind == o.kind;
    }
}
