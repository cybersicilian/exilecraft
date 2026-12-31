package com.cybersicilian.exile_core.automata;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;

/** Server-thread orders. A slot is either autonomous (absent), held, or running a bounded program.
 * Never save a script, pin a chunk, or transfer a command to a replacement unit. */
public final class WorkOrders {
    public enum Channel { DUTY, MOVEMENT, CONSTRUCTION, LOGISTICS }

    public interface Fleet {
        int exile$docked(Channel channel);
        Map<String, Object> exile$scan(Channel channel, Predicate<BlockPos> allowed, BlockPos center);
        boolean exile$within(Channel channel, BlockPos point);
    }

    public record Task(UUID owner, long until, WorkProgram program, BlockPos home, Predicate<BlockPos> allowed) {
        public boolean held() { return program == null; }
        public String mode() { return held() ? "hold" : program.verb().id(); }
    }
    private static final Map<Object, EnumMap<Channel, Task>> TASKS = new WeakHashMap<>();

    private WorkOrders() {}

    public static Task current(Object unit, Channel channel, long now) {
        var slots = TASKS.get(unit);
        var task = slots == null ? null : slots.get(channel);
        if (task == null) return null;
        if (task.until > now && (task.held() || task.allowed.test(null))) return task;
        finish(unit, channel);
        return null;
    }

    public static int remaining(Object unit, Channel channel, long now) {
        var task = current(unit, channel, now);
        return task == null ? 0 : (int) (task.until - now);
    }

    public static boolean held(Mob mob, Channel channel) {
        if (mob.level().isClientSide) return false;
        var task = current(mob, channel, mob.level().getGameTime());
        return task != null && task.held();
    }

    public static void clear(Object unit) { TASKS.remove(unit); }

    static void finish(Object unit, Channel channel) {
        var slots = TASKS.get(unit);
        if (slots == null) return;
        slots.remove(channel);
        if (slots.isEmpty()) clear(unit);
    }

    public static boolean set(Object unit, Channel channel, UUID owner, long now, int seconds) {
        if (seconds < 0 || seconds > 60) return false;
        return assign(unit, channel, now, new Task(owner, now + seconds * 20L, null, null, p -> true));
    }

    public static boolean assign(Object unit, Channel channel, long now, Task next) {
        if (next.until < now || next.until > now + 1200) return false;
        var prior = current(unit, channel, now);
        if (prior != null && !prior.owner.equals(next.owner)) return false;
        if (next.until == now) {
            finish(unit, channel);
            return true;
        }
        TASKS.computeIfAbsent(unit, k -> new EnumMap<>(Channel.class)).put(channel, next);
        if (unit instanceof Mob mob) WorkerGoal.install(mob, channel);
        return true;
    }
}
