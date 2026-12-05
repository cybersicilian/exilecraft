package com.cybersicilian.exile_command.role;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * What the menders have to do around a place, for the post's panel: how many blocks wait to be put back, how many
 * planned blocks wait to be raised, and which items the stores lack for either. Backed by {@link DamageLedger} and
 * {@link PlanBook}.
 */
public final class Repairs {
    private Repairs() {
    }

    /** Blocks waiting to be put back within {@code radius} of {@code near}. */
    public static int pending(ServerLevel level, BlockPos near, int radius) {
        return DamageLedger.get(level).within(near, radius).size();
    }

    /** Planned blocks waiting to be raised within {@code radius} of {@code near}. */
    public static int planned(ServerLevel level, BlockPos near, int radius) {
        return PlanBook.get(level).within(near, radius).size();
    }

    /** Items the stores near each waiting repair or planned block don't hold, by item id and count. */
    public static Map<ResourceLocation, Integer> missing(ServerLevel level, BlockPos near, int radius) {
        List<GapBook.Gap> gaps = new ArrayList<>(DamageLedger.get(level).within(near, radius));
        gaps.addAll(PlanBook.get(level).within(near, radius));
        return GapBook.lacking(level, gaps);
    }
}
