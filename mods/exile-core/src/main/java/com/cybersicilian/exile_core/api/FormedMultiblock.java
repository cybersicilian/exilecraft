package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** What any mod may ask of a multiblock controller block entity: is it formed, which way, with how many upgrades. */
public interface FormedMultiblock {
    BlockPos controllerPos();

    /** The id of the structure definition ({@code data/<ns>/exile/multiblocks/<name>.json}) this controller checks. */
    ResourceLocation definitionId();

    /** Whether the structure was complete the last time it was checked (the controller's {@code formed} blockstate agrees). */
    boolean isFormed();

    /** The horizontal direction the structure's front faces; meaningful while formed. */
    Direction facing();

    /** Counted addon blocks of one kind (capped at the kind's max); 0 when unformed or none. */
    int addonCount(String kind);

    /** Counted addon blocks by kind. */
    Map<String, Integer> addons();

    /**
     * The machine upgrades standing against the structure, summed (Oritech's addons made pack-wide; docs/plans/
     * multiblock-upgrades.md): multiply a job's time by {@code workTime}, its fuel by {@code fuel}, storage by
     * {@code capacity}. {@link UpgradeStats#NONE} when unformed or none.
     */
    default UpgradeStats upgrades() { return UpgradeStats.NONE; }
}
