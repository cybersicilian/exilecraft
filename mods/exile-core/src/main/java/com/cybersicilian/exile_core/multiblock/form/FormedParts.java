package com.cybersicilian.exile_core.multiblock.form;

import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reading a formed machine from any of its cells (#2298). Shape scans that predate forming (the kiln's, the
 * bloomery's) read cells through {@link #originalState} so a formed wall still reads as the wall it was.
 */
public final class FormedParts {
    private FormedParts() {}

    /** The block a cell held before it formed, or the block standing there when it isn't part of a formed machine. */
    public static BlockState originalState(BlockGetter level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FormedPartBlockEntity part) return part.original();
        if (be instanceof FormedMasterBlockEntity master) return master.originalAt(BlockPos.ZERO);
        return level.getBlockState(pos);
    }

    /** The master of the formed machine this cell belongs to (the cell itself for the master). */
    public static Optional<FormedMasterBlockEntity> master(BlockGetter level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FormedMasterBlockEntity master) return Optional.of(master);
        if (be instanceof FormedPartBlockEntity part && !MachineFrame.staged(part.getBlockState())
                && level.getBlockEntity(part.masterPos()) instanceof FormedMasterBlockEntity master) return Optional.of(master);
        return Optional.empty();
    }

    /** Whether the cell is a formed part or a master. */
    public static boolean isFormed(BlockState state) { return state.getBlock() instanceof MachineFrame ? state.getValue(MachineFrame.BOUND)
                : state.getBlock() instanceof FormedBlock; }

    static CompoundTag writeState(BlockState state) { return NbtUtils.writeBlockState(state); }

    static BlockState readState(HolderLookup.Provider registries, CompoundTag tag) {
        return NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag);
    }

    @Nullable
    static CompoundTag optional(CompoundTag tag, String key) { return tag.contains(key) ? tag.getCompound(key) : null; }

    public static boolean idleProductionLine(FormedMachine machine) {
        return HandProcess.idleLine(machine);
    }

    /** Queries from storage and cables may not pull an unloaded controller chunk into memory. */
    public static Optional<FormedMasterBlockEntity> loadedMaster(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return Optional.empty();
        var be = level.getBlockEntity(pos);
        if (be instanceof FormedPartBlockEntity part) {
            if (part.isRemoved() || MachineFrame.staged(part.getBlockState()) || !level.isLoaded(part.masterPos())) return Optional.empty();
            be = level.getBlockEntity(part.masterPos());
        }
        return be instanceof FormedMasterBlockEntity master && !master.isRemoved() && !master.unforming()
                ? Optional.of(master) : Optional.empty();
    }
}
