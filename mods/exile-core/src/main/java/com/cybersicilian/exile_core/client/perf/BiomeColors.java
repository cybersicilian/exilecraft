package com.cybersicilian.exile_core.client.perf;

import net.minecraft.world.phys.Vec3;

/** Only bare RGB values and immutable vectors survive a biome lookup, never holders or worlds. */
public final class BiomeColors {
    private record Color(int rgb, Vec3 value) {}
    private static final int BITS = 12;
    private static final Color[] RECENT = new Color[1 << BITS];

    private BiomeColors() {}

    public static Vec3 unpack(int rgb) {
        int slot = (rgb * 0x9E3779B9) >>> (32 - BITS);
        // Immutable entries publish key and value together. A collision or stale read only costs a miss.
        Color hit = RECENT[slot];
        if (hit != null && hit.rgb == rgb) return hit.value;
        Vec3 value = Vec3.fromRGB24(rgb);
        RECENT[slot] = new Color(rgb, value);
        return value;
    }
}
