package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * A formed multiblock as its behaviour sees it (docs/multiblocks.md, #2298): the master block entity at the
 * controller cell implements it. Behaviours keep their own state in {@link #data()} and call {@link #changed()} after
 * writing it, which saves and syncs to clients. It is the panel's store too ({@link PanelHost}, #2556): settings, record
 * and plate live in the same data.
 */
public interface FormedMachine extends PanelHost {
    /** The multiblock definition it formed from, e.g. {@code exile_core:trip_hammer_forge}. */
    ResourceLocation definition();

    FormSpec spec();

    /** Quarter turns clockwise from the pattern as written (front to the south). */
    int rotation();

    FormLayout layout();

    @Override
    Level level();

    /** The controller cell, where the master stands. */
    @Override
    BlockPos controllerPos();

    /** The world position of a covered cell. */
    default BlockPos worldPos(FormLayout.PartCell cell) {
        return controllerPos().offset(cell.dx(), cell.dy(), cell.dz());
    }

    /** The behaviour's own saved state (inventories, progress). Never null. */
    @Override
    CompoundTag data();

    /** Marks the machine dirty and sends its state to clients. */
    @Override
    void changed();

    /** Every replaced cell: where a redstone signal reaches the machine. */
    @Override
    default List<BlockPos> signalCells() {
        List<BlockPos> out = new ArrayList<>();
        for (FormLayout.PartCell cell : layout().cells()) out.add(worldPos(cell));
        return out;
    }
}
