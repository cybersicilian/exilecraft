package com.cybersicilian.exile_core.compat.sereneseasons;

import com.cybersicilian.exile.rules.weather.Wildfire;
import com.cybersicilian.exile_core.world.weather.Wildfires;
import net.minecraft.world.level.Level;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;

/**
 * Serene Seasons' season, for the weather rules: summer dries land for wildfire twice as fast, winter half as fast.
 * Loaded only when Serene Seasons is.
 */
public final class Seasons {
    private Seasons() {}

    /** Called from {@code ExileCompat} when Serene Seasons is loaded. */
    public static void init() {
        Wildfires.installSeasons(Seasons::at);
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
