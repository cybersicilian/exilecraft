package com.cybersicilian.exile_core.power.beam.optics;

/** Bounds a feed's contribution to the amount still needed and reserved. */
final class ChargeDebit {
    private ChargeDebit() {}

    static int take(int cost, int charged, int offered, int reserved) {
        return Math.max(0, Math.min(Math.max(0, cost - charged), Math.min(offered, reserved)));
    }
}
