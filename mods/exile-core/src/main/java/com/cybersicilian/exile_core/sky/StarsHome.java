package com.cybersicilian.exile_core.sky;

/**
 * Whether the stars are home (#3200): the Hollow Star has fallen in this world and gave back every star it kept, so
 * the night sky is full. Exile Frontier sets it on the client when the server says so; shader packs read it as the
 * uniform {@code exileStarsHome} (0 or 1, {@code CelestialUniformsSkyMixin}), and Exile Lantern fills its starfield's
 * gaps and drops the Hollow Star's disc by it. Client state only: a server never reads it.
 */
public final class StarsHome {
    private static volatile float amount;

    private StarsHome() {}

    public static void set(boolean home) {
        amount = home ? 1.0F : 0.0F;
    }

    /** 1 once the stars are home, else 0. */
    public static float amount() {
        return amount;
    }
}
