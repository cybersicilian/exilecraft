package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.LampDay;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A lamplighter's round (#2758, docs/cavern-towns.md § Living below): when the town's lamps are not at the hour's level
 * ({@link LampDay#target} on the town's own clock: up at its sunrise, down at its sunset), the lamplighter takes a
 * lantern in hand and walks them, nearest first, stopping under each for a beat to turn it. A lamp out of reach (on a
 * ledge the walk cannot find) is turned from below with the pole. The {@code lamps} work goal runs it ({@link Hand});
 * while a round is due, {@code CavernClock} calls the lamplighter out of bed.
 */
public final class LampRound extends Work {
    /** Ticks spent under a lamp turning it: the beat a player sees. */
    static final int TURN_TICKS = 20;
    /** How near a lamp's floor spot the lamplighter stands to turn it (a pole's reach). */
    static final double REACH = 2.5;
    /** How far below a lamp its floor is looked for (a chain from the hall's roof). */
    static final int DROP = 16;

    @Nullable private WorkGoal goal;
    private final Deque<BlockPos> round = new ArrayDeque<>();
    private int target;
    private int beat;

    LampRound(PathfinderMob mob) {
        super(mob);
    }

    void use(WorkGoal goal) {
        this.goal = goal;
    }

    @Override
    protected boolean hops() {
        return true;
    }

    /** The lamps of the town whose ground {@code at} is on, if it has any (a cavern town's, {@link TownBuilds.Town#lamps}). */
    static Optional<TownBuilds.Town> lampsAt(ServerLevel level, BlockPos at) {
        return CommonsPosts.town(level, at).flatMap(id -> TownBuilds.get(level).existing(id)).filter(t -> !t.lamps.isEmpty());
    }

    /** Whether any lamp of the town {@code home} is in is not at the hour's level: a round is due. */
    public static boolean dueAt(ServerLevel level, BlockPos home) {
        return lampsAt(level, home).map(t -> {
            int lit = LampDay.target(LampDay.timeOfDay(level, t));
            return t.lamps.stream().anyMatch(l -> LampDay.due(level, l, lit));
        }).orElse(false);
    }

    @Override
    public boolean find() {
        round.clear();
        beat = 0;
        if (goal == null) return false;
        ServerLevel level = (ServerLevel) mob.level();
        BlockPos home = CommonsRoles.home(mob).orElse(mob.blockPosition());
        Optional<TownBuilds.Town> town = lampsAt(level, home);
        if (town.isEmpty()) return false;
        target = LampDay.target(LampDay.timeOfDay(level, town.get()));
        List<BlockPos> due = new ArrayList<>();
        for (BlockPos l : town.get().lamps) if (LampDay.due(level, l, target)) due.add(l);
        if (due.isEmpty()) return false;
        BlockPos from = mob.blockPosition();
        while (!due.isEmpty()) {                 // nearest first, each from the last: a walk, not a zigzag
            BlockPos at = from;
            BlockPos next = due.stream().min(java.util.Comparator.comparingDouble(l -> l.distSqr(at))).orElseThrow();
            due.remove(next);
            round.add(next);
            from = next;
        }
        stuckAfter(goal.stuckTicks());
        hold(new ItemStack(Items.LANTERN));
        return true;
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        while (!round.isEmpty() && !LampDay.due(level, round.peek(), target)) round.poll(); // turned already, or taken
        BlockPos lamp = round.peek();
        if (lamp == null) return false;
        if (!walk(floor(level, lamp), REACH) && !lost()) return true;
        mob.getLookControl().setLookAt(lamp.getX() + 0.5, lamp.getY() + 0.5, lamp.getZ() + 0.5);
        if (beat++ == 0) mob.swing(InteractionHand.MAIN_HAND);
        if (beat < TURN_TICKS) return true;
        LampDay.turn(level, lamp, target);
        level.playSound(null, lamp, target == LampDay.DAY ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH,
                SoundSource.NEUTRAL, 0.6F, 1.0F);
        round.poll();
        beat = 0;
        return !round.isEmpty();
    }

    /** Where to stand to turn a lamp: the first floor under it, else under the lamp itself. */
    static BlockPos floor(ServerLevel level, BlockPos lamp) {
        BlockPos.MutableBlockPos p = lamp.mutable();
        for (int i = 0; i < DROP; i++) {
            p.move(Direction.DOWN);
            if (level.getBlockState(p).isFaceSturdy(level, p, Direction.UP)) return p.above();
        }
        return lamp;
    }

    @Override
    public void stop() {
        super.stop();
        round.clear();
        beat = 0;
    }

    @Override
    public Task task() {
        return Task.LIGHTING;
    }
}
