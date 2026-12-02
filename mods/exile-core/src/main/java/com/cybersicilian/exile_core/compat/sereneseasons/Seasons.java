package com.cybersicilian.exile_core.compat.sereneseasons;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.weather.Wildfire;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.weather.Wildfires;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.level.Level;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.season.SeasonHooks;

/**
 * Serene Seasons' season, for the weather rules: summer dries land for wildfire twice as fast, winter half as fast;
 * room climate's outdoor temperature (#436); and the calendar, whose months are its sub-seasons (docs/calendar.md).
 * Loaded only when Serene Seasons is.
 */
public final class Seasons {
    private Seasons() {}

    /** Called from {@code ExileCompat} when Serene Seasons is loaded. */
    public static void init() {
        Wildfires.installSeasons(Seasons::at);
        RoomClimates.installOutdoor(Seasons::celsius);
        com.cybersicilian.exile_core.calendar.WorldCalendar.installSource(Seasons::dayOfYear);
        com.cybersicilian.exile_core.sky.LocalSky.installDayOfYear(Seasons::yearClock);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Seasons::onHarvest);
    }

    /**
     * A ripe crop broken (by hand or Core's right-click harvest) in a season its tag names fires
     * {@code exile_core:in_season} with the crop's id (the progression's "In its season", #907). Year-round crops
     * don't count: they have no season to be in.
     */
    static void onHarvest(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer player) || !(e.getLevel() instanceof Level level)) return;
        BlockState state = e.getState();
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) return;
        TagKey<Block> tag = switch (SeasonHelper.getSeasonState(level).getSeason()) {
            case SPRING -> SPRING_CROPS;
            case SUMMER -> SUMMER_CROPS;
            case AUTUMN -> AUTUMN_CROPS;
            case WINTER -> WINTER_CROPS;
        };
        if (state.is(tag)) ExileHints.fire(player, "exile_core:in_season", BuiltInRegistries.BLOCK.getKey(crop).toString());
    }

    private static TagKey<Block> crops(String season) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("sereneseasons", season + "_crops"));
    }

    static final TagKey<Block> SPRING_CROPS = crops("spring"), SUMMER_CROPS = crops("summer"), AUTUMN_CROPS = crops("autumn"),
            WINTER_CROPS = crops("winter");

    /**
     * The outdoor temperature with the season: Serene Seasons' own seasonal biome temperature at the spot, which
     * already carries vanilla's altitude cooling, so only the scale changes.
     */
    static double celsius(Level level, BlockPos pos) {
        return RoomClimate.celsiusOfBiome(SeasonHooks.getBiomeTemperature(level, level.getBiome(pos), pos));
    }

    /** The season clock's day of the year: its sub-seasons are the calendar's months, so this is the calendar's day. */
    static int dayOfYear(Level level) {
        var state = SeasonHelper.getSeasonState(level);
        return state.getSeasonCycleTicks() / Math.max(1, state.getDayDuration());
    }

    /**
     * The season clock's day of the year with the fraction of the day, for the sun's place in the sky (docs/sky.md):
     * the overworld's clock on the server; on the client its own, which it runs on smoothly between syncs.
     */
    static double yearClock(Level level) {
        Level clock = level instanceof net.minecraft.server.level.ServerLevel sl ? sl.getServer().overworld() : level;
        var state = SeasonHelper.getSeasonState(clock);
        return state.getSeasonCycleTicks() / (double) Math.max(1, state.getDayDuration());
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
