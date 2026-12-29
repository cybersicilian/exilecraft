package com.cybersicilian.exile_core.vehicle;

/** Run with tools/vehicle/test-loads.sh; exercises the production admission arithmetic. */
public final class LoadArithmeticTest {
    private static void expect(int expected, int actual) {
        if (actual != expected) throw new AssertionError("expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        int wool = LoadArithmetic.units(0.1F);
        for (int size = 1; size <= 64; size++) {
            long used = 0;
            int count = 0;
            while (count < 959) {
                int part = Math.min(size, 959 - count);
                used += (long) wool * part;
                count += part;
            }
            expect(1, LoadArithmetic.room(used, 96, wool));
            used += wool;
            expect(0, LoadArithmetic.room(used, 96, wool));
            expect(0, LoadArithmetic.room(used + wool, 96, wool));
        }
        // 40 stone, 20 wood, 160 ordinary items, and 360 wool fill 96 exactly.
        long mixed = 40L * LoadArithmetic.units(1F) + 20L * LoadArithmetic.units(0.5F)
                + 160L * LoadArithmetic.units(1F / 16F) + 359L * wool;
        expect(1, LoadArithmetic.room(mixed, 96, wool));
        expect(0, LoadArithmetic.room(mixed + wool, 96, wool));
        expect(0, LoadArithmetic.room(mixed + 2L * wool, 96, wool));
        expect(0, LoadArithmetic.room(0, 96, 0));
        expect(LoadArithmetic.units(1F / 64F), 5);
        System.out.println("Load admission partitions and mixed boundary passed");
    }
}
