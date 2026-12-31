package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;

/**
 * Which Work Crates serve a station, and the reverse (docs/station-work.md, #688). A crate serves the station it
 * touches: one of its six neighbours. For a multiblock that is the block that has the {@link Workable} (the kiln's
 * hatch, the blast furnace's hearth). A station draws from all its <i>in</i> crates and fills all its <i>out</i>
 * crates, so {@link #supply} and {@link #output} hand {@link StationWork#step} one inventory each.
 */
public final class WorkCrates {
    private WorkCrates() {}

    /** The crates against a station, nearest face first (down, up, north, south, west, east). */
    public static List<WorkCrateBlockEntity> around(ServerLevel level, BlockPos station) {
        List<WorkCrateBlockEntity> out = new ArrayList<>();
        for (Direction d : Direction.values()) {
            if (level.isLoaded(station.relative(d)) && level.getBlockEntity(station.relative(d)) instanceof WorkCrateBlockEntity crate) {
                if (!KeptStores.claimed(level,crate.getBlockPos())) out.add(crate);
            }
        }
        return out;
    }

    /** What the station's worker draws from: its <i>in</i> crates as one inventory (empty when it has none). */
    public static IItemHandler supply(ServerLevel level, BlockPos station) {
        return joined(level, station, WorkMark.IN);
    }

    /** Where the station's worker puts what it takes out: its <i>out</i> crates as one inventory. */
    public static IItemHandler output(ServerLevel level, BlockPos station) {
        return joined(level, station, WorkMark.OUT);
    }

    /** The station a crate at {@code crate} serves: the first neighbour with a {@link Workable}. */
    public static Optional<BlockPos> station(ServerLevel level, BlockPos crate) {
        for (Direction d : Direction.values()) {
            BlockPos at = crate.relative(d);
            if (level.isLoaded(at) && !(level.getBlockEntity(at) instanceof WorkCrateBlockEntity)
                    && Workables.at(level, at).isPresent()) {
                return Optional.of(at);
            }
        }
        return Optional.empty();
    }

    /**
     * Every Work Crate within {@code range} blocks of {@code center} (a box), from loaded chunks only, nearest first:
     * what a hauler looks over for out crates to empty and sampled in crates to stock.
     */
    public static List<WorkCrateBlockEntity> near(ServerLevel level, BlockPos center, int range) {
        List<WorkCrateBlockEntity> out = new ArrayList<>();
        for (int cx = (center.getX() - range) >> 4; cx <= (center.getX() + range) >> 4; cx++) {
            for (int cz = (center.getZ() - range) >> 4; cz <= (center.getZ() + range) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (be instanceof WorkCrateBlockEntity crate && Math.abs(p.getX() - center.getX()) <= range
                            && Math.abs(p.getY() - center.getY()) <= range && Math.abs(p.getZ() - center.getZ()) <= range) {
                        if (!KeptStores.claimed(level,crate.getBlockPos())) out.add(crate);
                    }
                }
            }
        }
        out.sort(Comparator.comparingDouble(c -> c.getBlockPos().distSqr(center)));
        return out;
    }

    /**
     * What a station is asked to make: the lid sample of its first sampled <i>out</i> crate, or empty. A crafting
     * station makes the recipe that turns it out (docs/station-work.md, #693).
     */
    public static ItemStack order(ServerLevel level, BlockPos station) {
        for (WorkCrateBlockEntity crate : around(level, station)) {
            if (crate.mark() != WorkMark.OUT) continue;
            ItemStack s = sample(level, crate.getBlockPos());
            if (!s.isEmpty() && ExileServices.itemSelectors().compile(level, s).isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }

    /** A programmed lid controls transfers. Ordinary lids still name the stock request or recipe. */
    public static Optional<Predicate<ItemStack>> selector(ServerLevel level, BlockPos crate) {
        return ExileServices.itemSelectors().compile(level, sample(level, crate));
    }

    /** The sample set on a crate's lid, or empty. */
    public static ItemStack sample(ServerLevel level, BlockPos crate) {
        return Worktop.get(level, crate, WorkCrateBlock.SAMPLE);
    }

    /** A crate can be fitted, unloaded or replaced after discovery. The controller uses its own checked route. */
    private static boolean open(WorkCrateBlockEntity crate) {
        if (crate.isRemoved() || !(crate.getLevel() instanceof ServerLevel level)) return false;
        BlockPos at = crate.getBlockPos();
        return level.isLoaded(at) && level.getBlockEntity(at) == crate && !KeptStores.claimed(level, at);
    }

    /** Keep the original face rules. A previously issued capability must close on assembly too. */
    static IItemHandler sided(WorkCrateBlockEntity crate, IItemHandler face) {
        if (crate.getLevel() != null && crate.getLevel().isClientSide()) return face;
        BooleanSupplier allowed = () -> open(crate);
        return face instanceof IItemHandlerModifiable slots ? guarded(slots, allowed)
                : new LivePorts.Items(new LivePorts.Bound<>(face, allowed));
    }

    /** Ordinary workers keep the original direction. Never redirect a saved input to a new output. */
    public static IItemHandlerModifiable worker(WorkCrateBlockEntity crate) {
        WorkMark mark = crate.mark();
        return guarded(crate.worker(), () -> open(crate) && crate.mark() == mark);
    }

    // CombinedInvWrapper needs modifiable parts. Guard each one so closing one crate leaves its siblings usable.
    private static IItemHandlerModifiable guarded(IItemHandlerModifiable slots, BooleanSupplier allowed) {
        var live = new LivePorts.Items(new LivePorts.Bound<>(slots, allowed));
        return new IItemHandlerModifiable() {
            @Override public int getSlots() { return live.getSlots(); }
            @Override public int getSlotLimit(int i) { return live.getSlotLimit(i); }
            @Override public ItemStack getStackInSlot(int i) { return live.getStackInSlot(i); }
            @Override public boolean isItemValid(int i, ItemStack stack) { return live.isItemValid(i, stack); }
            @Override public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
                return live.insertItem(i, stack, simulate);
            }
            @Override public ItemStack extractItem(int i, int count, boolean simulate) {
                return live.extractItem(i, count, simulate);
            }
            @Override public void setStackInSlot(int i, ItemStack stack) {
                if (allowed.getAsBoolean()) slots.setStackInSlot(i, stack.copy());
            }
        };
    }

    private static IItemHandler joined(ServerLevel level, BlockPos station, WorkMark mark) {
        List<IItemHandlerModifiable> parts = new ArrayList<>();
        for (WorkCrateBlockEntity crate : around(level, station)) if (crate.mark() == mark) parts.add(worker(crate));
        if (parts.isEmpty()) return EmptyItemHandler.INSTANCE;
        return parts.size() == 1 ? parts.get(0) : new CombinedInvWrapper(parts.toArray(IItemHandlerModifiable[]::new));
    }
}
