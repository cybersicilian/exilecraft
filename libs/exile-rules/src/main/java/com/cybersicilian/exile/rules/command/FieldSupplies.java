package com.cybersicilian.exile.rules.command;

/** Reserve food and field supplies from a finite public store. Quantities are observations, never withdrawals. */
public final class FieldSupplies {
    private FieldSupplies() {}

    public enum Binding { CORD, BARK, TWIST, PEEL, WAIT }

    /** Prefer ready ties, then fibre. Two strips cost two raw logs unless some bark is already in stores. */
    public static Binding binding(long cord, long bark, long fibre, long rawLogs) {
        if (cord >= 2) return Binding.CORD;
        if (bark >= 2) return Binding.BARK;
        if (fibre >= 3) return Binding.TWIST;
        if (rawLogs >= 2 - Math.max(0, bark)) return Binding.PEEL;
        return Binding.WAIT;
    }

    /** One seed per grass plant. Keep the last sowing seed and four per pair of recruitment loaves. */
    public static int cover(long seeds, int meals, int spaces) {
        long reserve = 1L + 4L * Math.ceilDiv(Math.max(0, meals), 2);
        if (spaces <= 0 || seeds <= reserve) return 0;
        return (int) Math.min(Math.min(spaces, 4), seeds - reserve);
    }
}
