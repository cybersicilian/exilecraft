package com.cybersicilian.exile_core.skills;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Local drill instructions overlay the standing order without replacing its route, stance or owner. */
public final class OrderDrills {
    private OrderDrills() {}
    private static volatile BiPredicate<Mob,ServerPlayer> commanded = (unit, p) -> false;
    private record Drill(UUID commander, long until, boolean rest, BlockPos post) {}
    private static final Map<Mob,Drill> orders = new WeakHashMap<>();

    public static void register(BiPredicate<Mob,ServerPlayer> underOrders) {
        commanded = underOrders;
    }

    static boolean underOrders(Mob unit, ServerPlayer p) {
        return unit != null && commanded.test(unit, p);
    }

    static void give(Mob unit, ServerPlayer p, boolean rest, BlockPos post) {
        orders.put(unit, new Drill(p.getUUID(), unit.level().getGameTime() + 12, rest, post));
    }

    static void clear(Mob unit) {
        orders.remove(unit);
    }

    private static Drill current(Mob unit, UUID by) {
        Drill d = orders.get(unit);
        return d != null && d.commander.equals(by) && d.until > unit.level().getGameTime() ? d : null;
    }

    public static boolean resting(Mob unit, UUID by) {
        Drill d = current(unit, by);
        return d != null && d.rest && unit.getTarget() == null;
    }

    public static BlockPos post(Mob unit, UUID by, BlockPos fallback) {
        Drill d = current(unit, by);
        return d != null && !d.rest ? d.post : fallback;
    }
}
