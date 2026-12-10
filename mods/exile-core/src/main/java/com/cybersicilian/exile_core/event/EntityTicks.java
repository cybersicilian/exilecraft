package com.cybersicilian.exile_core.event;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * One {@link EntityTickEvent.Post} listener for Exile Core's server-side entity hooks (#2261 item 7). Before, each hook
 * was its own bus listener, so every entity on both the client and the server called fourteen of them a tick only to
 * fail an {@code instanceof} or side test. Now the client side returns at once, and on the server an entity's class
 * is matched against the hooks once (a {@link ClassValue}), so a pig runs only the hooks that take a pig.
 *
 * <p>Register at mod construction with {@link #server}; a hook gets the entity cast to its class and the server level.
 * Hooks run in registration order, at the bus's normal priority.
 */
public final class EntityTicks {
    private static final Route<?>[] NONE = new Route<?>[0];
    private static final List<Route<?>> ROUTES = new CopyOnWriteArrayList<>();
    private static volatile ClassValue<Route<?>[]> byClass = table();

    static {
        NeoForge.EVENT_BUS.addListener(EntityTicks::tick);
    }

    private EntityTicks() {}

    private record Route<T extends Entity>(Class<T> type, BiConsumer<T, ServerLevel> run) {
        void accept(Entity e, ServerLevel level) { run.accept(type.cast(e), level); }
    }

    /** Runs {@code hook} after each server tick of every entity that is a {@code type}. */
    public static <T extends Entity> void server(Class<T> type, BiConsumer<T, ServerLevel> hook) {
        ROUTES.add(new Route<>(type, hook));
        byClass = table();   // a fresh table: classes already matched are matched again with the new hook
    }

    private static ClassValue<Route<?>[]> table() {
        return new ClassValue<>() {
            @Override
            protected Route<?>[] computeValue(Class<?> type) {
                List<Route<?>> hit = new ArrayList<>();
                for (Route<?> r : ROUTES) if (r.type().isAssignableFrom(type)) hit.add(r);
                return hit.isEmpty() ? NONE : hit.toArray(NONE);
            }
        };
    }

    private static void tick(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level)) return;
        for (Route<?> r : byClass.get(e.getClass())) r.accept(e, level);
    }
}
