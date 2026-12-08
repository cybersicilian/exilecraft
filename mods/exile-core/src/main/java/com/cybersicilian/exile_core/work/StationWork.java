package com.cybersicilian.exile_core.work;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * One step of working a station from a supply and into an output (docs/station-work.md): the shared loop of a
 * townsperson at a station, and of any later automaton. Inputs and tools come out of {@code supply} (a Work Crate,
 * a chest) and go back if the station didn't use them all; output goes into {@code output}. It shows no cues and
 * keeps no time: the caller paces the steps ({@link Workable#strokeTicks}) and shows the station's wants.
 */
public final class StationWork {
    /** What one step did. */
    public enum Outcome {
        /** Put an input in. */
        LOADED,
        /** Worked a stroke. */
        STRUCK,
        /** Took output into the output inventory. */
        TOOK,
        /** The station is working on its own. */
        WAITING,
        /** The station wants something the supply doesn't have ({@link Result#step} says what). */
        SHORT,
        /** The output inventory can't hold what is ready. */
        FULL,
        /** The station can't work as built, or refused the stroke. */
        BLOCKED,
        /** Nothing workable stands there. */
        NOT_A_STATION
    }

    /** The outcome and the step it answered (for the caller's cue: the ghosts of a short load, the marks). */
    public record Result(Outcome outcome, Optional<Step> step) {
        static Result of(Outcome outcome, Step step) {
            return new Result(outcome, Optional.of(step));
        }
    }

    private StationWork() {}

    public static Result step(ServerLevel level, BlockPos pos, Worker who, IItemHandler supply, IItemHandler output) {
        Optional<Workable> station = Workables.at(level, pos);
        if (station.isEmpty()) return new Result(Outcome.NOT_A_STATION, Optional.empty());
        return perform(level, pos, station.get(), station.get().next(level, pos), who, supply, output);
    }

    /**
     * What the station at {@code pos} is short of for its next step (#2809): each {@link Step.Need} less what its in
     * crates already hold toward it (a held stack counts toward one need only), so a hauler brings the rest of one
     * batch and no more. Empty when nothing workable stands there or nothing is short.
     */
    public static List<Step.Need> shortOf(ServerLevel level, BlockPos pos) {
        Optional<Workable> station = Workables.at(level, pos);
        if (station.isEmpty()) return List.of();
        List<Step.Need> needs = station.get().next(level, pos).needs();
        if (needs.isEmpty()) return List.of();
        IItemHandler supply = WorkCrates.supply(level, pos);
        int[] left = new int[supply.getSlots()];
        for (int i = 0; i < left.length; i++) left[i] = supply.getStackInSlot(i).getCount();
        List<Step.Need> out = new ArrayList<>();
        for (Step.Need asked : needs) {
            Step.Need need = asked.oneKind() ? heldKind(supply, asked) : asked;   // the kind on hand, if any (#2827)
            int have = 0;
            for (int i = 0; i < left.length && have < need.count(); i++) {
                if (left[i] <= 0 || !need.takes().test(supply.getStackInSlot(i))) continue;
                int used = Math.min(left[i], need.count() - have);
                left[i] -= used;
                have += used;
            }
            if (have < need.count()) out.add(new Step.Need(need.takes(), need.ghost(), need.count() - have, need.oneKind()));
        }
        return out;
    }

    /** A one-kind need held to the first kind the supply already has toward it; as asked when it has none (#2827). */
    private static Step.Need heldKind(IItemHandler supply, Step.Need need) {
        for (int i = 0; i < supply.getSlots(); i++) {
            ItemStack s = supply.getStackInSlot(i);
            if (!s.isEmpty() && need.takes().test(s)) return need.of(s, need.count());
        }
        return need;
    }

    private static Result perform(ServerLevel level, BlockPos pos, Workable w, Step step, Worker who,
                                  IItemHandler supply, IItemHandler output) {
        return switch (step) {
            case Step.Load load -> {
                if (load(level, pos, w, load, who, supply)) yield Result.of(Outcome.LOADED, load);
                yield load.orElse().map(next -> perform(level, pos, w, next, who, supply, output))
                        .filter(r -> r.outcome() != Outcome.SHORT)
                        .orElse(Result.of(Outcome.SHORT, load));
            }
            case Step.Stroke stroke -> stroke(level, pos, w, stroke, who, supply);
            case Step.Take take -> take(level, pos, w, take, who, output);
            case Step.Wait wait -> Result.of(Outcome.WAITING, wait);
            case Step.Blocked blocked -> Result.of(Outcome.BLOCKED, blocked);
        };
    }

    /** Offers the first supply stack the station takes; what it leaves goes back. */
    private static boolean load(ServerLevel level, BlockPos pos, Workable w, Step.Load load, Worker who, IItemHandler supply) {
        for (int i = 0; i < supply.getSlots(); i++) {
            ItemStack peek = supply.getStackInSlot(i);
            if (peek.isEmpty() || !load.takes().test(peek)) continue;
            ItemStack held = supply.extractItem(i, peek.getCount(), false);
            if (held.isEmpty()) continue;
            boolean took = w.offer(level, pos, held, who);
            putBack(supply, i, held, who);
            if (took) return true;
        }
        return false;
    }

    private static Result stroke(ServerLevel level, BlockPos pos, Workable w, Step.Stroke stroke, Worker who, IItemHandler supply) {
        Result r = strike(level, pos, w, stroke, who, supply);
        if (r.outcome() == Outcome.STRUCK) Watchers.struck(level, pos, w.skill(), who); // watching teaches
        return r;
    }

    private static Result strike(ServerLevel level, BlockPos pos, Workable w, Step.Stroke stroke, Worker who, IItemHandler supply) {
        if (stroke.needsNoTool()) {
            return Result.of(w.stroke(level, pos, ItemStack.EMPTY, who) ? Outcome.STRUCK : Outcome.BLOCKED, stroke);
        }
        for (int i = 0; i < supply.getSlots(); i++) {
            ItemStack peek = supply.getStackInSlot(i);
            if (peek.isEmpty() || !stroke.tool().test(peek)) continue;
            ItemStack tool = supply.extractItem(i, 1, false);
            if (tool.isEmpty()) continue;
            boolean struck = w.stroke(level, pos, tool, who);
            putBack(supply, i, tool, who);
            return Result.of(struck ? Outcome.STRUCK : Outcome.BLOCKED, stroke);
        }
        return Result.of(Outcome.SHORT, stroke);
    }

    /** Takes output only when the whole stack fits, so nothing is left on the floor. */
    private static Result take(ServerLevel level, BlockPos pos, Workable w, Step.Take take, Worker who, IItemHandler output) {
        if (!ItemHandlerHelper.insertItem(output, take.what().copy(), true).isEmpty()) return Result.of(Outcome.FULL, take);
        ItemStack got = w.take(level, pos, who);
        if (got.isEmpty()) return Result.of(Outcome.WAITING, take);
        who.receive(ItemHandlerHelper.insertItem(output, got, false));
        return Result.of(Outcome.TOOK, take);
    }

    /** Returns what is left of a stack to its slot, else anywhere in the supply, else to the worker. */
    private static void putBack(IItemHandler supply, int slot, ItemStack rest, Worker who) {
        if (rest.isEmpty()) return;
        ItemStack left = supply.insertItem(slot, rest, false);
        if (!left.isEmpty()) left = ItemHandlerHelper.insertItem(supply, left, false);
        who.receive(left);
    }
}
