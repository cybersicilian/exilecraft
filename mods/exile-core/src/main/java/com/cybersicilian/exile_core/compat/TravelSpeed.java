package com.cybersicilian.exile_core.compat;

/**
 * How fast the local player is travelling, in metres (blocks) a second, for readouts that price a vehicle's run per
 * kilometre ({@link EnginePower}, #2607). The client measures it each tick from the player's own movement (riding a
 * cart, a train, a Create contraption or an airship all carry the player), smoothed over about a second
 * ({@code compat/client/TravelSpeedClient}); on a server, or before the first measure, it reads 0.
 */
public final class TravelSpeed {
    private static volatile double metresPerSecond;

    private TravelSpeed() {}

    public static double metresPerSecond() { return metresPerSecond; }

    /** Set by the client's measure ({@code compat/client/TravelSpeedClient}) only. */
    public static void set(double mps) { metresPerSecond = Double.isFinite(mps) && mps > 0 ? mps : 0; }
}
