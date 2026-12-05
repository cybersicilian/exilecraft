package com.cybersicilian.exile.rules.annals;

import java.util.List;
import java.util.UUID;

/**
 * One thing the world has on record: what kind it was, the calendar day it is dated to (docs/calendar.md), where, whom
 * it concerned, and whether it was a major one. A Chronicle entry is one.
 */
public interface Event {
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
