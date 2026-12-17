package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The Welkin, the cloud layer between the overworld and the Aether (docs/welkin.md): the same x, y and z as the
 * overworld, from its floor at 272 up to 1,295. The heights of the cloud layer live here, shared by the crossing on the
 * server and the layer's fog, underside and cloud sea on the client.
 *
 * <p>Both worlds hold the same terrain from {@link #FLOOR} to {@link #OVERWORLD_TOP}. The crossing sits in the middle
 * of that band, inside the cloud, where the fog ({@link DeckRules#fog}) keeps each world's end out of sight: you walk
 * up through the cloud seeing the slope go on, and never see where either world stops.
 */
public final class Welkin {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ExileWilderness.id("welkin"));

    /** The cloud layer's underside, seen from the overworld. */
    public static final int DECK_BASE = 256;
    /** Fog starts to close in below the layer, in the overworld. */
    public static final int FOG_BELOW = 240;
    /** The Welkin's floor, its dimension type's min_y: the Welkin holds nothing under it. */
    public static final int FLOOR = 272;
    /** Falling below this height in the Welkin moves you into the overworld. Nine under the way up, to build between. */
    public static final int CROSS_DOWN = 284;
    /** Rising to this height in the overworld moves you into the Welkin. */
    public static final int CROSS_UP = 293;
    /** How far over {@link #CROSS_UP} a jump may go before it crosses: a player on foot crosses when they land. */
    public static final int JUMP_ROOM = 5;
    /** The cloud sea's top, seen from the Welkin. */
    public static final int SEA_TOP = 296;
    /** Fog thins out above the cloud sea by this height, in the Welkin. */
    public static final int FOG_ABOVE = 320;
    /** The overworld's top (its build limit): the overworld holds nothing over it. */
    public static final int OVERWORLD_TOP = 320;
    /** A player's eyes over their feet, standing: the fog's rules are for the eye, the crossing's for the feet. */
    public static final double EYE = 1.62;

    private Welkin() {
    }

    public static boolean is(Level level) {
        return level.dimension() == LEVEL;
    }
}
