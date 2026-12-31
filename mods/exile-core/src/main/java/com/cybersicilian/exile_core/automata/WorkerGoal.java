package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile_core.automata.WorkOrders.Channel;
import com.cybersicilian.exile_core.automata.WorkOrders.Task;
import com.cybersicilian.exile_core.automata.WorkProgram.Verb;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** MOVE yields to command-post orders (priority 0) and to the body's own combat while engaged.
 * The companion TARGET goal selects opponents. Only native attacks can inflict damage. */
public final class WorkerGoal extends Goal {
    private final Mob mob;
    private final Channel channel;
    private Task previous;
    private long nextSearch;
    private boolean inbound;

    static void install(Mob mob, Channel channel) {
        if (mob.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof WorkerGoal)) return;
        var goal = new WorkerGoal(mob, channel);
        mob.goalSelector.addGoal(1, goal);
        mob.targetSelector.addGoal(0, goal.new Watch());
    }

    private WorkerGoal(Mob mob, Channel channel) {
        this.mob = mob;
        this.channel = channel;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private Task active() {
        Task task = WorkOrders.current(mob, channel, mob.level().getGameTime());
        if (task == null) return null;
        if (channel == Channel.MOVEMENT) {
            if (!(mob instanceof OwnableEntity pet) || !task.owner().equals(pet.getOwnerUUID())) return null;
        } else if (task.held() || Automata.charge(Automata.cell(mob)) <= 0 || !GolemBody.of(mob).awake(mob)) return null;
        return task;
    }

    private static boolean fighting(Verb verb) {
        return verb == Verb.ATTACK || verb == Verb.ESCORT || verb == Verb.GUARD || verb == Verb.PATROL;
    }

    @Override public boolean canUse() {
        Task task = active();
        if (task == null) return false;
        if (task.held()) return true;
        var verb = task.program().verb();
        if (verb == Verb.GATHER || verb == Verb.UNLOAD) return false;
        return !fighting(verb) || mob.getTarget() == null;
    }

    private void halt() {
        mob.getNavigation().stop();
        if (mob.getVehicle() instanceof Mob mount && clay(mob) && Adapter.CLAY.horse.isInstance(mount))
            mount.getNavigation().stop();
    }

    @Override public void start() { halt(); }
    @Override public void stop() {
        halt();
        previous = null;
    }

    @Override public void tick() {
        Task task = active();
        if (task == null || task.held()) return;
        if (previous != task) {
            nextSearch = 0;
            previous = task;
            inbound = false;
            mob.getNavigation().stop();
        }
        var p = task.program();
        var level = (ServerLevel) mob.level();
        var owner = level.getPlayerByUUID(task.owner());
        switch (p.verb()) {
            case MOVE, HOME -> {
                BlockPos dest = p.verb() == Verb.MOVE ? p.at() : task.home();
                if (walk(task, dest, 1.5)) WorkOrders.finish(mob, channel);
            }
            case GUARD -> walk(task, p.at(), 1.5);
            case PATROL -> {
                if (walk(task, inbound ? p.from() : p.at(), 1.5)) inbound = !inbound;
            }
            case FOLLOW, ESCORT -> {
                if (owner != null) walk(task, owner.blockPosition(), 3);
            }
            case PRESS, PULSE -> press(level, task);
            case MOUNT, EQUIP -> seek(level, task);
            case DISMOUNT -> {
                if (mob.isPassenger()) mob.stopRiding();
                WorkOrders.finish(mob, channel);
            }
            default -> { }
        }
    }

    private boolean walk(Task task, BlockPos dest, double reach) {
        if (!task.allowed().test(dest)) {
            WorkOrders.finish(mob, channel);
            return false;
        }
        var to = Vec3.atBottomCenterOf(dest);
        if (mob.distanceToSqr(to) <= reach * reach) {
            halt();
            return true;
        }
        if (mob.getNavigation().isDone() || mob.tickCount % 10 < 2) {
            if (mob.getVehicle() instanceof Mob mount && clay(mob) && Adapter.CLAY.horse.isInstance(mount))
                mount.getNavigation().moveTo(to.x, to.y, to.z, 1);
            else Porter.walk(mob, to);
        }
        return false;
    }

    private void press(ServerLevel level, Task task) {
        BlockPos at = task.program().at();
        if (!walk(task, at, 2)) return;
        var state = level.getBlockState(at);
        if (!(state.getBlock() instanceof ButtonBlock button)) {
            WorkOrders.finish(mob, channel);
            return;
        }
        if (state.getValue(ButtonBlock.POWERED)) return;
        var hit = level.clip(new ClipContext(mob.getEyePosition(), at.getCenter(),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mob));
        if (hit.getType() != HitResult.Type.MISS && !at.equals(hit.getBlockPos())) return;
        // ButtonBlock accepts only a player cause. Supply the same charge and live window as GolemPresses.
        if (!Automata.spend(mob, Automaton.PRESS_COST)) return;
        GolemPresses.press(level, at);
        button.press(state, level, at, null);
        if (task.program().verb() == Verb.PRESS) WorkOrders.finish(mob, channel);
    }

    private static boolean opponent(Mob mob, Entity victim) {
        // The native Clay target goal uses different soldier colours. Each colour has its own registry type.
        return victim instanceof Enemy && !(victim instanceof OwnableEntity)
                || mob.getType() != victim.getType() && clay(mob) && Adapter.CLAY.soldier.isInstance(victim);
    }

    public static boolean canAttack(Mob mob, Entity victim, Predicate<BlockPos> allowed) {
        return victim instanceof Mob candidate && opponent(mob, candidate)
                && candidate.isAlive() && mob.canAttack(candidate) && !mob.isAlliedTo(candidate)
                && mob.distanceToSqr(candidate) <= 144 && mob.hasLineOfSight(candidate)
                && allowed.test(candidate.blockPosition());
    }

    private final class Watch extends Goal {
        private LivingEntity selected;
        private long next;
        Watch() { setFlags(EnumSet.of(Flag.TARGET)); }

        @Override public boolean canUse() {
            Task task = active();
            return task != null && !task.held() && fighting(task.program().verb())
                    && mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.isRunning()
                            && goal.getPriority() == 0 && goal.getFlags().contains(Flag.MOVE));
        }

        @Override public void start() { next = 0; }
        @Override public void stop() {
            if (selected != null && mob.getTarget() == selected) mob.setTarget(null);
            selected = null;
        }
        @Override public void tick() {
            Task task = active();
            if (task == null || task.held() || !fighting(task.program().verb())
                    || mob.level().getGameTime() < next) return;
            next = mob.level().getGameTime() + 10;
            var p = task.program();
            var owner = mob.level().getPlayerByUUID(task.owner());
            BlockPos center = switch (p.verb()) {
                case GUARD -> p.at();
                case ESCORT -> owner == null ? mob.blockPosition() : owner.blockPosition();
                default -> mob.blockPosition();
            };
            if (p.verb() == Verb.ATTACK) {
                var victim = ((ServerLevel) mob.level()).getEntity(p.target());
                if (!(victim instanceof Mob enemy) || !canAttack(mob, enemy, task.allowed())) {
                    WorkOrders.finish(mob, channel);
                    stop();
                    return;
                }
                selected = enemy;
            } else {
                selected = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(12),
                        m -> m.blockPosition().distSqr(center) <= p.radius() * p.radius() && canAttack(mob, m, task.allowed()))
                        .stream().min(Comparator.comparingDouble(m -> mob.distanceToSqr(m))).orElse(null);
            }
            if (mob.getTarget() != selected) mob.setTarget(selected);
        }
    }

    /** The optional Clay mod owns the upgrade predicate and both arrival effects.
     * Hand the chosen entity to its existing SoldierFollowTarget goal once within reach. */
    private record Clay(Class<?> soldier, Class<?> horse, Method canApply, Method follow) {
        static Clay read() {
            try {
                String root = "com.matthewperiut.clay.";
                Class<?> type = Class.forName(root + "entity.soldier.SoldierDollEntity");
                return new Clay(type, Class.forName(root + "entity.horse.HorseDollEntity"),
                        Class.forName(root + "upgrade.Upgrades").getMethod("canApply", type, ItemStack.class),
                        type.getMethod("setFollowingEntity", Entity.class));
            } catch (ReflectiveOperationException | LinkageError absent) { return null; }
        }
        boolean accepts(Mob soldier, Entity e, WorkProgram p) {
            if (p.verb() == Verb.MOUNT) return !soldier.isPassenger() && horse.isInstance(e) && !e.isVehicle() && e.tickCount > 20;
            if (!(e instanceof ItemEntity drop) || drop.hasPickUpDelay() || !p.matches(drop.getItem())) return false;
            try { return Boolean.TRUE.equals(canApply.invoke(null, soldier, drop.getItem())); }
            catch (ReflectiveOperationException failure) { return false; }
        }
    }
    private static final class Adapter { static final Clay CLAY = Clay.read(); }
    public static boolean clay(Mob mob) { return Adapter.CLAY != null && Adapter.CLAY.soldier.isInstance(mob); }

    private void seek(ServerLevel level, Task task) {
        if (!clay(mob) || level.getGameTime() < nextSearch) return;
        nextSearch = level.getGameTime() + 10;
        Entity best = level.getEntities(mob, mob.getBoundingBox().inflate(8, 4, 8),
                e -> e.isAlive() && Adapter.CLAY.accepts(mob, e, task.program()) && mob.hasLineOfSight(e)
                        && task.allowed().test(e.blockPosition())).stream()
                .min(Comparator.comparingDouble(e -> mob.distanceToSqr(e))).orElse(null);
        if (best == null) return;
        if (mob.distanceToSqr(best) > 2) {
            mob.getNavigation().moveTo(best, 1);
            return;
        }
        try { Adapter.CLAY.follow.invoke(mob, best); }
        catch (ReflectiveOperationException failure) { return; }
        WorkOrders.finish(mob, channel);
    }

    public static Map<String, Object> scan(Mob mob, Predicate<BlockPos> allowed) {
        var nearby = mob.level().getEntities(mob, mob.getBoundingBox().inflate(12), e ->
                e.isAlive() && (opponent(mob, e) || e instanceof ItemEntity || clay(mob) && Adapter.CLAY.horse.isInstance(e))
                        && mob.distanceToSqr(e) <= 144 && mob.hasLineOfSight(e) && allowed.test(e.blockPosition()));
        List<Map<String, Object>> rows = nearby.stream().sorted(Comparator.comparingDouble(e -> mob.distanceToSqr(e)))
                .limit(32).map(e -> Map.<String, Object>of("id", e.getId(), "x", e.getBlockX(), "y", e.getBlockY(),
                        "z", e.getBlockZ(), "type", BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(),
                        "hostile", canAttack(mob, e, allowed),
                        "item", e instanceof ItemEntity drop ? BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).toString() : ""))
                .toList();
        return Map.of("nearby", rows);
    }

    public static boolean carrying(Mob mob) { return mob.getPersistentData().getBoolean(Porter.CARGO); }
}
