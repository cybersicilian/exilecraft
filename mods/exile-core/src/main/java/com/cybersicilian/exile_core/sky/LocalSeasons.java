package com.cybersicilian.exile_core.sky;

import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile.rules.world.Geo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The season where you stand (docs/sky.md § Seasons, #1786): {@link LocalSeason} at a place's latitude on the globe,
 * on the season clock. Works on both sides, on any thread, with or without Serene Seasons. Off the globe it is the
 * calendar's own season.
 */
public final class LocalSeasons {
    private LocalSeasons() {
    }

    public static LocalSeason at(Level level, BlockPos pos) {
        return at(level, pos.getX(), pos.getZ());
    }

    public static LocalSeason at(Level level, double x, double z) {
        return LocalSeason.at(LocalSky.dayOfYear(level), latitude(level, x, z));
    }

    /** Whether a level has latitudes at all: its seasons are local. */
    public static boolean local(Level level) {
        return LocalSky.frame(level) != null;
    }

    /** Degrees north (+) or south (-); off the globe, the north pole's, where the season is the calendar's. */
    public static double latitude(Level level, double x, double z) {
        Geo.Frame frame = LocalSky.frame(level);
        return frame == null ? 90 : Geo.at(frame, x, 0, z).latitude();
    }
}
