package com.cybersicilian.exile_core.sky;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile.rules.sky.SkyCalibration;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The sun where you stand (docs/sky.md): the overworld's day and night follow the sun over each place on the globe
 * ({@link Sky}), not one world clock. A level draws the overworld's sky when it has sky light and a turning day, its
 * sky effects are the overworld's (or a layer that shares them, {@link #shareOverworldSky}) and the globe has a frame
 * for it ({@link GeoFrames}); anywhere else every rule keeps vanilla's clock.
 *
 * <p>On the server the place is the one being ticked ({@link SkyContext}): undead burn, beds open, daylight sensors
 * and solar panels read, and phantoms come by the sun over them. Monster spawning reads it by position
 * ({@code getMaxLocalRawBrightness}). Sleep ends at the sleepers' own morning. On the client the place is the camera
 * ({@code client.ClientSky}). With no place set the level answers with the world clock, as vanilla does.
 */
public final class LocalSky {
    public static final SkyCalibration CALIBRATION = SkyCalibration.FALL;
    private static final Set<ResourceLocation> SKIES = new CopyOnWriteArraySet<>(Set.of(BuiltinDimensionTypes.OVERWORLD_EFFECTS));
    private static final double DAY = SkyCalibration.DAY_TICKS;

    /** The calendar's day of the year in a level, fractions within the day. Serene Seasons installs its clock. */
    private static volatile ToDoubleFunction<Level> dayOfYear = level -> {
        double d = level.getDayTime() / DAY;
        return d - Math.floor(d / CALIBRATION.yearDays()) * CALIBRATION.yearDays();
    };

    /** The camera's time of day on the client (installed by the client), or NaN to keep vanilla's. */
    private static volatile ToDoubleFunction<Level> client = level -> Double.NaN;
    /** The camera's whole sky on the client's render thread (installed by the client), or null. */
    private static volatile Supplier<Sky.@Nullable View> clientView = () -> null;
    /** The last sky worked out for a ticked place on the server: its level, day time and chunk. */
    private record Here(Level level, long dayTime, long chunk, Sky.View view) {
    }

    private static volatile @Nullable Here here;

    private LocalSky() {
    }

    /**
     * What a level keeps for its sky: the frame and the moment, and each chunk's time of day, for one day time. The
     * cache is its own lock: Async (#896) reads it from several ticking threads at once.
     */
    public interface Holder {
        Cache exile$sky();
    }

    public static final class Cache {
        long dayTime = Long.MIN_VALUE;
        int frames = -1;
        @Nullable Geo.Frame frame;
        @Nullable Sky.Moment moment;
        volatile double obscuration;
        final Long2DoubleOpenHashMap chunks = new Long2DoubleOpenHashMap();
        /** Each chunk's latitude and longitude on the globe: they hold for the frame, so they outlive the tick. */
        final Long2ObjectOpenHashMap<double[]> places = new Long2ObjectOpenHashMap<>();
        /** Time of day per chunk at the start of the current {@link #COARSE}-tick step, for the darkness checks. */
        long coarseStep = Long.MIN_VALUE;
        @Nullable Sky.Moment coarseMoment;
        final Long2DoubleOpenHashMap coarse = new Long2DoubleOpenHashMap();
        /** {@link #local}'s answer and the frames version it holds for; read without the lock. */
        volatile int localFrames = -1;
        volatile boolean local;

        public Cache() {
            chunks.defaultReturnValue(Double.NaN);
            coarse.defaultReturnValue(Double.NaN);
        }
    }

    /**
     * Ticks between the sun positions darkness is read from. The sun moves about 0.75 degrees a second and darkness is a
     * whole number from 0 to 11, so spawning, burning and brightness checks read it once a second per chunk, not every
     * tick (FPS pass, 4 Dec: the per-tick clear made every check redo the globe's trig).
     */
    static final int COARSE = 20;

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LocalSky::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(LocalSky::onPhantoms);
        SleepShare.init();
    }

    /** A dimension whose sky effects draw the overworld's sun, moon and stars over another layer (the Welkin). */
    public static void shareOverworldSky(ResourceLocation effects) {
        SKIES.add(effects);
    }

    /** Called from the Serene Seasons compat: the season clock's day of the year, continuous. */
    public static void installDayOfYear(ToDoubleFunction<Level> source) {
        dayOfYear = source;
    }

    /** Called from the client: the camera's time of day in a level (NaN for vanilla's), and its whole sky. */
    public static void installClient(ToDoubleFunction<Level> cameraTimeOfDay, Supplier<Sky.@Nullable View> cameraView) {
        client = cameraTimeOfDay;
        clientView = cameraView;
    }

    /**
     * The whole sky over the place being looked from: the ticked place on the server thread, the camera on the
     * client's render thread; null anywhere else, or where the sun is not local. What other mods' skies turn by.
     */
    public static Sky.@Nullable View here() {
        Level level = SkyContext.current();
        if (level == null) return clientView.get();
        Cache c = cache(level);
        if (c.frame == null) return null;
        long chunk = ChunkPos.asLong(SkyContext.x() >> 4, SkyContext.z() >> 4);
        Here last = here;
        if (last == null || last.level != level || last.dayTime != c.dayTime || last.chunk != chunk) {
            Geo.Position p = Geo.at(c.frame, (SkyContext.x() & ~15) + 8, 0, (SkyContext.z() & ~15) + 8);
            here = last = new Here(level, c.dayTime, chunk, Sky.view(c.moment, p.latitude(), p.longitude()));
        }
        return last.view;
    }

    /** Whether a level's sky is drawn over its type's sun and moon at all (whether or not the globe has its frame). */
    public static boolean drawsOverworldSky(Level level) {
        DimensionType type = level.dimensionType();
        return type.hasSkyLight() && !type.hasFixedTime() && SKIES.contains(type.effectsLocation());
    }

    /** The globe's frame for a level whose sun is local, or null when the level keeps the world clock. */
    public static @Nullable Geo.Frame frame(Level level) {
        if (!drawsOverworldSky(level)) return null;
        return level.isClientSide() ? GeoFrames.client(level.dimension().location()) : GeoFrames.server(level.dimension());
    }

    /** The calendar's day of the year in a level. */
    public static double dayOfYear(Level level) {
        return dayOfYear.applyAsDouble(level);
    }

    public static Sky.Moment moment(Level level, double dayTime) {
        return Sky.at(CALIBRATION, dayTime, dayOfYear(level));
    }

    /** The level's cache, brought up to its day time; its frame is null when the sun is not local here. */
    static Cache cache(Level level) {
        Cache c = ((Holder) level).exile$sky();
        long now = level.getDayTime();
        int frames = GeoFrames.version();
        synchronized (c) {
            if (c.dayTime != now || c.frames != frames) {
                if (c.frames != frames) {
                    c.places.clear();
                    c.coarseStep = Long.MIN_VALUE;
                }
                c.dayTime = now;
                c.frames = frames;
                c.frame = frame(level);
                c.moment = c.frame == null ? null : moment(level, now);
                c.obscuration = c.moment == null ? 0 :
                        com.cybersicilian.exile.rules.sky.CelestialEvents.obscuredByOrbit(c.moment);
                c.chunks.clear();
            }
        }
        return c;
    }

    /** Whether a server level's sun is local, so ticking there should set the place ({@link SkyContext}). */
    public static boolean local(Level level) {
        if (level.isClientSide()) return false;
        // asked on every entity and block entity tick: answered from the frames version, without the cache's lock
        Cache c = ((Holder) level).exile$sky();
        int frames = GeoFrames.version();
        if (c.localFrames != frames) {
            c.local = frame(level) != null;
            c.localFrames = frames;
        }
        return c.local;
    }

    /** A chunk's latitude and longitude, kept for the frame; call holding the cache's lock. */
    private static double[] place(Cache c, long key, int blockX, int blockZ) {
        double[] at = c.places.get(key);
        if (at == null) {
            Geo.Position p = Geo.at(c.frame, (blockX & ~15) + 8, 0, (blockZ & ~15) + 8);
            c.places.put(key, at = new double[]{p.latitude(), p.longitude()});
        }
        return at;
    }

    /** The vanilla time of day over a block column (the chunk's centre), or NaN when the sun is not local here. */
    public static double timeOfDayAt(Level level, int blockX, int blockZ) {
        Cache c = cache(level);
        if (c.frame == null) return Double.NaN;
        long key = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
        synchronized (c) {
            double t = c.chunks.get(key);
            if (Double.isNaN(t)) {
                double[] at = place(c, key, blockX, blockZ);
                t = Sky.timeOfDay(c.moment, at[0], at[1]);
                c.chunks.put(key, t);
            }
            return t;
        }
    }

    /** As {@link #timeOfDayAt}, read at the start of the current {@link #COARSE}-tick step. */
    static double coarseTimeOfDayAt(Level level, int blockX, int blockZ) {
        Cache c = cache(level);
        if (c.frame == null) return Double.NaN;
        long key = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
        synchronized (c) {
            long step = Math.floorDiv(c.dayTime, COARSE);
            if (c.coarseStep != step) {
                c.coarseStep = step;
                c.coarseMoment = moment(level, step * COARSE);
                c.coarse.clear();
            }
            double t = c.coarse.get(key);
            if (Double.isNaN(t)) {
                double[] at = place(c, key, blockX, blockZ);
                t = Sky.timeOfDay(c.coarseMoment, at[0], at[1]);
                c.coarse.put(key, t);
            }
            return t;
        }
    }

    /** Vanilla's sky darkness (0 to 11) over a block column, in the level's weather; -1 when not local. */
    public static int darkenAt(Level level, int blockX, int blockZ) {
        if (com.cybersicilian.exile_core.infinity.InfinityField.contains(level,
                new BlockPos(blockX, level.getSeaLevel(), blockZ), "daylight")) return 0;
        double t = coarseTimeOfDayAt(level, blockX, blockZ);
        if (Double.isNaN(t)) return -1;
        double altitude = Math.cos(t * Math.PI * 2);
        int base = Sky.skyDarken(altitude, level.getRainLevel(1.0F), level.getThunderLevel(1.0F));
        if (altitude <= 0) return base;
        return base + (int)Math.round(((Holder)level).exile$sky().obscuration * (11-base) * altitude);
    }

    /** A sky frame as a JOML quaternion, for renderers and other mods' skies. */
    public static org.joml.Quaternionf quaternion(com.cybersicilian.exile.rules.sky.Rotation r) {
        double[] q = r.quaternion();
        return new org.joml.Quaternionf((float) q[0], (float) q[1], (float) q[2], (float) q[3]);
    }

    /**
     * The sky over the place being looked from, if a caller's time of day is this place's (other mods' skies take a
     * time of day and turn vanilla's way; a different time is a question about another moment, left to them).
     */
    public static Sky.@Nullable View hereAt(float timeOfDay) {
        Sky.View v = here();
        return v != null && Math.abs((float) v.timeOfDay() - timeOfDay) < 1e-4F ? v : null;
    }

    // ---- what the Level mixin answers ----

    /** {@code Level.getTimeOfDay}: the camera's on the client's render thread, the ticked place's on the server. */
    public static float timeOfDay(Level level, float vanilla) {
        if (level.isClientSide()) {
            double t = client.applyAsDouble(level);
            return Double.isNaN(t) ? vanilla : (float) t;
        }
        if (!SkyContext.in(level)) return vanilla;
        double t = timeOfDayAt(level, SkyContext.x(), SkyContext.z());
        return Double.isNaN(t) ? vanilla : (float) t;
    }

    /** {@code Level.getSkyDarken()} on the server, for the ticked place. */
    public static int skyDarken(Level level, int vanilla) {
        if (level.isClientSide() || !SkyContext.in(level)) return vanilla;
        int d = darkenAt(level, SkyContext.x(), SkyContext.z());
        return d < 0 ? vanilla : d;
    }

    /** {@code Level.isDay()} on the server, for the ticked place. */
    public static boolean isDay(Level level, boolean vanilla) {
        if (level.isClientSide() || !SkyContext.in(level)) return vanilla;
        int d = darkenAt(level, SkyContext.x(), SkyContext.z());
        return d < 0 ? vanilla : Sky.isDay(d);
    }

    /** The darkness {@code getMaxLocalRawBrightness(pos)} reads: the sun over that block, on the server thread. */
    public static int darkenFor(Level level, BlockPos pos, int vanilla) {
        if (!(level instanceof ServerLevel sl) || !sl.getServer().isSameThread()) return vanilla;
        int d = darkenAt(level, pos.getX(), pos.getZ());
        return d < 0 ? vanilla : d;
    }

    // ---- night on demand ----

    /** Night over this block: its own sun's darkness under a local sky, else vanilla's world-wide day. */
    public static boolean nightAt(ServerLevel level, BlockPos pos) {
        int darken = darkenAt(level, pos.getX(), pos.getZ());
        return darken < 0 ? !level.isDay() : !Sky.isDay(darken);
    }

    /**
     * Vanilla's {@code isDay()} over this block, asked from anywhere (#1689): its own sun under a local sky, else the
     * level's answer. Outside a tick the level alone answers with the world clock (the prime meridian's sun), so
     * events, interactions, random ticks and scheduled jobs ask here. On the client the level's answer is the camera's.
     */
    public static boolean dayAt(Level level, BlockPos pos) {
        int darken = level.isClientSide() ? -1 : darkenAt(level, pos.getX(), pos.getZ());
        return darken < 0 ? level.isDay() : Sky.isDay(darken);
    }

    /** Vanilla's {@code isNight()} over this block, as {@link #dayAt}: never night where time stands still. */
    public static boolean isNightAt(Level level, BlockPos pos) {
        return !level.dimensionType().hasFixedTime() && !dayAt(level, pos);
    }

    /**
     * Ticks from now until dusk over this block ({@link Sky#ticksToDusk}): 0 when it is night there already, -1 where
     * no dusk comes within a day. Where the sun is not local, by the world clock (vanilla's beds open at 12,542).
     */
    public static long ticksToDuskAt(Level level, BlockPos pos) {
        if (level.dimensionType().hasFixedTime()) return -1;
        Geo.Frame frame = level.isClientSide() || !local(level) ? null : frame(level);
        if (frame == null) {
            long tick = Math.floorMod(level.getDayTime(), (long) DAY);
            return tick >= 12542 && tick < 23460 ? 0 : Math.floorMod(12542 - tick, (long) DAY);
        }
        Geo.Position g = Geo.at(frame, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return Sky.ticksToDusk(CALIBRATION, level.getDayTime(), dayOfYear(level), g.latitude(), g.longitude(), (long) DAY);
    }

    /** Vanilla's {@code getTimeOfDay} (0 noon, 0.5 midnight) over this block, as {@link #dayAt}. */
    public static float timeOfDayOver(Level level, BlockPos pos) {
        double t = level.isClientSide() ? Double.NaN : timeOfDayAt(level, pos.getX(), pos.getZ());
        return Double.isNaN(t) ? level.getTimeOfDay(1.0F) : (float) t;
    }

    /**
     * The tick within the day (0 sunrise, 6,000 noon, 18,000 midnight) over this block: the local sun's, in vanilla's
     * hours, where the sun is local; else the world clock's {@code getDayTime() % 24000}. For rules kept in hours.
     */
    public static long tickOfDayAt(Level level, BlockPos pos) {
        double t = level.isClientSide() ? Double.NaN : timeOfDayAt(level, pos.getX(), pos.getZ());
        return Double.isNaN(t) ? Math.floorMod(level.getDayTime(), (long) DAY) : Sky.vanillaTickOfDay(t);
    }

    /** Mean solar time for rules keyed to local midnight, as distinct from the sun's height. */
    public static long solarTickOfDayAt(Level level, BlockPos pos) {
        if (!local(level)) return Math.floorMod(level.getDayTime(), (long) DAY);
        Cache c = cache(level);
        synchronized (c) {
            double[] at = place(c, ChunkPos.asLong(pos), pos.getX(), pos.getZ());
            return Sky.solarTickOfDay(c.moment, at[0], at[1]);
        }
    }

    /**
     * The local day this block is in: the world's day count, turning at the local sunrise ({@link #tickOfDayAt} 0)
     * rather than the world clock's, so a once-a-morning rule fires once a local day wherever it stands.
     */
    public static long localDayAt(Level level, BlockPos pos) {
        return Math.floorDiv(level.getDayTime() - tickOfDayAt(level, pos) + (long) DAY / 2, (long) DAY);
    }

    /**
     * Runs the world clock on to the deepest night over {@code pos} (its own sun under a local sky, else vanilla's
     * midnight). False, and the clock untouched, where no night comes within a day (a polar summer). The clock only
     * goes forward, as sleep moves it, so the year turns with it. For operators calling a night boss (#2695).
     */
    public static boolean bringNight(ServerLevel level, BlockPos pos) {
        long now = level.getDayTime();
        if (!local(level)) {
            level.setDayTime(now + Math.floorMod(18000L - now, 24000L));
            return true;
        }
        Geo.Position g = Geo.at(cache(level).frame, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        long wait = Sky.ticksToMidnight(CALIBRATION, now, dayOfYear(level), g.latitude(), g.longitude(), (long) DAY);
        if (wait < 0) return false;
        level.setDayTime(now + wait);
        return true;
    }

    /** Wait for the next local waking sun. In a polar night we wait a full day, as for sleep. */
    public static long ticksToMorningAt(ServerLevel level, BlockPos pos) {
        Geo.Frame frame = local(level) ? frame(level) : null;
        if (frame == null) return (long) DAY - Math.floorMod(level.getDayTime(), (long) DAY);
        Geo.Position g = Geo.at(frame, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        long wait = Sky.ticksToMorning(CALIBRATION, level.getDayTime(), dayOfYear(level),
                g.latitude(), g.longitude(), (long) DAY);
        return wait < 0 ? (long) DAY : wait;
    }

    // ---- sleep and phantoms ----

    /**
     * Everyone asleep wakes in their own morning: the world clock runs on until the last sleeper's sun is up
     * ({@link Sky#ticksToMorning}), at most a day; a sleeper in a polar night sleeps one day round.
     */
    static void onSleepFinished(SleepFinishedTimeEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !local(level)) return;
        long now = level.getDayTime();
        long wait = -1;
        for (ServerPlayer p : level.players()) {
            if (!p.isSleeping()) continue;
            BlockPos at = p.getSleepingPos().orElse(p.blockPosition());
            wait = Math.max(wait, ticksToMorningAt(level, at));
        }
        if (wait > 0) e.setTimeAddition(now + wait);
    }

    /** Phantoms come only where the sun is down far enough over the player (vanilla's darkness 5). */
    static void onPhantoms(PlayerSpawnPhantomsEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level) || e.getResult() == PlayerSpawnPhantomsEvent.Result.ALLOW) return;
        BlockPos at = e.getEntity().blockPosition();
        int d = darkenAt(level, at.getX(), at.getZ());
        if (d >= 0 && d < 5) e.setResult(PlayerSpawnPhantomsEvent.Result.DENY);
    }
}
