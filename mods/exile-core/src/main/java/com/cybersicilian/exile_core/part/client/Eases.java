package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.part.PartState;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;

/**
 * Eases what a renderer draws from a block's plain state (a level, a glow), for a block with no parts of its own to ease
 * ({@link PartState}): told where a thing should stand, it gives where it stands on the way there. Render thread only.
 */
public final class Eases {
    /** Things one owner may ease. */
    private static final int PLACES = 4;
    private static final Map<Object, PartState> STATES = new WeakHashMap<>();

    private Eases() {}

    /** {@code owner}'s thing number {@code i} on its way to {@code want}, a full travel in {@code ticks}. */
    public static float to(Object owner, int i, float want, float ticks, double now) {
        return STATES.computeIfAbsent(owner, o -> new PartState(PLACES)).ease(i, want, ticks, false, now);
    }

    /** {@code light}, raised toward full brightness as {@code glow} goes from 0 to 1. */
    public static int lit(int light, float glow) {
        return glow <= 0 ? light : LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * Math.min(1, glow))), LightTexture.sky(light));
    }
}
