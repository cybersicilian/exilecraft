package com.cybersicilian.exile_core.calendar;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.MinecraftServer;

/**
 * The calendar's day turning, for other mods to hear: feasts, the year's first morning, and (once the realms run in
 * game) the season's world turn. {@link WorldCalendar} calls {@link #turn} once for every calendar day it crosses, in
 * order, so a feast is never skipped by a sleep or a time jump.
 */
public final class CalendarEvents {
    /** One calendar day began: {@code day} is its number in the reckoning (docs/calendar.md). */
    @FunctionalInterface
    public interface Listener {
        void dayTurned(MinecraftServer server, long day);
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private CalendarEvents() {
    }

    public static void register(Listener listener) {
        LISTENERS.add(listener);
    }

    static void turn(MinecraftServer server, long day) {
        for (Listener l : LISTENERS) l.dayTurned(server, day);
    }
}
