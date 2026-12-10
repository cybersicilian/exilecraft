package com.cybersicilian.exile_core.calendar;

import com.cybersicilian.exile.rules.calendar.CalendarDate;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.function.ObjLongConsumer;
import java.util.function.ToIntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The world's calendar (docs/calendar.md): today's day in {@link Reckonings#FALL}, saved with the overworld.
 *
 * <p>It follows the season clock, not the day counter. Serene Seasons waits on an empty server
 * ({@code progress_season_while_offline = false}) while the overworld's day time runs on, so the two drift apart. The
 * calendar counts the season clock's days (its day of the year, plus a year each time it wraps), so the month on the
 * calendar is always the sub-season outside. Without Serene Seasons it counts world days.
 *
 * <p>Systems that stamp world days (overworld day time / 24000) convert with {@link #dated}; the Chronicle stamps
 * the calendar day itself, so its dates stay exact.
 */
public final class WorldCalendar extends SavedData {
    private static final String NAME = "exile_core_calendar";
    private static final int CHECK_TICKS = 20;
    /** The season clock's day of the year in a level, 0 to {@code yearDays - 1}. Serene Seasons installs its own. */
    private static ToIntFunction<ServerLevel> source = level ->
            (int) Math.floorMod(level.getDayTime() / 24000L, (long) reckoning().yearDays());
    /** Moves the season clock on by a jump of the overworld's day time; nothing without Serene Seasons (the day time is the clock). */
    private static ObjLongConsumer<ServerLevel> skip = (level, ticks) -> {};

    /** Today: days since the 1st of Thaw in the Wake's year. */
    private long day;
    /** The calendar day this world began (its Wake); the 1st of Thaw unless the seasons start elsewhere. */
    private long wake;
    /** The season clock's day of the year when last looked at; -1 before the first look. */
    private int lastOfYear = -1;
    /** The world day when last looked at, for {@link #dated}. */
    private long worldDay;

    public static Reckoning reckoning() {
        return Reckonings.FALL;
    }

    public static WorldCalendar get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WorldCalendar::new, WorldCalendar::load, null), NAME);
    }

    /** Today's calendar day. */
    public static long today(MinecraftServer server) {
        return look(server).day;
    }

    public static CalendarDate date(MinecraftServer server) {
        return reckoning().date(today(server));
    }

    /** The calendar day this world began. */
    public static long wakeDay(MinecraftServer server) {
        return look(server).wake;
    }

    /**
     * A world day as a calendar day, counted back or forward from today. Exact while the season clock has run with the
     * world since; across an empty-server stretch it is off by that stretch.
     */
    public static long dated(MinecraftServer server, long worldDay) {
        WorldCalendar c = look(server);
        return c.day + (worldDay - c.worldDay);
    }

    /** Called from the Serene Seasons compat: its day of the year (its sub-seasons are the months). */
    public static void installSource(ToIntFunction<ServerLevel> seasonDayOfYear) {
        source = seasonDayOfYear;
    }

    /** Called from the Serene Seasons compat: how its season clock takes a jump of the overworld's day time. */
    public static void installSkip(ObjLongConsumer<ServerLevel> seasonSkip) {
        skip = seasonSkip;
    }

    /**
     * The overworld's day time was just set forward from {@code from} to {@code to} at once (#2364: a world back from
     * being off catches up to its sim database's clock). The season clock moves as far, players online or not, and the
     * calendar takes the jump as one step: the whole years in it are counted on at once, with no day turned for each,
     * and the days past them turn at the next look, as any day does (at most a year's worth).
     */
    public static void skipped(MinecraftServer server, long from, long to) {
        if (to <= from) return;
        ServerLevel overworld = server.overworld();
        skip.accept(overworld, to - from);
        WorldCalendar c = get(server);
        if (c.lastOfYear < 0) return;   // never looked at: the first look starts it where the clock now stands
        int yearDays = reckoning().yearDays();
        int crossed = Math.floorMod(source.applyAsInt(overworld) - c.lastOfYear, yearDays);
        long days = to / 24000L - from / 24000L;
        long years = Math.max(0L, Math.round((days - crossed) / (double) yearDays));
        if (years > 0) {
            c.day += years * yearDays;
            c.setDirty();
        }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(CalendarSync.TYPE, CalendarSync.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> CalendarSync.receive(msg))));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % CHECK_TICKS == 0) look(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) send(sp, look(sp.server));
        });
    }

    /** Brings the calendar up to the season clock, turning each day crossed, and returns it. */
    private static WorldCalendar look(MinecraftServer server) {
        WorldCalendar c = get(server);
        ServerLevel overworld = server.overworld();
        int yearDays = reckoning().yearDays();
        int ofYear = Math.floorMod(source.applyAsInt(overworld), yearDays);
        long worldDay = overworld.getDayTime() / 24000L;
        if (c.worldDay != worldDay) {
            c.worldDay = worldDay;
            c.setDirty();
        }
        if (c.lastOfYear < 0) {
            c.day = ofYear;
            c.wake = ofYear;
            c.lastOfYear = ofYear;
            c.setDirty();
            return c;
        }
        int crossed = Math.floorMod(ofYear - c.lastOfYear, yearDays);
        if (crossed == 0) return c;
        c.lastOfYear = ofYear;
        c.setDirty();
        for (int i = 0; i < crossed; i++) CalendarEvents.turn(server, ++c.day);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, c);
        return c;
    }

    private static void send(ServerPlayer player, WorldCalendar c) {
        ToClient.send(player, new CalendarSync(c.day, c.worldDay));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("day", day);
        tag.putLong("wake", wake);
        tag.putInt("of_year", lastOfYear);
        tag.putLong("world_day", worldDay);
        return tag;
    }

    private static WorldCalendar load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldCalendar c = new WorldCalendar();
        c.day = tag.getLong("day");
        c.wake = tag.getLong("wake");
        c.lastOfYear = tag.contains("of_year") ? tag.getInt("of_year") : -1;
        c.worldDay = tag.getLong("world_day");
        return c;
    }
}
