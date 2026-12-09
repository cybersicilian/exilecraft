package io.github.stainlessstasis.manifold.factory_power.network;

public interface PowerLinkable {
    /** The longest cable span, in blocks, that most linkable blocks take (a pole's, a machine's). */
    double DEFAULT_CABLE_SPAN = 32.0;

    default int getMaxPowerConnections() {
        return PowerGrid.DEFAULT_MAX_CONNECTIONS;
    }

    /**
     * The longest cable span, in blocks, this end can carry. A cable may run as far as the shorter of its two ends'
     * spans, so a long span needs a long-span block at both ends (tower to tower), and anything else keeps the default.
     */
    default double getMaxCableSpan() {
        return DEFAULT_CABLE_SPAN;
    }

    /** How far a cable may run between two linkable ends: the shorter of their spans. */
    static double spanBetween(PowerLinkable a, PowerLinkable b) {
        return Math.min(a.getMaxCableSpan(), b.getMaxCableSpan());
    }
}
