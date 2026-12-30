package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.work.WorkerSkills;
import com.cybersicilian.exile.rules.work.goal.Stuck;
import com.cybersicilian.exile.rules.work.job.WorkRota.SupplyTrip;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One role's job, driven by {@code RoleGoal}: look for work about once a second, then tick it until it is done or
 * the unit is ordered, sheltered or given another role. Shared walking and lookup helpers live here.
 */
public abstract class Work implements SupplyTrip {
    protected final PathfinderMob mob;
    /** What the town's alarm asks of the unit now (#1922), set by {@code RoleGoal} before each {@link #find}. */
    protected Alarm.Duty duty = Alarm.Duty.USUAL;
    private BlockPos walkingTo;
    /** Ticks until a path may be looked for again, how many searches in a row got nowhere, and where the last began. */
    private int repath, searches;
    private Vec3 searchedFrom = Vec3.ZERO;
    /** The longest wait between searches for a target no path reaches: a search is the dearest thing a walker does. */
    private static final int LONGEST_WAIT = 40;
    /** What the unit held before the work put something in its hand, given back when the work ends. */
    private ItemStack before = ItemStack.EMPTY;
    private boolean holding;
    private boolean recorded, loaded;
    /** The stuck watch on the walk (#2508, after Millénaire's stuck delay and recovery). */
    private final Stuck stuck = new Stuck(com.cybersicilian.exile.rules.work.goal.WorkGoal.STUCK_TICKS);
    /** Set when the walk gave up on {@link #walkingTo}: the target is out of reach. */
    private boolean lost;

    protected Work(PathfinderMob mob) {
        this.mob = mob;
    }

    public void duty(Alarm.Duty duty) {
        this.duty = duty;
    }

    /** Looks for work; true starts it. */
    public abstract boolean find();

    /** One tick of the work; false when it is done. */
    public abstract boolean tick();

    /** Called when the work ends for any reason: put back what is carried. */
    public void stop() {
        walkingTo = null;
        stuck.reset();
        lost = false;
        mob.getNavigation().stop();
        if (recorded) {
            WorkLoad.clear(mob);
            recorded = loaded = false;
        }
        if (holding) mob.setItemSlot(EquipmentSlot.MAINHAND, before);
        before = ItemStack.EMPTY;
        holding = false;
    }

    /** The unit worked a minute without finishing (its target out of reach); {@link #stop} follows. */
    public void gaveUp() {
    }

    /** Puts {@code stack} in the unit's hand for the work, keeping what it held to give back in {@link #stop}. */
    protected void hold(ItemStack stack) {
        if (!holding) before = mob.getItemBySlot(EquipmentSlot.MAINHAND);
        holding = true;
        mob.setItemSlot(EquipmentSlot.MAINHAND, stack);
    }

    /** Record actual goods separately from the single item displayed, and a borrowed tool at its live durability. */
    protected final void receipt(List<ItemStack> cargo, boolean borrowed, @javax.annotation.Nullable java.util.UUID town) {
        recorded = true;
        loaded = cargo.stream().anyMatch(stack -> !stack.isEmpty());
        WorkLoad.record(mob, holding ? before : null, cargo, borrowed, town);
    }

    protected final boolean resident() {
        return net.neoforged.fml.ModList.get().isLoaded("exile_commons") && CommonsRoles.isTownsperson(mob);
    }

    /** Only accepted goods earn practice. Empty returns, refunds and dropped loads earn none. */
    protected final void delivered(ServerLevel level, int count) {
        if (count > 0 && resident()) CommonsRoles.train(level, mob, "agility", 3 + Math.min(8, count / 4));
    }

    private double walkSpeed() {
        if (!loaded || !resident() || !(mob.level() instanceof ServerLevel level)) return 0.9;
        return 0.9 * WorkerSkills.carryFactor(CommonsRoles.level(level, mob, "agility"));
    }

    /** The same live task decides both stray recovery and whether stuck movement may skip terrain. */
    @Override public boolean onSupplyTrip() { return false; }

    public abstract Task task();

    /** What the roster shows while there is nothing to do. */
    public Task idleTask() {
        return Task.IDLE;
    }

    /** Ticks without getting nearer before the walk tries to recover; a goal sets its own. */
    protected void stuckAfter(int ticks) {
        stuck.limit(ticks);
    }

    /** True once the walk gave up on its target (no nearer after a fresh path and a hop); cleared by a new target. */
    protected boolean lost() {
        return lost;
    }

    /** Pieces of work done so far, for a job made of many: the give-up watch ({@code RoleGoal}) starts over at each. */
    public int finished() {
        return 0;
    }

    /** Whether a stuck walk may hop beside its target when no player is near to see it (Millénaire's jump). */
    protected boolean hops() {
        return false;
    }

    /** Walks toward {@code to}; true once within {@code reach} blocks of its centre. */
    protected boolean walk(BlockPos to, double reach) {
        Vec3 c = Vec3.atBottomCenterOf(to);
        if (!to.equals(walkingTo)) {
            stuck.reset();
            lost = false;
            searchAgain();
        }
        if (mob.distanceToSqr(c) <= reach * reach) {
            mob.getNavigation().stop();
            stuck.reset();
            return true;
        }
        boolean trip = onSupplyTrip();
        long now = mob.level().getGameTime();
        double distance = Math.sqrt(mob.distanceToSqr(c));
        if (trip && FieldTrace.ENABLED && (!to.equals(walkingTo) || mob.tickCount % 100 == 0))
            FieldTrace.walk(mob, to, loaded, false);
        switch (trip ? stuck.onFoot(now, distance) : stuck.travel(now, distance)) {
            case GOING -> { }
            case REPATH -> searchAgain();
            case HOP -> {
                if (!hops()) searchAgain();
                else if (!hop(to)) lost = true;
            }
            case GIVE_UP -> {
                if (trip || hops()) lost = true;
                else {      // roles without the watch keep re-pathing, as they always did
                    searchAgain();
                    stuck.reset();
                }
            }
        }
        if (lost) {
            if (trip && FieldTrace.ENABLED) FieldTrace.walk(mob, to, loaded, true);
            mob.getNavigation().stop();
            walkingTo = to;
            return false;
        }
        walkingTo = to;
        if (mob.getNavigation().isDone() && --repath <= 0) {
            // A leg that got somewhere is followed by the next at once; one that didn't waits longer each time.
            if (mob.position().distanceToSqr(searchedFrom) > 4) searches = 0;
            searchedFrom = mob.position();
            mob.getNavigation().moveTo(c.x, c.y, c.z, walkSpeed());
            repath = searches == 0 ? 1 : Math.min(LONGEST_WAIT, 5 << Math.min(searches, 3));
            searches++;
        }
        mob.getLookControl().setLookAt(c.x, c.y + 0.5, c.z);
        return false;
    }

    /** Drops the path in hand, so the next step of the walk looks for a fresh one. */
    private void searchAgain() {
        mob.getNavigation().stop();
        repath = 0;
        searches = 0;
    }

    /** Puts the unit on a free spot beside {@code to} if no player is near either end; true if it hopped. */
    private boolean hop(BlockPos to) {
        net.minecraft.world.level.Level level = mob.level();
        // Where nothing ticks they would stand frozen until a player came.
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !server.isPositionEntityTicking(to)) return false;
        if (level.getNearestPlayer(mob, 32) != null) return false;
        if (level.getNearestPlayer(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 32, false) != null) return false;
        for (BlockPos p : BlockPos.betweenClosed(to.offset(-1, -1, -1), to.offset(1, 1, 1))) {
            if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                mob.getNavigation().stop();
                mob.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                return true;
            }
        }
        return false;
    }

    /** Hostiles within {@code r} blocks; the town's own units (an enlisted Deep One is an {@code Enemy}) are not. */
    public static List<Mob> hostiles(PathfinderMob mob, double r) {
        return hostiles(mob.level(), mob.getBoundingBox().inflate(r));
    }

    /** Hostiles inside {@code box}. */
    public static List<Mob> hostiles(net.minecraft.world.level.Level level, AABB box) {
        return level.getEntitiesOfClass(Mob.class, box, e -> e instanceof Enemy && e.isAlive() && !Roles.unit(e));
    }
}
