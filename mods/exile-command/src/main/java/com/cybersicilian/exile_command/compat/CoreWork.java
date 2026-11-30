package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Workables;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.Worker;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Station work's one way into Exile Core (docs/station-work.md, #689): whether a block is a station, and one step of
 * a worker's job there through {@link StationWork#step}, from the station's in crates into its out crates. Called
 * only once {@link #loaded} says Core is there; nothing here leaks Core's types to the caller.
 */
public final class CoreWork {
    /** Ticks between steps that only move things (loading, taking out). */
    public static final int HANDLING = 10;
    /** Ticks a worker waits before looking again when it can't go on (short, full, blocked, the kiln burning). */
    public static final int RECHECK = 40;

    private CoreWork() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("exile_core");
    }

    public static boolean isStation(BlockGetter level, BlockPos pos) {
        return Workables.is(level, pos);
    }

    /**
     * What one step came to: what the roster shows, the ticks until the next step ({@code pause}), whether the worker swung at it,
     * the skill its stroke trained, and what the station was short of (for the cue over the in crate).
     */
    public record Turn(Task task, int pause, boolean swing, Optional<String> trained, List<ItemStack> wanted) {
        static Turn of(Task task, int wait) {
            return new Turn(task, wait, false, Optional.empty(), List.of());
        }
    }

    /**
     * One step at {@code station} for {@code mob}; empty once no station stands there. {@code trade} is the skill its
     * trade levels and {@code levelIn} its level in a skill (by id): a stroke is paced by that level when the station's
     * skill is the trade's, else at level 1 ({@link StationPace}).
     */
    public static Optional<Turn> step(ServerLevel level, BlockPos station, PathfinderMob mob, Optional<String> trade,
                                      ToIntFunction<String> levelIn) {
        Optional<Workable> found = Workables.at(level, station);
        if (found.isEmpty()) return Optional.empty();
        Optional<Skill> tradeSkill = trade.flatMap(Skill::byId);
        int tradeLevel = tradeSkill.map(s -> levelIn.applyAsInt(s.id())).orElse(1);
        Worker who = worker(level, station, mob, tradeSkill, tradeLevel);
        StationWork.Result r = StationWork.step(level, station, who, WorkCrates.supply(level, station), WorkCrates.output(level, station));
        Workable w = found.get();
        return Optional.of(switch (r.outcome()) {
            case LOADED, TOOK -> new Turn(Task.WORKING, HANDLING, true, Optional.empty(), List.of());
            case STRUCK -> new Turn(Task.WORKING, StationPace.strokeTicks(w.strokeTicks(),
                    StationPace.level(w.skill(), tradeSkill, tradeLevel)), true, w.skill().map(Skill::id), List.of());
            case WAITING -> Turn.of(Task.WORKING, RECHECK);
            case SHORT -> new Turn(Task.WAITING_FOR_MATERIALS, RECHECK, false, Optional.empty(), wanted(r));
            case FULL -> Turn.of(Task.OUTPUT_FULL, RECHECK);
            case BLOCKED, NOT_A_STATION -> Turn.of(Task.IDLE, RECHECK);
        });
    }

    /**
     * Shows what a turn means to players nearby, once when the worker's task changes: a ghost of what the station is
     * short of over its in crate, a knock on a full out crate.
     */
    public static void cue(ServerLevel level, BlockPos station, PathfinderMob mob, Turn turn) {
        Worker who = worker(level, station, mob, Optional.empty(), 1);
        if (turn.task() == Task.WAITING_FOR_MATERIALS && !turn.wanted().isEmpty()) {
            BlockPos at = crate(level, station, WorkMark.IN).orElse(station.above());
            who.cue(p -> Cue.want(p, turn.wanted(), at));
        } else if (turn.task() == Task.OUTPUT_FULL) {
            BlockPos at = crate(level, station, WorkMark.OUT).orElse(station);
            who.cue(p -> Cue.no(p, at));
        }
    }

    private static Worker worker(ServerLevel level, BlockPos station, PathfinderMob mob, Optional<Skill> trade, int tradeLevel) {
        // Its own skill counts only where it is its trade's; what it is handed goes into the out crates, else drops.
        return Worker.mob(mob, skill -> trade.filter(skill::equals).map(s -> tradeLevel).orElse(1),
                stack -> ItemHandlerHelper.insertItem(WorkCrates.output(level, station), stack, false));
    }

    private static List<ItemStack> wanted(StationWork.Result r) {
        return switch (r.step().orElse(null)) {
            case Step.Load load -> load.ghosts();
            case Step.Stroke stroke -> stroke.ghosts();
            case null, default -> List.of();
        };
    }

    private static Optional<BlockPos> crate(ServerLevel level, BlockPos station, WorkMark mark) {
        for (WorkCrateBlockEntity crate : WorkCrates.around(level, station)) {
            if (crate.mark() == mark) return Optional.of(crate.getBlockPos());
        }
        return Optional.empty();
    }
}
