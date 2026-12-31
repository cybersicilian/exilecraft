package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.StockpileAccess;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The carrier's job (stone: the tuff golem). A powered carrier with empty hands looks for a loose stack on the ground
 * within {@link #REACH} blocks of its post that the stockpile at its post will take, walks to it, picks it up, walks
 * back and stores it ({@link StockpileAccess#putNear}, within {@link #STORE_RADIUS} of the post). One stack per trip.
 * A golem holding something you gave it is showing it off, not carrying, and does nothing. If the stockpile can't take
 * the stack after all, it is set down at the post.
 */
public final class Porter {
    public static final int REACH = 8;
    public static final int STORE_RADIUS = 3;
    static final double TOUCH = 1.6;
    static final float SPEED = 0.7f;
    /** Persistent data key: the main hand holds cargo (not a display piece). */
    static final String CARGO = "exile_core:automaton_cargo";

    private Porter() {}

    static void step(Mob golem, GolemBody body, ServerLevel level) {
        var task = WorkOrders.current(golem, WorkOrders.Channel.DUTY, level.getGameTime());
        if (task != null && (task.held() || task.program().verb() != WorkProgram.Verb.GATHER
                && task.program().verb() != WorkProgram.Verb.UNLOAD)) return;
        BlockPos post = CellSlot.post(golem);
        if (task != null && !task.allowed().test(post)) return;
        ItemStack hand = golem.getItemBySlot(EquipmentSlot.MAINHAND);
        boolean cargo = golem.getPersistentData().getBoolean(CARGO);
        if (cargo && hand.isEmpty()) cargo = setCargo(golem, body, false); // someone took it from its hands
        if (cargo) {
            if (golem.position().closerThan(Vec3.atBottomCenterOf(post), TOUCH + 0.5)) store(golem, body, level, post, hand);
            else walk(golem, Vec3.atBottomCenterOf(post));
            return;
        }
        if (task != null && task.program().verb() == WorkProgram.Verb.UNLOAD) {
            WorkOrders.finish(golem, WorkOrders.Channel.DUTY);
            return;
        }
        if (!hand.isEmpty()) return; // holding a display piece
        ItemEntity target = nearestWanted(level, post, task);
        if (target == null) return;
        if (golem.position().closerThan(target.position(), TOUCH)) {
            golem.setItemSlot(EquipmentSlot.MAINHAND, target.getItem().copy());
            golem.setGuaranteedDrop(EquipmentSlot.MAINHAND); // cargo is never lost with the golem
            target.discard();
            setCargo(golem, body, true);
        } else {
            walk(golem, target.position());
        }
    }

    private static void store(Mob golem, GolemBody body, ServerLevel level, BlockPos post, ItemStack hand) {
        ItemStack left = ExileServices.stockpiles().putNear(level, post, STORE_RADIUS, hand.copy(), false);
        golem.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        setCargo(golem, body, false);
        if (!left.isEmpty()) {
            ItemEntity dropped = new ItemEntity(level, post.getX() + 0.5, post.getY() + 0.5, post.getZ() + 0.5, left);
            dropped.setPickUpDelay(20 * 60); // don't pick it straight back up
            level.addFreshEntity(dropped);
        }
    }

    /** The closest loose stack near the post that the stockpile there would take some of. */
    static ItemEntity nearestWanted(ServerLevel level, BlockPos post) {
        return nearestWanted(level, post, null);
    }

    private static ItemEntity nearestWanted(ServerLevel level, BlockPos post, WorkOrders.Task task) {
        StockpileAccess piles = ExileServices.stockpiles();
        List<ItemEntity> loose = level.getEntitiesOfClass(ItemEntity.class, new AABB(post).inflate(REACH),
                i -> i.isAlive() && !i.hasPickUpDelay() && !i.getItem().isEmpty());
        Vec3 at = Vec3.atBottomCenterOf(post);
        return loose.stream()
                .filter(i -> task == null || task.program().matches(i.getItem())
                        && i.blockPosition().distSqr(post) <= task.program().radius() * task.program().radius()
                        && task.allowed().test(i.blockPosition()))
                .filter(i -> piles.putNear(level, post, STORE_RADIUS, i.getItem().copy(), true).getCount() < i.getItem().getCount())
                .min(Comparator.comparingDouble(i -> i.distanceToSqr(at)))
                .orElse(null);
    }

    private static boolean setCargo(Mob golem, GolemBody body, boolean now) {
        golem.getPersistentData().putBoolean(CARGO, now);
        body.carrying(golem, now);
        return now;
    }

    /** Walks toward a point, through the brain when the golem has one (F&F golems), else its navigation. */
    static void walk(Mob golem, Vec3 to) {
        var brain = golem.getBrain();
        if (brain.checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED)) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, SPEED, 0));
        } else {
            golem.getNavigation().moveTo(to.x, to.y, to.z, SPEED);
        }
    }
}
