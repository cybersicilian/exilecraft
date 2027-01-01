package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.work.PartsPlan;
import com.cybersicilian.exile.rules.work.Stock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;

/**
 * What the machine shop cuts a pass of bar stock into (#2337): each piece's share of the {@link PartsPlan}, made by the
 * steps the lower rungs make by hand, read from the same recipes ({@link MetalStock}): a plate is the press's, a rod
 * the rolling mill's, wire the rolling mill's of the pressed plate, screws the filing rung's of the rolled rods. No
 * step out-yields the machine it reads ({@link Stock#MACHINE_SHOP}). A metal with no recipe for a step keeps that
 * share as the nearest form it does reach (a plate for wire, a rod for screws, plates for rods and rods for plates),
 * so nothing is lost; a metal that neither presses nor rolls doesn't machine at all.
 * <p>
 * The cutters start from ingots. At the laser grade a plate or a rod lies on the rack too, and is cut only to what it
 * reaches ({@link PartsPlan#reach}).
 */
public final class Machining {
    private Machining() {}

    /** A dedicated blank has one cut, independent of the stock splitter setting.
     * Return one pass's output for one input, or EMPTY if it cannot be machined.
     * The shop still owns power, batch size, space, simulation and extraction. */
    public interface Blank {
        ItemStack finish(ItemStack input);
    }

    private static final List<java.util.function.Predicate<ItemStack>> RESERVED =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Keep in-progress work out of the ordinary bar splitter, even if it uses an ingot as its carrier. */
    public static void reserve(java.util.function.Predicate<ItemStack> inProgress) {
        RESERVED.add(inProgress);
    }

    /** What {@code piece} is as bar stock: an ingot, or at the laser grade a plate or a metal rod; null when it is none. */
    @Nullable
    public static PartsPlan.Bar bar(ItemStack piece, boolean laser) {
        for (var reserved : RESERVED) if (reserved.test(piece)) return null;
        if (piece.is(Tags.Items.INGOTS)) return PartsPlan.Bar.INGOT;
        if (!laser) return null;
        if (piece.is(MetalStock.PLATES)) return PartsPlan.Bar.PLATE;
        if (piece.is(MetalStock.RODS)) return PartsPlan.Bar.ROD;
        return null;
    }

    /** Whether the rack takes {@code piece}: an ingot that presses or rolls, or at the laser grade a plate that draws or a rod that files. */
    public static boolean machines(ServerLevel level, ItemStack piece, boolean laser) {
        if (piece.getItem() instanceof Blank blank) return !blank.finish(piece).isEmpty();
        PartsPlan.Bar bar = bar(piece, laser);
        if (bar == null) return false;
        return switch (bar) {
            case INGOT -> MetalStock.beats(level, piece) || MetalStock.draws(level, piece);
            case PLATE -> MetalStock.draws(level, piece);
            case ROD -> MetalStock.files(piece);
        };
    }

    /**
     * Everything {@code pieces} of {@code piece} give on {@code plan} in one pass; empty when it doesn't machine, or when
     * the plan asks a plate or a rod for nothing it reaches (no pass is spent handing the stock back).
     */
    public static List<ItemStack> parts(ServerLevel level, ItemStack piece, PartsPlan plan, int pieces, boolean laser) {
        if (piece.getItem() instanceof Blank blank) {
            if (pieces <= 0) return List.of();
            ItemStack output = blank.finish(piece);
            if (output.isEmpty()) return List.of();
            List<ItemStack> batch = new ArrayList<>();
            lay(batch, output, (long) pieces * output.getCount());
            return List.copyOf(batch);
        }
        PartsPlan.Bar bar = bar(piece, laser);
        if (bar == null || pieces <= 0 || !plan.works(bar) || !machines(level, piece, laser)) return List.of();
        int[] share = plan.split(pieces);
        List<ItemStack> out = new ArrayList<>();
        for (PartsPlan.Part part : PartsPlan.Part.values()) {
            int n = share[part.ordinal()];
            if (n <= 0) continue;
            ItemStack one = one(level, piece, bar, PartsPlan.reach(bar, part));
            if (one.isEmpty()) return List.of();
            lay(out, one, (long) one.getCount() * n);
        }
        return Collections.unmodifiableList(out);
    }

    /** What one piece gives of {@code part}, or of the nearest form it reaches. */
    static ItemStack one(ServerLevel level, ItemStack piece, PartsPlan.Bar bar, PartsPlan.Part part) {
        ItemStack self = piece.copyWithCount(1);
        ItemStack plate = bar == PartsPlan.Bar.INGOT ? at(MetalStock.pressed(level, self)) : bar == PartsPlan.Bar.PLATE ? self : ItemStack.EMPTY;
        ItemStack rod = bar == PartsPlan.Bar.INGOT ? at(MetalStock.rolled(level, self)) : bar == PartsPlan.Bar.ROD ? self : ItemStack.EMPTY;
        return switch (part) {
            case PLATE -> plate.isEmpty() ? rod : plate;
            case ROD -> rod.isEmpty() ? plate : rod;
            case WIRE -> {
                if (plate.isEmpty()) yield rod;
                ItemStack wire = at(MetalStock.rolled(level, plate));
                yield wire.isEmpty() ? plate : times(wire, plate.getCount());
            }
            case SCREW -> {
                if (rod.isEmpty()) yield plate;
                ItemStack screws = MetalStock.filed(rod);
                yield screws.isEmpty() ? rod : times(screws, rod.getCount());
            }
        };
    }

    private static ItemStack at(ItemStack made) {
        return MetalStock.at(made, Stock.MACHINE_SHOP);
    }

    private static ItemStack times(ItemStack made, int n) {
        return made.copyWithCount(made.getCount() * Math.max(1, n));
    }

    /** Adds {@code total} of {@code kind} to {@code out}, onto its own kind first, in whole stacks. */
    private static void lay(List<ItemStack> out, ItemStack kind, long total) {
        for (ItemStack s : out) {
            if (total <= 0) return;
            if (!ItemStack.isSameItemSameComponents(s, kind)) continue;
            int move = (int) Math.min(total, s.getMaxStackSize() - s.getCount());
            s.grow(move);
            total -= move;
        }
        while (total > 0) {
            int move = (int) Math.min(total, kind.getMaxStackSize());
            out.add(kind.copyWithCount(move));
            total -= move;
        }
    }
}
