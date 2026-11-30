package com.cybersicilian.exile_core.compat.sereneseasons;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.weather.Wildfire;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.weather.Wildfires;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.season.SeasonHooks;

/**
 * Serene Seasons' season, for the weather rules: summer dries land for wildfire twice as fast, winter half as fast;
 * and room climate's outdoor temperature (#436). Loaded only when Serene Seasons is.
 */
public final class Seasons {
    private Seasons() {}

    /** Called from {@code ExileCompat} when Serene Seasons is loaded. */
    public static void init() {
        Wildfires.installSeasons(Seasons::at);
        RoomClimates.installOutdoor(Seasons::celsius);
    }

    /**
     * The outdoor temperature with the season: Serene Seasons' own seasonal biome temperature at the spot, which
     * already carries vanilla's altitude cooling, so only the scale changes.
     */
    static double celsius(Level level, BlockPos pos) {
        return RoomClimate.celsiusOfBiome(SeasonHooks.getBiomeTemperature(level, level.getBiome(pos), pos));
    }

    static Wildfire.Season at(Level level) {
        Season s = SeasonHelper.getSeasonState(level).getSeason();
        return switch (s) {
            case SPRING -> Wildfire.Season.SPRING;
            case SUMMER -> Wildfire.Season.SUMMER;
            case AUTUMN -> Wildfire.Season.AUTUMN;
            case WINTER -> Wildfire.Season.WINTER;
        };
    }
}
