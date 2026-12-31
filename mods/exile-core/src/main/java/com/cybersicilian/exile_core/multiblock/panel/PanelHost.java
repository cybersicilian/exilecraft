package com.cybersicilian.exile_core.multiblock.panel;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/**
 * Where a machine panel keeps what it keeps (#2556): its settings ({@link MachineSettings}), the Record band's counts
 * ({@link MachineRecord}) and its plate, in one tag the host saves. A formed machine is one
 * ({@link com.cybersicilian.exile_core.multiblock.form.FormedMachine} keeps it in its own data and syncs it); a single
 * station, a room's hub or another mod's machine keeps it in a block entity attachment ({@link BlockEntityHost#store}).
 * What the panel shows comes from {@link MachineHost}, which extends this.
 */
public interface PanelHost {
    /** A closed or incomplete survey is not a measured low signal. */
    enum Input { LEGACY, UNAVAILABLE, LOW, HIGH }
    interface SignalSource { Input signalInput(); }
    default Input signalInput() { return Input.LEGACY; }

    Level level();

    /** The cell the panel belongs to: every act from the panel names it, and the panel's reach is measured from it. */
    BlockPos controllerPos();

    /** The panel's saved state. Never null. */
    CompoundTag data();

    /** Marks the host dirty (and sends it to clients, where it syncs) after {@link #data()} was written. */
    void changed();

    /** The cells whose redstone signal {@link MachineSettings#powered} reads: the host's own cell by default. */
    default List<BlockPos> signalCells() { return List.of(controllerPos()); }
}
