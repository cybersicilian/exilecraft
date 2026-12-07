package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.LevelGap;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.resources.ResourceLocation;

/**
 * The skull pip sprites a creature's level reads with against yours (#2475): {@code mob_level/grey|white|yellow|red}
 * for {@link LevelGap.Read} below, on, a band above, two or more. Shared by the look-at card and the bestiary.
 */
public final class LevelPips {
    private LevelPips() {}

    public static ResourceLocation sprite(LevelGap.Read read) {
        String colour = switch (read) {
            case BELOW -> "grey";
            case ON -> "white";
            case ABOVE -> "yellow";
            case DANGER -> "red";
        };
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mob_level/" + colour);
    }
}
