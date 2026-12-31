package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile.rules.work.job.WorkRota.SupplyTrip;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.role.work.Guard;
import com.cybersicilian.exile_command.role.growth.BuilderDispatch;
import com.cybersicilian.exile_command.role.work.Hand;
import com.cybersicilian.exile_command.role.work.Hauler;
import com.cybersicilian.exile_command.role.work.Medic;
import com.cybersicilian.exile_command.role.work.Mender;
import com.cybersicilian.exile_command.role.work.NearHome;
import com.cybersicilian.exile_command.role.work.Shelter;
import com.cybersicilian.exile_command.role.work.Work;
import com.cybersicilian.exile_command.role.work.WorkLoad;
import com.cybersicilian.exile_command.role.work.CrewWork;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import java.util.EnumSet;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A unit's autopilot: while it has no standing order, it does its role's work, and (unless a guard) shelters while
 * hostiles are near. The town's alarm (#1922) sets its duty: what each role does under an alert and in battle. Same priority as {@code OrderGoal} (0) and never at the same time: an order stops it at once.
 * With nothing to do it lets the unit's own routine run (a townsperson's wandering, a golem's patrol).
 */
public final class RoleGoal extends Goal implements SupplyTrip {
    private static final int LOOK_EVERY = 20;
    /** A job with no measurable progress for a minute is dropped and looked for again later. */
    private static final int GIVE_UP = 1200;

    private final PathfinderMob mob;
    private final Shelter shelter;
    private final NearHome nearHome;
    private Alarm.Duty duty = Alarm.Duty.USUAL;
    private RoleKind role;
    @Nullable
    private Work work;
    @Nullable
    private Work active;
    @Nullable private Mender volunteer;
    @Nullable private Work respite;
    @Nullable private CrewWork crew;
    @Nullable private Hand districts;
    private boolean busy;
    private int look;
    private int ticks;
    private int finished;
    private int recheck;
    private boolean restore;

    public RoleGoal(PathfinderMob mob) {
        this.mob = mob;
        this.shelter = new Shelter(mob);
        this.nearHome = new NearHome(mob);
        this.look = 1 + Math.floorMod(mob.getId(), LOOK_EVERY);   // a town loaded at once does not all look on one tick
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.loadedFromDisk() && event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item)
            WorkLoad.restoreReservation(item);
        if (!(event.getEntity() instanceof PathfinderMob m)) return;
        boolean restore = event.loadedFromDisk() && WorkLoad.recorded(m);
        if (!restore && !Roles.unit(m) && Roles.hint(m) == null) return;
        attach(m);
        if (restore) for (var goal : m.goalSelector.getAvailableGoals())
            if (goal.getGoal() instanceof RoleGoal r) r.restore = true;
    }

    /** Put a borrowed hand back before vanilla rolls equipment drops. */
    public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        if (!(e.getEntity() instanceof PathfinderMob m) || !(m.level() instanceof ServerLevel)) return;
        for (var goal : m.goalSelector.getAvailableGoals()) {
            if (!(goal.getGoal() instanceof RoleGoal r)) continue;
            if (r.restore) WorkLoad.recover(m);
            if (goal.isRunning()) goal.stop();
        }
    }

    /** Gives the mob the goal unless it has it (also for a mob enlisted while in the world, {@link Roles#enlist}). */
    public static void attach(PathfinderMob m) {
        for (WrappedGoal g : m.goalSelector.getAvailableGoals()) if (g.getGoal() instanceof RoleGoal) return;
        m.goalSelector.addGoal(0, new RoleGoal(m));
    }

    /**
     * The work goal a mob's worker loop is busy with right now (#2517), for its look-at card; empty when it works no
     * goal (hired work, shelter, orders) or has no worker loop.
     */
    public static Optional<WorkGoal> goalOf(PathfinderMob m) {
        for (WrappedGoal g : m.goalSelector.getAvailableGoals()) {
            if (!(g.getGoal() instanceof RoleGoal r) || !r.busy) continue;
            if (r.active instanceof Hand h) return h.goal();
            if (r.active instanceof CrewWork c) return c.goal();
        }
        return Optional.empty();
    }

    /**
     * What a mob's role work has in hand, in the work's own words ({@code toString}: a mender's gap, book and store),
     * for a GameTest's failure message; empty when it has no worker loop or the work says nothing.
     */
    public static String describe(PathfinderMob m) {
        for (WrappedGoal g : m.goalSelector.getAvailableGoals()) {
            if (!(g.getGoal() instanceof RoleGoal r)) continue;
            Work w = r.busy && r.active != null ? r.active : r.work;
            return w instanceof Mender ? w.toString() : "";
        }
        return "";
    }

    public static Optional<com.cybersicilian.exile.rules.work.job.WorkRota.Duty> shift(PathfinderMob m) {
        for (var goal : m.goalSelector.getAvailableGoals()) {
            if (goal.getGoal() instanceof RoleGoal r && r.busy && r.active instanceof CrewWork c)
                return Optional.of(c.assignment());
        }
        return Optional.empty();
    }

    private static Work workFor(RoleKind role, PathfinderMob mob) {
        return switch (role) {
            case MENDER -> new Mender(mob);
            case HAULER -> new Hauler(mob);
            case GUARD -> new Guard(mob);
            case MEDIC -> new Medic(mob);
            // One worker loop (#2490 M6): hired or not, district or station, the Hand picks the work in one order.
            case WORKER, DISTRICT -> new Hand(mob);
            case CIVILIAN -> null;
        };
    }

    private boolean free() {
        return !mob.hasData(CommandRegistries.ORDER) && !mob.isPassenger() && !mob.isSleeping()
                && !Roles.followingEmployer(mob);
    }

    @Override
    public boolean canUse() {
        if (restore) {
            restore = false;
            WorkLoad.recover(mob);
        }
        if (!free() || --look > 0) return false;
        look = LOOK_EVERY;
        if (!Roles.unit(mob) && Roles.hint(mob) == null) return false;   // discharged: its own mob again
        RoleKind now = Roles.role(mob);
        if (now != role) {
            role = now;
            work = workFor(now, mob);
        }
        duty = Alarms.duty((ServerLevel) mob.level(), mob, role);
        shelter.duty(duty);
        if ((duty == Alarm.Duty.SHELTER || role.shelters()) && shelter.find()) {
            active = shelter;
            return true;
        }
        if (duty == Alarm.Duty.NEAR_HOME && nearHome.find()) {
            active = nearHome;
            return true;
        }
        WorkPlan plan = WorkPlan.DEFAULT;
        if (duty == Alarm.Duty.USUAL && net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            if (!mob.hasData(CommandRegistries.ROLE) && Roles.hint(mob) == null && Roles.station(mob).isEmpty()) {
                plan = com.cybersicilian.exile_command.compat.CommonsRoles.plan((ServerLevel) mob.level(), mob);
                if (role != RoleKind.GUARD && role != RoleKind.MEDIC) {
                    if (respite == null) respite = new com.cybersicilian.exile_command.compat.CommonsBreak(mob);
                    if (respite.find()) {
                        active = respite;
                        return true;
                    }
                }
            }
            // An ordinary district worker who also carries goods (miner, farmer) tries their trade first.
            if (role == RoleKind.HAULER && !mob.hasData(CommandRegistries.ROLE) && Roles.hint(mob) == null
                    && Roles.station(mob).isEmpty() && com.cybersicilian.exile_command.compat.CommonsRoles.profession(mob).isPresent()) {
                // Let a farmer or miner prioritize an existing delivery without changing trade.
                if (plan.rank(WorkPlan.Work.HAUL) == com.cybersicilian.exile.rules.work.WorkPriority.FIRST
                        && work != null && work.find()) {
                    active = work;
                    return true;
                }
                if (districts == null) districts = new Hand(mob);
                if (districts.findDistrict()) {
                    active = districts;
                    return true;
                }
            }
            if ((role == RoleKind.CIVILIAN || role == RoleKind.MENDER)
                    && CommonsBuilding.crew((ServerLevel) mob.level(), mob).isPresent()) {
                if (crew == null) crew = new CrewWork(mob);
                if (crew.find()) {
                    active = crew;
                    return true;
                }
            }
        }
        if (role == RoleKind.CIVILIAN && plan.allows(WorkPlan.Work.BUILD) && duty == Alarm.Duty.USUAL
                && BuilderDispatch.called((ServerLevel) mob.level(), mob)) {
            if (volunteer == null) volunteer = new Mender(mob, true);
            if (volunteer.find()) {
                active = volunteer;
                return true;
            }
        }
        if (role == RoleKind.MENDER && !plan.allows(WorkPlan.Work.BUILD)
                || role == RoleKind.HAULER && !plan.allows(WorkPlan.Work.HAUL)) {
            Roles.task(mob, Task.IDLE);
            return false;
        }
        if (work != null) work.duty(duty);
        if (work != null && work.find()) {
            active = work;
            return true;
        }
        Roles.task(mob, work != null ? work.idleTask() : Task.IDLE);
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (!free() || !busy || Roles.role(mob) != role) return false;
        if (active == crew && crew != null && !crew.available()) return false;
        if (++recheck >= LOOK_EVERY) { // the alarm moved: look again under the new duty
            recheck = 0;
            if (Alarms.duty((ServerLevel) mob.level(), mob, role) != duty) return false;
            if (active == volunteer && !BuilderDispatch.called((ServerLevel) mob.level(), mob)) return false;
        }
        // Work gives way to shelter when hostiles come near; shelter ends by itself when they're gone.
        return active == shelter || active == nearHome || !role.shelters() || Work.hostiles(mob, Shelter.NEAR).isEmpty();
    }

    @Override public boolean onSupplyTrip() { return SupplyTrip.active(busy, active); }

    @Override
    public void start() {
        busy = true;
        ticks = 0;
        finished = active.finished();
        recheck = 0;
        Roles.task(mob, active.task());
    }

    @Override
    public void tick() {
        // A guard's beat and a worker's shift run until they end themselves; other jobs give up after a minute.
        boolean endless = active == shelter || role == RoleKind.GUARD || role == RoleKind.WORKER;
        boolean going = active.tick();
        if (active.finished() != finished) {   // one piece of a longer job is done: the minute starts over
            finished = active.finished();
            ticks = 0;
        }
        if (going && !endless && ++ticks >= GIVE_UP) {
            active.gaveUp();
            going = false;
        }
        busy = going;
        Roles.task(mob, active.task());
    }

    @Override
    public void stop() {
        if (active != null) active.stop();
        active = null;
        busy = false;
        look = 0;
        Roles.task(mob, mob.hasData(CommandRegistries.ORDER) ? Task.ORDERED : Task.IDLE);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
