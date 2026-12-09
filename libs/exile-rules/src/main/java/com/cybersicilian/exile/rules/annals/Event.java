package com.cybersicilian.exile.rules.annals;

import java.util.List;
import java.util.UUID;

/**
 * One thing the world has on record: what kind it was, the calendar day it is dated to (docs/calendar.md), where, whom
 * it concerned, and whether it was a major one. A Chronicle entry is one.
 */
public interface Event {
    /** The high bit of an id that belongs to the realms' own history, so it never clashes with the Chronicle's ids. */
    long REALM = 1L << 62;

    /** An id in the realms' own history: the ledger's number, marked. */
    static long realmId(long number) { return REALM | number; }

    default boolean realm() { return (id() & REALM) != 0; }

    long id();

    long dated();

    String kind();

    String dimension();

    int x();

    int z();

    List<UUID> people();

    boolean major();

    default boolean within(String dim, double px, double pz, double radius) {
        double dx = x() - px, dz = z() - pz;
        return dimension().equals(dim) && dx * dx + dz * dz <= radius * radius;
    }
}
