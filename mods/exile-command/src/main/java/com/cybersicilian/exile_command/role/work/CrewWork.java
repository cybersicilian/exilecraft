package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.GoalPick;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile.rules.work.job.WorkRota;
import com.cybersicilian.exile.rules.work.job.WorkRota.Duty;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Task;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;

/**
 * A short shift on the ordinary worker implementations. No permanent role change or second AI goal.
 * Separate district hands keep a quiet woodlot from putting a working quarry to sleep.
 */
public final class CrewWork extends Work {
    private final DistrictHand axe, pick;
    private final Mender build;
    private final Hauler haul;
    private final BenchCraft bench;
    private final YardWork yard;
    private final Map<String, Long> next = new HashMap<>();
    private boolean woodFirst, gathered;
    private Work active;
    private Duty assignment;
    @Nullable private WorkGoal goal;
    @Nullable private CommonsRoles.Home home;

    public CrewWork(PathfinderMob mob) {
        super(mob);
        axe = new DistrictHand(mob);
        pick = new DistrictHand(mob);
        build = new Mender(mob, true, true);
        haul = new Hauler(mob);
        bench = new BenchCraft(mob);
        yard = new YardWork(mob);
    }

    @Override
    public boolean find() {
        ServerLevel level = (ServerLevel) mob.level();
        home = CommonsBuilding.crew(level, mob).orElse(null);
        if (home == null) return false;
        var supply = CrewSupply.read(level, home);
        if (!gathered) {
            int axeLevel = CommonsRoles.level(level, mob, CommonsRoles.workSkill("woodcutter", "logging"));
            int pickLevel = CommonsRoles.level(level, mob, CommonsRoles.workSkill("miner", "mining"));
            woodFirst = axeLevel == pickLevel ? (mob.getId() & 1) == 0 : axeLevel > pickLevel;
        }
        var key = Hand.townKey(level, mob);
        long now = level.getGameTime();
        var situation = new GoalPick.Situation(CommonsRoles.tickOfDay(level, mob), now, next,
                k -> Hand.count(supply.stock(), k), id -> GoalClaims.inTown(mob.getUUID(), id, key, now),
                ThreadLocalRandom.current());
        var plan = CommonsRoles.plan(level, mob);
        // A first bulk store is a prerequisite for field work. Do not scatter a second harvest
        // while the only yard is still blocked, or force an officer's disabled Build order.
        if (supply.camp().camp() && plan.allows(com.cybersicilian.exile.rules.work.job.WorkPlan.Work.BUILD)
                && CommonsBuilding.allows(level, home.town(), Duty.BUILD) && yard.start(home)) {
            assignment = Duty.BUILD;
            goal = null;
            active = yard;
            return true;
        }
        boolean unserved = supply.camp().camp() && CrewDepot.yards(level, home).isEmpty()
                && CrewDepot.route(level, home, new net.minecraft.world.item.ItemStack(
                        net.minecraft.world.item.Items.COBBLESTONE)).isEmpty();
        for (Duty d : plan.shifts(WorkRota.order(supply.woodlot(), supply.quarry(), woodFirst))) {
            if (unserved && (d == Duty.DIG || d == Duty.FELL || d == Duty.BUILD)) continue;
            if (!CommonsBuilding.allows(level, home.town(), d)) continue;
            goal = null;
            if (!d.task.isEmpty()) {
                goal = WorkGoals.all().stream().filter(g -> d.task.equals(g.id()) && g.trades().contains(d.trade))
                        .filter(g -> GoalPick.possible(g, situation)).findFirst().orElse(null);
                if (goal == null) continue;
            }
            active = switch (d) {
                case HAUL -> haul;
                case BUILD -> build;
                case MAKE -> bench;
                case FELL -> axe;
                case DIG -> pick;
            };
            if (active instanceof DistrictHand hand) hand.rotate(goal, supply);
            if (active == bench) bench.use(goal);
            if (active == haul ? !haul.findHarvest(home) : !active.find()) continue;
            assignment = d;
            if (goal != null) next.put(goal.id(), GoalPick.nextStart(goal, now));
            if (active == bench) GoalClaims.hold(mob.getUUID(), goal.id(), key, key, now);
            if (active == axe || active == pick) {
                gathered = true;
                woodFirst = active == pick;
            }
            return true;
        }
        active = null;
        goal = null;
        return false;
    }

    public boolean available() {
        ServerLevel level = (ServerLevel) mob.level();
        return home != null && CommonsBuilding.crew(level, mob).filter(home::equals).isPresent()
                && CommonsBuilding.allows(level, home.town(), assignment)
                && (goal == null || goal.hours().allows(CommonsRoles.tickOfDay(level, mob)));
    }

    public Optional<WorkGoal> goal() { return Optional.ofNullable(goal); }
    public Duty assignment() { return assignment; }
    @Override public boolean tick() { return active != null && active.tick(); }
    @Override public boolean onSupplyTrip() { return active != null && active.onSupplyTrip(); }

    @Override public Task task() { return active == null ? Task.IDLE : active.task(); }
    @Override public int finished() { return active == null ? 0 : active.finished(); }
    @Override public void gaveUp() { if (active != null) active.gaveUp(); }
    @Override public void stop() {
        if (active != null) active.stop();
        GoalClaims.release(mob.getUUID());
        goal = null;
        active = null;
        home = null;
    }
}
