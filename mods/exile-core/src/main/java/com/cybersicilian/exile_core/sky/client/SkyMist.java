package com.cybersicilian.exile_core.sky.client;

/**
 * Ground mist round the camera, for shader packs (docs/sky.md): how thick it lies and the height of its top. Exile
 * Wilderness sets it each tick (#1784); Iris packs read it as {@code uniform vec2 exileMist}. Thickness 0 is none.
 */
public final class SkyMist {
    private static volatile float strength, top;

    private SkyMist() {}

    public static void set(double thickness, double topY) {
        strength = (float) thickness;
        top = (float) topY;
    }

    public static float strength() { return strength; }

    public static float top() { return top; }
}
