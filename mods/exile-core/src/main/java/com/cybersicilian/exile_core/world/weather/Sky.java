package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile.rules.weather.Storm;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Where it is raining and how the wind blows, for every system in the pack that cares (campfires, drying racks, salt
 * pans, pit kilns, room climate, wildfire, floods, whiteouts, forecasts). The pack's weather engine is Weather, Storms
 * &amp; Tornadoes, whose storms are local: vanilla's {@code level.isRaining()} says nothing about this spot, so ask
 * here instead. Without the engine (dev runs, tests) the vanilla source answers from vanilla's world-wide weather.
 * The engine's compat installs its own {@link Source}, as {@code compat/curios} installs the ammo store. A level with
 * weather of its own (the Welkin's thunderheads over the cloud sea, #1608) installs a source for that level alone,
 * which answers there in place of the engine.
 */
public final class Sky {
    /** One weather engine's answers. Everything here is server-side and cheap enough to ask every second. */
    public interface Source {
        /** Rain, snow or hail is falling on this column now (whatever the biome; {@link Sky} checks that). */
        boolean precipitating(Level level, BlockPos pos);

        /** The wind's push at {@code pos}: a horizontal vector, roughly blocks per tick; zero when still. */
        Vec3 wind(Level level, BlockPos pos);

        /**
         * The wind's speed at {@code pos} as a client may know it, for drawing only (flags): about 0.3 on a still day, 1
         * in a strong wind, more in a storm. Reckoned here from the rain and thunder every client is told of.
         */
        default double breeze(Level level, BlockPos pos) {
            return 0.35 + 0.35 * level.getRainLevel(1) + 0.5 * level.getThunderLevel(1);
        }

        /** The weather systems within {@code radius} blocks of {@code pos}, storms and whiteouts alike. */
        List<Storm> storms(Level level, BlockPos pos, double radius);

        /** Brings a thunderstorm over {@code pos} (a boss's summons); it lasts about five minutes unless renewed. */
        void summonThunder(ServerLevel level, BlockPos pos);

        /**
         * Brings plain rain over {@code pos}, or keeps it raining there (the Rainmaker brew, Rain Dance). {@code ticks}
         * is how long vanilla's world-wide rain goes on; a local front drifts and rains itself out instead.
         */
        void summonRain(ServerLevel level, BlockPos pos, int ticks);

        /** Clears the storms over {@code pos} (a boss fight's end). */
        void clearStorms(ServerLevel level, BlockPos pos);

        /**
         * Whether its weather is local, so clearing the storms over a spot leaves the rest of the world's alone. Vanilla's
         * is not: one storm covers the whole world, and clearing it clears the rain everywhere (#2167).
         */
        default boolean local() { return true; }

        /** What falls on {@code pos} now and what comes next, from the storms within {@link Sky#OUTLOOK_REACH}. */
        default Forecast.Outlook outlook(Level level, BlockPos pos) {
            return Forecast.outlook(storms(level, pos, OUTLOOK_REACH), pos.getX() + 0.5, pos.getZ() + 0.5);
        }
    }

    /** How far off a storm may be and still be read on its way. */
    public static final double OUTLOOK_REACH = 2048;

    private static Source source = VanillaSky.INSTANCE;
    private static final Map<ResourceKey<Level>, Source> LEVELS = new ConcurrentHashMap<>();

    private Sky() {}

    /** Called once by the weather engine's compat when it is loaded. */
    public static void install(Source s) { source = s; }

    /** A level's own weather (the Welkin's, #1608): it answers for that level in place of the engine. */
    public static void install(ResourceKey<Level> level, Source s) { LEVELS.put(level, s); }

    /** The source in use now (for tests and for compat that wraps it). */
    public static Source source() { return source; }

    /** The source that answers for {@code level}: its own if it has one, else the engine's. */
    public static Source source(Level level) {
        Source own = LEVELS.get(level.dimension());
        return own != null ? own : source;
    }

    /**
     * The weather is local: an engine (not vanilla's world-wide rain) decides where it rains, so vanilla's own rain
     * checks must ask here ({@code mixin/weather}: {@code Level.isRainingAt}, fire, the {@code weather_check} loot
     * condition). False with vanilla weather, so nothing changes without an engine.
     */
    public static boolean local() { return !(source instanceof VanillaSky); }

    /** {@link #local()} for one level: a level with weather of its own is local whatever the engine. */
    public static boolean local(Level level) { return LEVELS.containsKey(level.dimension()) || local(); }

    /** Set while a vanilla check is being answered here, so an engine that asks vanilla back gets vanilla's answer. */
    private static final ThreadLocal<Boolean> ANSWERING = ThreadLocal.withInitial(() -> false);

    /**
     * Vanilla's {@code Level.isRainingAt} asked of the sky: rain (not snow) falls on this block, open to the sky and
     * above every motion-blocking block. Null when vanilla should answer: no local engine, a client level, or a
     * re-entrant call.
     */
    public static Boolean vanillaRainingAt(Level level, BlockPos pos) {
        if (level.isClientSide() || ANSWERING.get()) return null;
        if (!local(level) && com.cybersicilian.exile_core.infinity.InfinityField.weather(level, pos) == null)
            return null;
        ANSWERING.set(true);
        try {
            // Every entity asks this each tick (Entity.isInRain), so the cheap storm test goes first and the zoomed
            // biome lookup runs once, last, only under a storm: getPrecipitationAt is NONE where hasPrecipitation is
            // false, so the one biome test covers precipitating()'s too.
            return precipitation(level, pos) && level.canSeeSky(pos)
                    && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() <= pos.getY()
                    && level.getBiome(pos).value().getPrecipitationAt(pos) == Biome.Precipitation.RAIN;
        } finally {
            ANSWERING.set(false);
        }
    }

    /**
     * Vanilla's {@code weather_check} loot condition asked at {@code pos} (Channeling, weather loot): wanted rain and
     * thunder against the storm over the spot. Null when vanilla should answer (as {@link #vanillaRainingAt}).
     */
    public static Boolean weatherCheck(Optional<Boolean> raining, Optional<Boolean> thundering, Level level, BlockPos pos) {
        if (!local(level) || level.isClientSide() || ANSWERING.get()) return null;
        ANSWERING.set(true);
        try {
            if (raining.isPresent() && raining.get() != precipitating(level, pos)) return false;
            return thundering.isEmpty() || thundering.get() == thunderingAt(level, pos);
        } finally {
            ANSWERING.set(false);
        }
    }

    /**
     * Vanilla's precipitation tick for one column, asked of the sky: the block on top (a cauldron) catches the rain or
     * snow of the storm overhead, as it would under vanilla rain. Nothing when the weather isn't local or vanilla's own
     * rain is on (vanilla has handled it). Snow cover is the engine's buildup, not added here (#510).
     */
    public static void catchPrecipitation(ServerLevel level, BlockPos column) {
        if (!local(level) || level.isRaining()) return;
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column), below = top.below();
        if (!precipitating(level, top)) return;
        Biome.Precipitation p = level.getBiome(top).value().getPrecipitationAt(below);
        if (p == Biome.Precipitation.NONE) return;
        BlockState state = level.getBlockState(below);
        state.getBlock().handlePrecipitation(state, level, below, p);
    }

    /**
     * Another mod's positionless {@code level.isRaining()} asked at {@code pos} (Immersive Weathering's rust, frost,
     * icicles, #650): the storm overhead under a local engine, whatever the biome (as vanilla's world-wide flag),
     * else vanilla's flag.
     */
    public static boolean rainingNear(Level level, BlockPos pos) {
        return source(level).precipitating(level, pos);
    }

    /** As {@link #rainingNear}, for {@code level.isThundering()}. */
    public static boolean thunderingNear(Level level, BlockPos pos) {
        return local(level) ? thunderingAt(level, pos) : level.isThundering();
    }

    /**
     * Rain or snow is falling on this column now, in a biome that has any. Roofs don't count: see {@link #wetFromSky}.
     * The storm test goes first: it is a short loop over the engine's storms, while the biome lookup is vanilla's zoomed
     * one (eight hashed cell distances), so clear skies cost no biome lookup at all.
     */
    public static boolean precipitating(Level level, BlockPos pos) {
        return precipitation(level, pos) && level.getBiome(pos).value().hasPrecipitation();
    }

    private static boolean precipitation(Level level, BlockPos pos) {
        Boolean controlled = com.cybersicilian.exile_core.infinity.InfinityField.weather(level, pos);
        return controlled != null ? controlled : source(level).precipitating(level, pos);
    }

    /** Rain or snow is falling on this very block: it is precipitating and nothing is overhead. */
    public static boolean wetFromSky(Level level, BlockPos pos) {
        return level.canSeeSky(pos.above()) && precipitating(level, pos);
    }

    /** How hard it blows at {@code pos}, for drawing: the one answer here that a client level gives too. */
    public static double breeze(Level level, BlockPos pos) { return source(level).breeze(level, pos); }

    /** The wind's push at {@code pos}. */
    public static Vec3 wind(Level level, BlockPos pos) {
        Vec3 controlled = com.cybersicilian.exile_core.infinity.InfinityField.wind(level, pos);
        return controlled != null ? controlled : source(level).wind(level, pos);
    }

    /** Weather systems within {@code radius} blocks of {@code pos}. */
    public static List<Storm> storms(Level level, BlockPos pos, double radius) { return source(level).storms(level, pos, radius); }

    /** A thunderstorm (or worse: hail, a funnel) is over {@code pos} now. */
    public static boolean thunderingAt(Level level, BlockPos pos) {
        for (Storm s : storms(level, pos, 256)) {
            if (s.kind().soaks() && s.covers(pos.getX() + 0.5, pos.getZ() + 0.5)) return true;
        }
        return false;
    }

    /** Brings a thunderstorm over {@code pos}. */
    public static void summonThunder(ServerLevel level, BlockPos pos) { source(level).summonThunder(level, pos); }

    /** Brings plain rain over {@code pos}, or keeps it raining there ({@link Source#summonRain}). */
    public static void summonRain(ServerLevel level, BlockPos pos, int ticks) { source(level).summonRain(level, pos, ticks); }

    /** The sky over {@code pos}: what falls now, what comes next and when. Every forecast in the pack reads this. */
    public static Forecast.Outlook outlook(Level level, BlockPos pos) { return source(level).outlook(level, pos); }

    /** Clears the storms over {@code pos}. */
    public static void clearStorms(ServerLevel level, BlockPos pos) { source(level).clearStorms(level, pos); }

    /** The thickest whiteout (sand or snow storm) over {@code pos}, or null. */
    public static Storm whiteoutAt(Level level, BlockPos pos) {
        Storm best = null;
        for (Storm s : storms(level, pos, 256)) {
            if (!s.kind().whiteout() || !s.covers(pos.getX() + 0.5, pos.getZ() + 0.5)) continue;
            if (best == null || s.intensity() > best.intensity()) best = s;
        }
        return best;
    }

    /** Heavy rain (a storm, not a shower) is falling on this column now. */
    public static boolean pouring(Level level, BlockPos pos) {
        if (!level.getBiome(pos).value().hasPrecipitation()) return false;
        for (Storm s : storms(level, pos, 256)) {
            if (s.soaking() && s.covers(pos.getX() + 0.5, pos.getZ() + 0.5)) return true;
        }
        return false;
    }
}
