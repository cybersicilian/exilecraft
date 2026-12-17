package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.GoalPick;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * A worker's job (docs/station-work.md, #689): walk to the station it was given, then step it over and over (load
 * from the in crates, stroke, wait while it works, take out into the out crates) through the day plan's work phase.
 * Out of the work phase it lets the townsperson's own day run (home, market, bed); RoleGoal shelters it from hostiles
 * like every role but the guard. A station that is gone ends the job: the unit goes back to its default role. With
 * Commons, each day's work waits for payday (the wage from the in crates); a worker who quits stops being one.
 *
 * <p>A townsperson nobody hired whose default role is this one works their own trade (#2467): in the work phase they
 * take a station in their town that trains their trade's skill ({@link TradeStations}), unpaid, and while they do real
 * work there the trade makes no abstract daily figure. With no such station they stay idle and the figure goes on.
 *
 * <p>Unhired, the station is the one a {@link WorkGoal} names (#2508): a station goal's place is the skill its station
 * trains ({@code cooking} for a cook's pot, {@code smithing} for a furnace), or {@code trade} for the worker's own trade
 * skill; its {@code max_per_place} and stuck delay hold as for a district hand.
 */
public final class StationHand extends Work {
    /** How near the station it stands to work it: next to it, reaching over its crates. */
    public static final double REACH = 2.5;
    /** XP a stroke trains (a day's trade earns about ten a unit of output). */
    public static final long XP_PER_STROKE = 1;

    private Task task = Task.WORKING;
    private Task idle = Task.IDLE;
    private int wait;
    /** The station of their own trade they took, when nobody hired them (#2467), and their town's centre. */
    @javax.annotation.Nullable private BlockPos own;
    @javax.annotation.Nullable private BlockPos town;
    /** The station goal {@link Hand} chose for an unhired find (#2508); null works the trade's own skill. */
    @javax.annotation.Nullable private WorkGoal goal;

    public StationHand(PathfinderMob mob) {
        super(mob);
    }

    void use(@javax.annotation.Nullable WorkGoal goal) {
        this.goal = goal;
    }

    @Override
    protected boolean hops() {
        return true;
    }

    @Override
    public boolean find() {
        Optional<BlockPos> station = Roles.station(mob);
        if (!CoreWork.loaded()) return false;
        ServerLevel level = (ServerLevel) mob.level();
        if (station.isEmpty()) return findOwn(level);
        if (!level.isLoaded(station.get())) return false;
        if (!CoreWork.isStation(level, station.get())) {
            Roles.unassign(mob);
            return false;
        }
        idle = Task.IDLE;
        if (!workPhase(level)) return false;
        if (!commons()) return true;
        // Paid before the day's work (#690): an unpaid worker waits by the station; one who quit is a worker no more.
        switch (CommonsRoles.payday(level, mob)) {
            case WORK -> {
                return true;
            }
            case UNPAID -> {
                idle = Task.UNPAID;
                return false;
            }
            case LEFT -> {
                Roles.unassign(mob);
                return false;
            }
        }
        return false;
    }

    /** A station of their own trade in their town, when they have a trade and one stands free (#2467). */
    private boolean findOwn(ServerLevel level) {
        idle = Task.IDLE;
        if (!commons() || !workPhase(level)) return false;
        Optional<String> skill = goal == null || goal.place().equals(WorkGoal.TRADE) ? CommonsRoles.tradeSkill(mob)
                : Optional.of(goal.place());
        Optional<BlockPos> center = CommonsRoles.townCenter(level, mob.blockPosition());
        if (skill.isEmpty() || center.isEmpty()) return false;
        if (own != null && !CoreWork.isStation(level, own)) {
            TradeStations.release(own, mob);
            own = null;
        }
        Optional<BlockPos> got = TradeStations.claim(level, mob, skill.get(), center.get());
        if (got.isPresent() && goal != null) {
            String key = Hand.townKey(level, mob);
            if (!GoalPick.room(goal, GoalClaims.at(mob.getUUID(), goal.id(), key + "@" + got.get().toShortString(), level.getGameTime()))) {
                TradeStations.release(got.get(), mob);
                got = Optional.empty();
            } else {
                GoalClaims.hold(mob.getUUID(), goal.id(), key, key + "@" + got.get().toShortString(), level.getGameTime());
                stuckAfter(goal.stuckTicks());
            }
        }
        own = got.orElse(null);
        town = center.get();
        return own != null;
    }

    @Override
    public Task idleTask() {
        return idle;
    }

    private boolean workPhase(ServerLevel level) {
        return !commons() || CommonsRoles.workPhase(level, mob);
    }

    private static boolean commons() {
        return ModList.get().isLoaded("exile_commons");
    }

    @Override
    public boolean tick() {
        Optional<BlockPos> station = Roles.station(mob).or(() -> Optional.ofNullable(own));
        ServerLevel level = (ServerLevel) mob.level();
        if (station.isEmpty() || !workPhase(level)) return false;
        BlockPos at = station.get();
        boolean mine = Roles.station(mob).isEmpty();
        if (!walk(at, REACH)) {
            task = Task.WORKING;
            if (!lost()) return true;
            if (mine) {         // out of reach after a fresh path and a hop: let the station go, and try another
                TradeStations.refuse(level, at, mob);
                own = null;
            }
            return false;
        }
        Vec3 c = Vec3.atCenterOf(at);
        mob.getLookControl().setLookAt(c.x, c.y, c.z);
        if (--wait > 0) return true;
        Optional<String> trade = commons() ? CommonsRoles.tradeSkill(mob) : Optional.empty();
        Optional<CoreWork.Turn> turn = CoreWork.step(level, at, mob, trade,
                skill -> commons() ? CommonsRoles.level(level, mob, skill) : 1);
        if (turn.isEmpty()) {
            if (mine) {
                TradeStations.release(at, mob);
                own = null;
            } else {
                Roles.unassign(mob);
            }
            return false;
        }
        CoreWork.Turn t = turn.get();
        if (mine && t.task() == Task.IDLE) {   // it can't work as built: another of the trade's stations may
            TradeStations.refuse(level, at, mob);
            own = null;
            return false;
        }
        if (mine && t.task() == Task.WORKING && town != null) {   // real work at their own trade's station: no figure today
            CommonsRoles.profession(mob).ifPresent(p -> TradeStations.worked(level, mob, at, town, p));
        }
        if (t.task() != task) CoreWork.cue(level, at, mob, t);
        task = t.task();
        wait = t.pause();
        if (t.swing()) mob.swing(InteractionHand.MAIN_HAND);
        if (commons()) t.trained().ifPresent(skill -> CommonsRoles.train(level, mob, skill, XP_PER_STROKE));
        return true;
    }

    @Override
    public void stop() {
        super.stop();
        GoalClaims.release(mob.getUUID());
        task = Task.WORKING;
        wait = 0;
        if (own != null) TradeStations.release(own, mob);
        own = null;
    }

    @Override
    public Task task() {
        return task;
    }
}
