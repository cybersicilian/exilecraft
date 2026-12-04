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
    /** What happened. */
    public enum Kind { WILDFIRE_LIT, WILDFIRE_OUT, FLOOD_RISES, FLOOD_RECEDES }

    /** One disaster event: what, where, and how big (a flood's rise in blocks, a wildfire's steps burned). */
    public record Event(Kind kind, ServerLevel level, BlockPos pos, int size) {}

    private static final List<Consumer<Event>> LISTENERS = new CopyOnWriteArrayList<>();

    private WeatherEvents() {}

    public static void listen(Consumer<Event> listener) { LISTENERS.add(listener); }

    static void fire(Kind kind, ServerLevel level, BlockPos pos, int size) {
        Event e = new Event(kind, level, pos, size);
        for (Consumer<Event> l : LISTENERS) l.accept(e);
    }
}
