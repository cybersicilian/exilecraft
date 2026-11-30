package com.cybersicilian.exile_wilderness.world.decor;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.resources.ResourceLocation;

/** The building styles our landmarks draw decor from ({@code data/exile_wilderness/exile/decor_palettes/}). */
public final class DecorStyles {
    /** Homesteads and huts: hedge hut, trapper lodge, survey post, the settler and husbandry waysides. */
    public static final ResourceLocation RUSTIC = ExileWilderness.id("rustic");
    /** The observatory's study: books, instruments, brass and candles. */
    public static final ResourceLocation SCHOLAR = ExileWilderness.id("scholar");
    /** Stone ruins long abandoned: reliquary, hollowed watch, failed gate. */
    public static final ResourceLocation RUIN = ExileWilderness.id("ruin");

    private DecorStyles() {
    }
}
