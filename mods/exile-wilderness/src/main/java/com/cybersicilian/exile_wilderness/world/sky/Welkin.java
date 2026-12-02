package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The Welkin, the cloud layer between the overworld and the Aether (docs/welkin.md): the same x, y and z as the
 * overworld, from its floor at 272 up to 1,295. The heights of the cloud deck live here, shared by the crossing on the
 * server and the deck's fog and cloud sea on the client.
 */
public final class Welkin {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ExileWilderness.id("welkin"));

    /** The deck's underside, seen from the overworld: a grey ceiling. */
    public static final int DECK_BASE = 256;
    /** Fog starts to close in below the deck, in the overworld. */
    public static final int FOG_BELOW = 240;
    /** Rising to this height in the overworld moves you into the Welkin. */
    public static final int CROSS_UP = 280;
    /** The Welkin's floor: falling below it moves you into the overworld. Its dimension type's min_y. */
    public static final int FLOOR = 272;
    /** The cloud sea's top, seen from the Welkin. */
    public static final int SEA_TOP = 296;
    /** The overworld's fog is a whiteout from here up: under the floor, so a fall through the deck arrives in white. */
    public static final int WHITE_FROM = 270;
    /** The Welkin's fog is a whiteout up to here: past the cloud sea's top, so its sheet is never seen edge on. */
    public static final int WHITE_TO = 298;
    /** Fog thins out above the cloud sea by this height, in the Welkin. */
    public static final int FOG_ABOVE = 320;

    private Welkin() {
    }

    public static boolean is(Level level) {
        return level.dimension() == LEVEL;
    }
}
