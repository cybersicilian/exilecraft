package com.cybersicilian.exile_core.automata;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** Server-thread work permits. No save edits, chunk tickets or references keeping a worker alive.
 * The native scheduler always owns jobs. A hold only closes the indicated gate temporarily. */
public final class WorkOrders {
    public enum Channel { DUTY, MOVEMENT, CONSTRUCTION, LOGISTICS }

    /** A port with independent launch gates. Implemented by the optional logistics integration. */
    public interface Fleet {
        int exile$docked(Channel channel);
    }

    private record Hold(UUID owner, long until) {}
    private static final Map<Object, EnumMap<Channel, Hold>> HOLDS = new WeakHashMap<>();

    private WorkOrders() {}

    public static int remaining(Object unit, Channel channel, long now) {
        var gates = HOLDS.get(unit);
        if (gates == null) return 0;
        var hold = gates.get(channel);
        if (hold == null) return 0;
        if (hold.until > now) return (int) (hold.until - now);
        gates.remove(channel);
        if (gates.isEmpty()) HOLDS.remove(unit);
        return 0;
    }

    public static boolean held(Mob mob, Channel channel) {
        return !mob.level().isClientSide && remaining(mob, channel, mob.level().getGameTime()) > 0;
    }

    public static void clear(Object unit) { HOLDS.remove(unit); }

    /** A zero duration releases. Restrict competing operators even if both can reach the same port. */
    public static boolean set(Object unit, Channel channel, UUID owner, long now, int seconds) {
        if (seconds < 0 || seconds > 60) return false;
        if (remaining(unit, channel, now) > 0 && !HOLDS.get(unit).get(channel).owner.equals(owner)) return false;
        if (seconds == 0) {
            var gates = HOLDS.get(unit);
            if (gates != null) gates.remove(channel);
            return true;
        }
        HOLDS.computeIfAbsent(unit, k -> new EnumMap<>(Channel.class))
                .put(channel, new Hold(owner, now + seconds * 20L));
        if (channel == Channel.MOVEMENT && unit instanceof Mob mob
                && mob.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof Stay)) {
            mob.goalSelector.addGoal(1, new Stay(mob));
        }
        return true;
    }

    /** Leave floating, damage, targeting, and the soldier's own owner checks intact. */
    private static final class Stay extends Goal {
        private final Mob mob;

        Stay(Mob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override public boolean canUse() {
            return held(mob, Channel.MOVEMENT) && mob instanceof OwnableEntity owned
                    && HOLDS.get(mob).get(Channel.MOVEMENT).owner.equals(owned.getOwnerUUID());
        }

        @Override public void start() { mob.getNavigation().stop(); }
    }
}
