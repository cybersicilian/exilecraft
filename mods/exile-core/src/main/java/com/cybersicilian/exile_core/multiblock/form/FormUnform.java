package com.cybersicilian.exile_core.multiblock.form;

import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Breaking a formed machine (#2298; IE's rule, docs/multiblocks.md): every replaced cell gets its own block back,
 * block entity data and all, except the cell that broke, whose block drops as if mined. Kept and interior cells were
 * never replaced and are left alone. The master's {@code unforming} mark stops the restoring from unforming again.
 */
final class FormUnform {
    private FormUnform() {}

    /** Set while a broken cell gets its own block back, so that swap isn't taken for another loss (server thread). */
    private static boolean swapping;

    /** A player broke {@code pos}; true when it was a formed cell and this handled it (the caller then clears the cell). */
    static boolean broken(ServerLevel level, BlockPos pos, Player player) {
        Optional<FormedMasterBlockEntity> found = FormedParts.master(level, pos);
        if (found.isPresent() && found.get().unforming()) return false;
        Cell was = cell(level, pos, found.orElse(null));
        if (was == null) return false;
        if (found.isPresent()) unform(level,found.get(),pos);
        else releaseOrphan(level,pos);
        swapping = true;
        try {
            level.setBlock(pos, was.state(), FormService.QUIET);   // the block itself, so it drops what it holds its own way
        } finally {
            swapping = false;
        }
        BlockEntity be = restoreData(level, pos, was.data());
        ItemStack tool = player.getMainHandItem();
        boolean drops = !player.getAbilities().instabuild && (!was.state().requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(was.state()));
        if (drops) Block.dropResources(was.state(), level, pos, be, player, tool);
        return true;
    }

    /** Something other than a player took {@code pos} (it already holds the new block): unform and drop the old one. */
    static void lost(ServerLevel level, BlockPos pos) {
        if (swapping) return;
        Optional<FormedMasterBlockEntity> found = FormedParts.master(level, pos);
        if (found.isPresent() && found.get().unforming()) return;
        Cell was = cell(level, pos, found.orElse(null));
        if (was == null) return;
        if (found.isPresent()) unform(level,found.get(),pos);
        else releaseOrphan(level,pos);
        BlockEntity be = was.data() == null ? null : BlockEntity.loadStatic(pos, was.state(), was.data(), level.registryAccess());
        if (be != null) be.setLevel(level);
        Block.dropResources(was.state(), level, pos, be);
        if (be instanceof Container c && !(was.state().getBlock() instanceof ShulkerBoxBlock)) Containers.dropContents(level, pos, c);
    }

    private static void releaseOrphan(ServerLevel level,BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof FormedPartBlockEntity part && part.fitted())
            part.rack().drop(level);
    }

    /** Gives back every replaced cell but {@code broken}, the controller last. */
    private static void unform(ServerLevel level, FormedMasterBlockEntity master, BlockPos broken) {
        master.markUnforming();
        for (var offset:master.frameOffsets()) {
            var pos=master.controllerPos().offset(offset);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof FormedPartBlockEntity part && part.fitted()
                    && part.masterPos().equals(master.controllerPos())) part.rack().drop(level);
        }
        FormedBody.dust(level, master.controllerPos(), master.originals());   // comes apart; the client plays it back (#2547)
        FormedService.of(master).ifPresent(service -> service.remove(master));
        FormBehaviours.of(master.definition()).ifPresent(b -> b.unforming(master));
        BlockPos controller = master.controllerPos();
        for (BlockPos offset : master.originals().keySet()) {
            BlockPos at = controller.offset(offset);
            if (at.equals(broken) || at.equals(controller)) continue;
            if (!level.isLoaded(at)) {
                PendingUnforms.get(level).defer(at,controller);
                continue;
            }
            if (level.getBlockEntity(at) instanceof FormedPartBlockEntity part && part.masterPos().equals(controller))
                restore(level, at, part.original(), part.originalData());
        }
        if (!controller.equals(broken)) restore(level, controller, master.originalAt(BlockPos.ZERO), master.ownData());
    }

    /** Called only for the exact part of a controller already unformed in a different chunk. */
    static void releasePart(ServerLevel level,FormedPartBlockEntity part) {
        boolean previous=swapping;
        swapping=true;
        try {
            if (part.fitted()) part.rack().drop(level);
            restore(level,part.getBlockPos(),part.original(),part.originalData());
        } finally {
            swapping=previous;
        }
    }

    private static void restore(ServerLevel level, BlockPos at, BlockState state, @Nullable CompoundTag data) {
        level.setBlock(at, state, Block.UPDATE_ALL);
        restoreData(level, at, data);
    }

    @Nullable
    private static BlockEntity restoreData(ServerLevel level, BlockPos at, @Nullable CompoundTag data) {
        BlockEntity be = level.getBlockEntity(at);
        if (be != null && data != null) {
            be.loadWithComponents(data, level.registryAccess());
            be.setChanged();
        }
        return be;
    }

    /** What a formed cell held: from the master for the controller cell, else from the part (an orphan part too). */
    private record Cell(BlockState state, @Nullable CompoundTag data) {}

    @Nullable
    private static Cell cell(ServerLevel level, BlockPos pos, @Nullable FormedMasterBlockEntity master) {
        if (master != null && master.controllerPos().equals(pos)) return new Cell(master.originalAt(BlockPos.ZERO), master.ownData());
        if (level.getBlockEntity(pos) instanceof FormedPartBlockEntity part && !MachineFrame.staged(part.getBlockState()))
            return new Cell(part.original(), part.originalData());
        return null;
    }
}
