package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.Comparator;
import java.util.Optional;

/**
 * A standing arrangement between two houses, a &lt; b, until a turn: an alliance or a truce; a trade pact, which opens
 * the roads between two realms (#1916); a tribute, by which {@code payer} renders a share of its seat's income each
 * season to the other house for its protection (#1917); or the goodwill a gift leaves (#1918).
 * Only a TRIBUTE names a payer, which is left off the wire for the rest, so older records read and write as before.
 */
public record Pact(HouseId a, HouseId b, Kind kind, int untilTurn, boolean marriage,
                   @Tree.Sparse Optional<HouseId> payer) {
    public enum Kind { ALLIANCE, TRUCE, TRADE, TRIBUTE, GOODWILL }

    public static final Comparator<Pact> ORDER = Comparator.comparing(Pact::a).thenComparing(Pact::b)
            .thenComparing(Pact::kind);

    public Pact {
        if (a.compareTo(b) > 0) {
            HouseId t = a;
            a = b;
            b = t;
        }
        if ((kind == Kind.TRIBUTE) != payer.isPresent()
                || (payer.isPresent() && !payer.get().equals(a) && !payer.get().equals(b))) {
            throw new IllegalArgumentException("a tribute names its payer, one of the two houses; no other pact does");
        }
    }

    /** A pact with no payer: every kind but a tribute. */
    public Pact(HouseId a, HouseId b, Kind kind, int untilTurn, boolean marriage) {
        this(a, b, kind, untilTurn, marriage, Optional.empty());
    }

    /** A tribute: {@code payer} renders to {@code protector}, who defends it. */
    public static Pact tribute(HouseId payer, HouseId protector, int untilTurn) {
        return new Pact(payer, protector, Kind.TRIBUTE, untilTurn, false, Optional.of(payer));
    }

    /** The house a tribute is rendered to; empty for every other pact. */
    public Optional<HouseId> protector() {
        return payer.map(p -> p.equals(a) ? b : a);
    }

    public boolean between(HouseId x, HouseId y) {
        return (a.equals(x) && b.equals(y)) || (a.equals(y) && b.equals(x));
    }

    public boolean sameKey(Pact o) {
        return a.equals(o.a) && b.equals(o.b) && kind == o.kind;
    }
}
