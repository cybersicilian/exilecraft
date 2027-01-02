package com.cybersicilian.exile_core.power.beam.optics;

public final class ChargeDebitTest {
    public static void main(String[] args) {
        check(5, 10, 5, 20, 20);
        check(3, 10, 5, 3, 20);
        check(2, 10, 5, 20, 2);
        check(0, 4, 5, 20, 20);
        check(0, 10, 5, 20, 0);
    }

    private static void check(int expected, int cost, int charged, int offered, int reserved) {
        int actual = ChargeDebit.take(cost, charged, offered, reserved);
        if (actual != expected) throw new AssertionError("expected " + expected + ", got " + actual);
    }
}
