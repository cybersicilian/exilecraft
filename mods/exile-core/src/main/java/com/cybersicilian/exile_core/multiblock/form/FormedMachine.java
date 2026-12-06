package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * A formed multiblock as its behaviour sees it (docs/multiblocks.md, #2298): the master block entity at the
 * controller cell implements it. Behaviours keep their own state in {@link #data()} and call {@link #changed()} after
 * writing it, which saves and syncs to clients.
 */
public interface FormedMachine {
    /** The multiblock definition it formed from, e.g. {@code exile_core:trip_hammer_forge}. */
    ResourceLocation definition();

    FormSpec spec();

    /** Quarter turns clockwise from the pattern as written (front to the south). */
    int rotation();

    FormLayout layout();

    Level level();

    /** The controller cell, where the master stands. */
    BlockPos controllerPos();

    /** The world position of a covered cell. */
    default BlockPos worldPos(FormLayout.PartCell cell) {
        return controllerPos().offset(cell.dx(), cell.dy(), cell.dz());
    }

    /** The behaviour's own saved state (inventories, progress). Never null. */
    CompoundTag data();

    /** Marks the machine dirty and sends its state to clients. */
    void changed();
}
