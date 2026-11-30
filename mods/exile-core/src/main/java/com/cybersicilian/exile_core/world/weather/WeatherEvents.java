package com.cybersicilian.exile_core.world.weather;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The weather's disasters as they happen, for other mods to hear (Legends' Chronicle, Commons' town mood), as
 * {@code KillCams.listen} does for kill shots. Server thread only.
 */
public final class WeatherEvents {
    /**
     * What happened. A wildfire is heard at each step it burns and a tornado every second it is on the ground, so a
     * listener sees where they go.
     */
    public enum Kind { WILDFIRE_LIT, WILDFIRE_BURNS, WILDFIRE_OUT, FLOOD_RISES, FLOOD_RECEDES, TORNADO }

    /**
     * One disaster event: what, where, and how big (a flood's rise in blocks, a wildfire's steps burned, a funnel's
     * F scale), and the storm or front it belongs to (an id; 0 when none), so repeats can be told apart.
     */
    public record Event(Kind kind, ServerLevel level, BlockPos pos, int size, long storm) {}

    private static final List<Consumer<Event>> LISTENERS = new CopyOnWriteArrayList<>();

    private WeatherEvents() {}

    public static void listen(Consumer<Event> listener) { LISTENERS.add(listener); }

    static void fire(Kind kind, ServerLevel level, BlockPos pos, int size) { fire(kind, level, pos, size, 0); }

    /** For the weather engine's compat and tests; Core's own disasters fire their events themselves. */
    public static void fire(Kind kind, ServerLevel level, BlockPos pos, int size, long storm) {
        Event e = new Event(kind, level, pos, size, storm);
        for (Consumer<Event> l : LISTENERS) l.accept(e);
    }
}
