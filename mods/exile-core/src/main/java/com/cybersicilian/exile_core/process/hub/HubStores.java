package com.cybersicilian.exile_core.process.hub;

import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A process hub's stores (docs/process-command-centers.md): the containers around it (chests, crocks, crates) that its
 * courier fetches inputs from and sets products down in. Found by a box around the hub, never a formed machine's own
 * cells (their item faces reach the machine, not a store) nor whatever the hub itself skips (its stations). Server side;
 * made per read, never kept. Used by the kiln yard (#2673), the cellar (#2672) and the greenhouse breeding hub, which
 * also reads and returns through holders (#2751, #2795).
 */
public final class HubStores {
    private HubStores() {}

    /** A container in reach. */
    public record Bin(BlockPos at, IItemHandler items) {}

    /** What was taken out of a bin. */
    public record Taken(Bin from, ItemStack stack) {}

    /**
     * Every container within {@code radius} across, {@code below} down and {@code above} up of {@code centre}, in
     * scan order, skipping formed machines' cells and any block entity {@code skip} names.
     */
    public static List<Bin> around(ServerLevel level, BlockPos centre, int radius, int below, int above, Predicate<BlockEntity> skip) {
        List<Bin> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-radius, -below, -radius), centre.offset(radius, above, radius))) {
            BlockEntity be = level.getBlockEntity(p);
            if (be == null || be instanceof FormedPartBlockEntity || be instanceof FormedMasterBlockEntity || skip.test(be)) continue;
            addBin(level, p, out);
        }
        return out;
    }

    /** Add a pre-scanned block entity to a courier route without a second volume scan. */
    public static void collect(ServerLevel level, BlockPos p, BlockEntity be, List<Bin> out) {
        if (!(be instanceof FormedPartBlockEntity || be instanceof FormedMasterBlockEntity)) addBin(level, p, out);
    }

    private static void addBin(ServerLevel level, BlockPos p, List<Bin> out) {
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        if (items != null) out.add(new Bin(p.immutable(), items));
    }

    /** Takes up to {@code most} of the first stack {@code which} accepts; empty when none is there. */
    public static Optional<Taken> take(List<Bin> bins, Predicate<ItemStack> which, int most) {
        for (Bin b : bins) {
            for (int i = 0; i < b.items().getSlots(); i++) {
                ItemStack peek = b.items().getStackInSlot(i);
                if (peek.isEmpty() || !which.test(peek)) continue;
                ItemStack got = b.items().extractItem(i, Math.min(most, peek.getCount()), false);
                if (!got.isEmpty()) return Optional.of(new Taken(b, got));
            }
        }
        return Optional.empty();
    }

    /**
     * Like {@link #take}, and when no loose stack answers, out of the first holder (a seed packet, docs/holders.md)
     * with a line {@code which} accepts (#2751): the holder is lifted from its slot, unpacked and set back (an emptied
     * one is used up; one its slot refuses goes to another bin).
     */
    public static Optional<Taken> takeOrUnpack(ServerLevel level, List<Bin> bins, Predicate<ItemStack> which, int most) {
        Optional<Taken> loose = take(bins, which, most);
        if (loose.isPresent()) return loose;
        for (Bin b : bins) {
            for (int i = 0; i < b.items().getSlots(); i++) {
                ItemStack peek = b.items().getStackInSlot(i);
                if (!HolderItem.is(peek) || HolderItem.lines(peek).lines().stream().noneMatch(l -> which.test(l.item()))) continue;
                ItemStack holder = b.items().extractItem(i, 1, false);
                ItemStack got = HolderItem.take(level, holder, which, most);
                if (!holder.isEmpty()) store(level, bins, b.at(), b.items().insertItem(i, holder, false));
                if (!got.isEmpty()) return Optional.of(new Taken(b, got));
            }
        }
        return Optional.empty();
    }

    /** What the bins hold, read only: each loose stack, and each holder opened into its lines (one stack per line). */
    public static List<ItemStack> contents(List<Bin> bins) {
        List<ItemStack> out = new ArrayList<>();
        for (Bin b : bins) {
            for (int i = 0; i < b.items().getSlots(); i++) {
                ItemStack s = b.items().getStackInSlot(i);
                if (s.isEmpty()) continue;
                if (!HolderItem.is(s)) out.add(s);
                else for (HolderLines.Line l : HolderItem.lines(s).lines()) out.add(l.item().copyWithCount(l.count()));
            }
        }
        return out;
    }

    /** How many items {@code which} accepts the bins hold. */
    public static int count(List<Bin> bins, Predicate<ItemStack> which) {
        int n = 0;
        for (Bin b : bins)
            for (int i = 0; i < b.items().getSlots(); i++) if (which.test(b.items().getStackInSlot(i))) n += b.items().getStackInSlot(i).getCount();
        return n;
    }

    /** The first bin that takes the whole of {@code stack}. */
    public static Optional<Bin> roomFor(List<Bin> bins, ItemStack stack) {
        return bins.stream().filter(b -> ItemHandlerHelper.insertItem(b.items(), stack.copy(), true).isEmpty()).findFirst();
    }

    /**
     * Puts {@code stack} in the bin at {@code first}, else any bin, else sets it down at {@code first}; {@code stack} is
     * emptied first, as a handler may keep the stack it is given.
     */
    public static void store(ServerLevel level, List<Bin> bins, BlockPos first, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rest = stack.copy();
        stack.setCount(0);
        for (Bin b : bins) if (b.at().equals(first)) rest = ItemHandlerHelper.insertItem(b.items(), rest, false);
        for (Bin b : bins) if (!rest.isEmpty()) rest = ItemHandlerHelper.insertItem(b.items(), rest, false);
        if (!rest.isEmpty()) Block.popResource(level, first, rest);
    }

    /**
     * Like {@link #store}, but what is returned first goes back onto a matching line of a holder in the bins (a seed
     * back into its packet, #2795), the bin at {@code first} before the others; the rest is stored loose. A holder is
     * lifted from its slot, filled and set back, as {@link #takeOrUnpack} does. Used by the greenhouse breeding hub; the
     * kiln yard, cellar and apothecary keep plain {@link #store}.
     */
    public static void storeFolding(ServerLevel level, List<Bin> bins, BlockPos first, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rest = stack.copy();
        stack.setCount(0);
        for (Bin b : bins) if (b.at().equals(first)) foldInto(level, bins, b, rest);
        for (Bin b : bins) if (!rest.isEmpty() && !b.at().equals(first)) foldInto(level, bins, b, rest);
        store(level, bins, first, rest);
    }

    /**
     * How many of {@code stack} the bins take as {@link #storeFolding} puts it away, read only: room on the holders
     * holding a line of it, plus loose room, at most the stack (#2799).
     */
    public static int foldingRoom(ServerLevel level, List<Bin> bins, ItemStack stack) {
        int n = 0;
        for (Bin b : bins) n += foldRoom(level, b, stack) + looseRoom(b, stack);
        return Math.min(n, stack.getCount());
    }

    /**
     * The bin to carry {@code stack} to when the bins take all of it as {@link #storeFolding} would: the first with a
     * holder line of it that has room, else the first with loose room; empty when they fall short (#2799).
     */
    public static Optional<Bin> roomForFolding(ServerLevel level, List<Bin> bins, ItemStack stack) {
        if (stack.isEmpty() || foldingRoom(level, bins, stack) < stack.getCount()) return Optional.empty();
        return bins.stream().filter(b -> foldRoom(level, b, stack) > 0).findFirst()
                .or(() -> bins.stream().filter(b -> looseRoom(b, stack) > 0).findFirst());
    }

    /** Room for {@code stack} on the holders in {@code b} holding its line. */
    private static int foldRoom(ServerLevel level, Bin b, ItemStack stack) {
        int n = 0;
        for (int i = 0; i < b.items().getSlots(); i++) n += HolderItem.foldRoom(level, b.items().getStackInSlot(i), stack);
        return n;
    }

    /** Room for {@code stack} loose in {@code b}, at most the stack. */
    private static int looseRoom(Bin b, ItemStack stack) {
        return stack.getCount() - ItemHandlerHelper.insertItem(b.items(), stack.copy(), true).getCount();
    }

    /** Folds what fits of {@code rest} into the holders in {@code b} with a line it matches, shrinking it. */
    private static void foldInto(ServerLevel level, List<Bin> bins, Bin b, ItemStack rest) {
        for (int i = 0; i < b.items().getSlots() && !rest.isEmpty(); i++) {
            ItemStack peek = b.items().getStackInSlot(i);
            if (!HolderItem.is(peek) || HolderItem.lines(peek).lines().stream().noneMatch(l -> l.matches(rest))) continue;
            ItemStack holder = b.items().extractItem(i, 1, false);
            HolderItem.foldBack(level, holder, rest);
            if (!holder.isEmpty()) store(level, bins, b.at(), b.items().insertItem(i, holder, false));
        }
    }
}
