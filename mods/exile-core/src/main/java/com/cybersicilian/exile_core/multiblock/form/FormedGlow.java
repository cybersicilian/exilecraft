package com.cybersicilian.exile_core.multiblock.form;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * Formed machines drawn as their own frame whose walls glow while the fire inside works (#2305, #2306): a formed kiln's
 * bricks while the hatch fires, a bloomery's shaft while the hearth heats. The machine's body state carries the fire
 * (working or hot, from its panel source), so the client needs nothing more. A machine with a model of its own glows
 * through {@link FormedBody} already; this is for the frame-drawn ones, where most frames (a greenhouse's glass, a
 * silo's planks) must not glow when they work. Registered by the behaviour's mod during common setup, by definition id.
 */
public final class FormedGlow {
    private static final Set<ResourceLocation> HOT = ConcurrentHashMap.newKeySet();

    private FormedGlow() {}

    /** The frame of {@code definition} glows while the machine works or runs hot. */
    public static void register(ResourceLocation definition) { HOT.add(definition); }

    public static boolean glows(ResourceLocation definition) { return HOT.contains(definition); }
}
