package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * A town's own clock (#2758, docs/cavern-towns.md § Living below): what its townsfolk's day ({@link DayPlan},
 * {@link FolkDay}), its shop hours, its workers' goal hours and the raid clock read instead of the level's. A town may
 * have a time of day of its own, given by a {@link Source} a content mod installs (Exile Command's cavern towns: the
 * surface sun over them, since the Undergarden's sky is fixed at 18000); a town no source speaks for keeps the sun
 * over its centre where Exile Core's sky is local ({@link LocalSky#timeOfDayAt}, docs/sky.md, #2781), so a town far
 * east of the prime meridian opens shop and goes to bed by its own sun, and else the world clock. Only the time within
 * the day is the town's: days are still counted on the world clock ({@code getDayTime() / 24000}), so pay, stock and
 * the daily step are not moved.
 */
public final class TownClock {
    /** One source of towns' times of day; the first installed that answers a town wins. */
    @FunctionalInterface
    public interface Source {
        /** The town's time of day as vanilla reads it (0 noon, 0.5 midnight), or NaN to leave the town to the next source. */
        double timeOfDay(ServerLevel level, SettlementData.Town town);
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    /**
     * Whether a duty on the clock calls someone out of bed now: a content mod's answer (Exile Command's lamplighter,
     * whose lamps are due at the town's sunrise and sunset). While it holds, {@link FolkDay} wakes them and does not put
     * them to bed, so their work goal can run. Default: nobody.
     */
    public static volatile BiPredicate<ServerLevel, TownspersonEntity> CALLED_OUT = (level, person) -> false;

    private TownClock() {
    }

    public static void install(Source source) {
        SOURCES.add(source);
    }

    /** Takes a source out again (a GameTest's own). */
    public static void remove(Source source) {
        SOURCES.remove(source);
    }

    /**
     * A source that keeps {@code town} on its level's world clock, ahead of the local sun: a GameTest's own, so it can
     * set the town's hours with {@code setDayTime}. {@link #install} it, and {@link #remove} it when done.
     */
    public static Source worldClock(SettlementData.Town town) {
        return (level, t) -> t == town ? level.dimensionType().timeOfDay(level.getDayTime()) : Double.NaN;
    }

    /**
     * The town's own time of day: the first source's that answers, else the local sun over its centre; NaN when it
     * keeps the world clock (no town, no source answers and the sun is not local in its level).
     */
    public static double own(ServerLevel level, @Nullable SettlementData.Town town) {
        if (town == null) return Double.NaN;
        for (Source s : SOURCES) {
            double t = s.timeOfDay(level, town);
            if (!Double.isNaN(t)) return t;
        }
        return localSun(level, town);
    }

    /** The sun over the town's centre in its own level (#2781), NaN where that level's sun is not local. */
    public static double localSun(ServerLevel level, SettlementData.Town town) {
        ServerLevel at = level.dimension().location().toString().equals(town.dimension) ? level : levelOf(level, town.dimension);
        return at == null ? Double.NaN : LocalSky.timeOfDayAt(at, town.center.getX(), town.center.getZ());
    }

    private static @Nullable ServerLevel levelOf(ServerLevel any, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : any.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /**
     * The day time the town lives by: the level's, or the world's day count with the town's own time within it
     * ({@link DayPlan#dayTicks}). Read in place of {@code level.getDayTime()} by anything keeping a town's hours.
     */
    public static long dayTime(ServerLevel level, @Nullable SettlementData.Town town) {
        long world = level.getDayTime();
        double t = own(level, town);
        return Double.isNaN(t) ? world : Math.floorDiv(world, 24000L) * 24000L + DayPlan.dayTicks(t);
    }

    /** {@link #dayTime} for the town whose ground {@code at} is on, else the level's. */
    public static long dayTime(ServerLevel level, BlockPos at) {
        return dayTime(level, SettlementData.get(level.getServer()).townAt(level, at).orElse(null));
    }

    /** The town's time of day as a tick within the day (0 sunrise, 12,000 dusk), for goal hours. */
    public static int tickOfDay(ServerLevel level, BlockPos at) {
        return (int) Math.floorMod(dayTime(level, at), 24000L);
    }

    /** Whether it is night in the town: by its own time when it has one, else the overworld's, as the raid clock read it. */
    public static boolean night(ServerLevel level, @Nullable SettlementData.Town town) {
        double t = own(level, town);
        return Double.isNaN(t) ? level.getServer().overworld().isNight() : DayPlan.dark(t);
    }
}
