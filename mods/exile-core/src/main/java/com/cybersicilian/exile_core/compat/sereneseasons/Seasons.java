package com.cybersicilian.exile_core.compat.sereneseasons;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.weather.Wildfire;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.sky.LocalSky;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.config.SeasonsConfig;
import sereneseasons.init.ModConfig;
import sereneseasons.season.SeasonHooks;
import sereneseasons.season.SeasonTime;

/**
 * Serene Seasons' season where you stand (docs/sky.md § Seasons, #1786), for the weather rules: summer dries land for
 * wildfire twice as fast, winter half as fast; room climate's outdoor temperature (#436); and the calendar, whose
 * months are its sub-seasons (docs/calendar.md) and one for the world. Serene Seasons' own reads that know their place
 * go through {@link #subSeason} too ({@code mixin.compat.sereneseasons}). Loaded only when Serene Seasons is.
 */
public final class Seasons {
    private Seasons() {}

    /** Called from {@code ExileCompat} when Serene Seasons is loaded. */
    public static void init() {
        Wildfires.installSeasons(Seasons::at);
        RoomClimates.installOutdoor(Seasons::celsius);
        com.cybersicilian.exile_core.calendar.WorldCalendar.installSource(Seasons::dayOfYear);
        LocalSky.installDayOfYear(Seasons::yearClock);
        com.cybersicilian.exile_core.calendar.WorldCalendar.installSkip(Seasons::skip);   // the sim database's catch-up (#2364)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Seasons::onHarvest);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Seasons::onWildGrow);
        com.cybersicilian.exile_core.food.WildHarvest.installSeasons(Seasons::seasonTag);   // wild patches' harvest (#2390)
    }

    /**
     * Forage in season (#2361, docs/food-systems.md): a wild food plant (one in a season tag, not on farmland) fruits
     * only in its own season where it stands. Serene Seasons' "grow slowly" still lets farmed crops creep out of season;
     * a wild bush stops outright, so a winter bush bears nothing new. Year-round plants are never held.
     */
    static void onWildGrow(net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || e.getResult() == net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
        BlockState state = e.getState();
        if (state.is(YEAR_ROUND_CROPS) || !(state.is(SPRING_CROPS) || state.is(SUMMER_CROPS) || state.is(AUTUMN_CROPS)
                || state.is(WINTER_CROPS))) return;
        if (com.cybersicilian.exile_core.world.FieldWater.fieldAt(level, e.getPos(), state) != null) return;
        if (!state.is(seasonTag(level, e.getPos())))
            e.setResult(net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    /** The season tag of the season where {@code pos} stands. */
    static TagKey<Block> seasonTag(Level level, BlockPos pos) {
        return switch (season(level, pos, SeasonHelper.getSeasonState(level).getSeason())) {
            case SPRING -> SPRING_CROPS;
            case SUMMER -> SUMMER_CROPS;
            case AUTUMN -> AUTUMN_CROPS;
            case WINTER -> WINTER_CROPS;
        };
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
        BlockPos pos = e.getPos().immutable();
        if (!state.is(seasonTag(level, pos))) return;
        // RightClickHarvest also posts a break before its place check. Only a changed crop earns the hint.
        var server = player.server;
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
            if (!player.isRemoved() && level.getBlockState(pos) != state)
                ExileHints.fire(player, "exile_core:in_season", BuiltInRegistries.BLOCK.getKey(crop).toString());
        }));
    }

    private static TagKey<Block> crops(String season) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("sereneseasons", season + "_crops"));
    }

    static final TagKey<Block> SPRING_CROPS = crops("spring"), SUMMER_CROPS = crops("summer"), AUTUMN_CROPS = crops("autumn"),
            WINTER_CROPS = crops("winter"), YEAR_ROUND_CROPS = crops("year_round");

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
     * A jump of the overworld's day time by {@code ticks} (#2364, {@code WorldCalendar.skipped}): the season clock moves
     * as far at once, players online or not ({@code progress_season_while_offline = false} would otherwise drop the jump
     * on an empty server), and Serene Seasons is told the jump is taken, so its own tick doesn't add it again.
     */
    static void skip(net.minecraft.server.level.ServerLevel overworld, long ticks) {
        if (ticks <= 0 || !overworld.getGameRules().getBoolean(sereneseasons.api.SSGameRules.RULE_DOSEASONCYCLE)) return;
        var saved = sereneseasons.season.SeasonHandler.getSeasonSavedData(overworld);
        long cycle = Math.max(1, SeasonTime.ZERO.getCycleDuration());
        saved.seasonCycleTicks = (int) Math.floorMod(saved.seasonCycleTicks + ticks, cycle);
        saved.setDirty();
        sereneseasons.season.SeasonHandler.lastDayTimes.put(overworld, overworld.getDayTime());
        sereneseasons.season.SeasonHandler.sendSeasonUpdate(overworld);
    }

    /**
     * The season clock's day of the year with the fraction of the day, for the sun's place in the sky (docs/sky.md):
     * the overworld's clock on the server; on the client its own, which it runs on smoothly between syncs.
     */
    static double yearClock(Level level) {
        Level clock = level instanceof net.minecraft.server.level.ServerLevel sl ? sl.getServer().overworld() : level;
        var state = SeasonHelper.getSeasonState(clock);
        return state.getSeasonCycleTicks() / (double) Math.max(1, state.getCycleDuration()) * LocalSky.CALIBRATION.yearDays();
    }

    /** The sub-season at a place: its local month (the sub-seasons are the calendar's months), or the level's off the globe. */
    public static Season.SubSeason subSeason(Level level, double x, double z, Season.SubSeason levels) {
        return LocalSeasons.local(level) ? Season.SubSeason.VALUES[LocalSeasons.at(level, x, z).month()] : levels;
    }

    /** The season at a place, or the level's off the globe. */
    public static Season season(Level level, BlockPos pos, Season levels) {
        return LocalSeasons.local(level) ? subSeason(level, pos.getX(), pos.getZ(), null).getSeason() : levels;
    }

    /** The season cycle's ticks at a place, or the level's off the globe. */
    public static int cycleTicks(Level level, BlockPos pos, int levels) {
        return LocalSeasons.local(level) ? (int) (LocalSeasons.at(level, pos).dayOfYear() / LocalSky.CALIBRATION.yearDays()
                * SeasonTime.ZERO.getCycleDuration()) : levels;
    }

    /** The best melting of any sub-season, so Serene Seasons' melt loop runs whatever season the north has. */
    public static SeasonsConfig.SeasonProperties bestMelt() {
        SeasonsConfig.SeasonProperties best = ModConfig.seasons.getSeasonProperties(Season.SubSeason.MID_SUMMER);
        for (Season.SubSeason s : Season.SubSeason.VALUES) {
            SeasonsConfig.SeasonProperties p = ModConfig.seasons.getSeasonProperties(s);
            if (p.meltRolls() * p.meltChance() > best.meltRolls() * best.meltChance()) best = p;
        }
        return best;
    }

    /** One melt roll's chance in a chunk when {@link #bestMelt}'s rolls are made, so its own season's rate comes out. */
    public static float meltChance(Level level, ChunkPos chunk, float levels) {
        if (!LocalSeasons.local(level)) return levels;
        var here = ModConfig.seasons.getSeasonProperties(subSeason(level, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), null));
        return here.meltChance() / 100F * here.meltRolls() / Math.max(1, bestMelt().meltRolls());
    }

    static Wildfire.Season at(Level level, BlockPos pos) {
        return switch (season(level, pos, SeasonHelper.getSeasonState(level).getSeason())) {
            case SPRING -> Wildfire.Season.SPRING;
            case SUMMER -> Wildfire.Season.SUMMER;
            case AUTUMN -> Wildfire.Season.AUTUMN;
            case WINTER -> Wildfire.Season.WINTER;
        };
    }
}
