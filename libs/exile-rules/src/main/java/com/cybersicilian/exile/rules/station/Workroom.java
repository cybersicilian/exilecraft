package com.cybersicilian.exile.rules.station;

import java.util.Set;

/**
 * Every diegetic process has its own dedicated workroom (Ian, 2026-12-03). A station's workroom is the enclosed room
 * it stands in, and it is dedicated to one family when no other family's station stands in it: a joinery holds benches,
 * a smithy anvils and forges, a kitchen its tables. Storage, light and furniture belong to no family and never spoil
 * a room. Pure: the game scans the room and names the families of the stations it finds.
 */
public final class Workroom {
    private Workroom() {}

    /** Whether an {@code enclosed} room holding stations of {@code families} is {@code family}'s own workroom. */
    public static boolean dedicated(boolean enclosed, Set<String> families, String family) {
        if (!enclosed) return false;
        for (String f : families) if (!f.equals(family)) return false;
        return true;
    }
}
