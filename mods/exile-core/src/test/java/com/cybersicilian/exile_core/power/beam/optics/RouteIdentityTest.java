package com.cybersicilian.exile_core.power.beam.optics;

import java.util.List;

public final class RouteIdentityTest {
    public static void main(String[] args) {
        String a = RouteIdentity.through(RouteIdentity.start(1), 2, 3);
        String b = RouteIdentity.through(RouteIdentity.start(2), 1, 3);
        String ab = RouteIdentity.combine(List.of(a, b));
        if (!ab.equals(RouteIdentity.combine(List.of(b, a)))) throw new AssertionError("arrival order");
        if (ab.equals(RouteIdentity.combine(List.of(a, a)))) throw new AssertionError("source lost");
        if (a.equals(RouteIdentity.through(RouteIdentity.start(1), 2, 4))) throw new AssertionError("face lost");
        if (RouteIdentity.combine(List.of("a", "bc")).equals(RouteIdentity.combine(List.of("ab", "c"))))
            throw new AssertionError("ambiguous combination");
    }
}
