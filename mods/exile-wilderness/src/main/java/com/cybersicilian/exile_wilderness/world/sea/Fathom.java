package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The Fathom, the deep sea under the overworld (docs/fathom.md): the same x, y and z as the overworld, from its top at
 * 16 down to -1,088. The Welkin turned over: where the Welkin carries mountains up through a cloud, the Fathom carries
 * the deepest basins and trenches down through dark water.
 *
 * <p>Both worlds hold the same sea from {@link #BAND_BLEND} up to {@link #TOP}, and the crossing sits inside it, in
 * the midnight water, where {@link DepthRules} keeps each world's end out of sight. It sits well over the overworld's
 * own floor because the overworld's last blocks are not the sea's: its generator closes the bottom with rock and
 * pours lava under y -54.
 */
public final class Fathom {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ExileWilderness.id("fathom"));

    /** The Fathom's top: its dimension type's min_y plus its height. The Fathom holds nothing over it. */
    public static final int TOP = 16;
    /** The Fathom's floor, its dimension type's min_y. */
    public static final int FLOOR = -1088;
    /** Rising to this height in the Fathom moves you into the overworld. */
    public static final int CROSS_UP = -11;
    /** Sinking below this height in the overworld's sea, over the abyss, moves you into the Fathom. Nine under the way up. */
    public static final int CROSS_DOWN = -20;
    /** From here up the Fathom's terrain is the overworld's own, block for block. */
    public static final int BAND_BLEND = -32;
    /** From here down the Fathom's terrain is its own; between the two they blend. */
    public static final int BAND_OWN = -48;
    /** Where the overworld's sea stops being the sea: rock and lava from about here down. */
    public static final int OVERWORLD_END = -56;

    private Fathom() {
    }

    public static boolean is(Level level) {
        return level.dimension() == LEVEL;
    }
}
