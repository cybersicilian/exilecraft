package com.cybersicilian.exile.rules.sea;

import java.util.Optional;

/** The currently loaded world's saved capital site, published to settlement consumers. */
public final class HoldReservation {
    private static volatile HoldSite.Site site;
    private HoldReservation() {}
    public static void set(HoldSite.Site value) { site = value; }
    public static void clear() { site = null; }
    public static Optional<HoldSite.Site> site() { return Optional.ofNullable(site); }
    public static boolean near(int x, int z, int distance) {
        HoldSite.Site s = site;
        if (s == null) return false;
        long dx = (long) x - s.x(), dz = (long) z - s.z();
        return dx * dx + dz * dz <= (long) distance * distance;
    }
}
