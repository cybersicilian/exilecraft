package com.cybersicilian.exile_command.role;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * What the menders have to do around a place, for the post's panel: how many blocks wait to be put back, and which
 * items the stores lack to do it. Backed by {@code DamageLedger}.
 */
public final class Repairs {
    private Repairs() {
    }

    /** Blocks waiting to be put back within {@code radius} of {@code near}. */
    public static int pending(ServerLevel level, BlockPos near, int radius) {
        return DamageLedger.get(level).within(near, radius).size();
    }

    /** Items the stores near each waiting repair don't hold, by item id and count. */
    public static Map<ResourceLocation, Integer> missing(ServerLevel level, BlockPos near, int radius) {
        return DamageLedger.get(level).missing(level, near, radius);
    }
}
