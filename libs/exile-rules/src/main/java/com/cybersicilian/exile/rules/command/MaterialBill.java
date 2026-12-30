package com.cybersicilian.exile.rules.command;

/** Net inputs for construction after finished parts have been allocated. A partial batch still costs a whole cut. */
public final class MaterialBill {
    private MaterialBill() {}

    public static long stairs(long missing) {
        return 6L * Math.ceilDiv(Math.max(0L, missing), 4L);
    }

    /** Signed balances are orders minus available goods. Spare planks and logs can cover intermediate parts. */
    public static long logs(long logs, long boards, long steps) {
        long cut = Math.max(0L, boards + stairs(steps));
        return Math.max(0L, logs + Math.ceilDiv(cut, 4L));
    }

    public static long stone(long blocks, long steps) { return Math.max(0L, blocks + stairs(steps)); }

    public static String species(String variant) {
        return variant.endsWith("_stone") ? variant.substring(0, variant.length() - 6) : variant;
    }
}
