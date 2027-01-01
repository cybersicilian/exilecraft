package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Wildfire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Wildfire ({@link Wildfire} has the rules): Core keeps, per world, when each 64-block area last saw rain, and turns a
 * lightning strike on tinder-dry land into a front that runs downwind lighting the canopy and the grass ahead of it.
 * Vanilla fire then burns what is lit. Fronts are not saved: after a restart the fires already lit burn on and the
 * front is gone. Rain is asked of {@link Sky}, wind too, so it works with the weather engine or without it.
 */
public final class Wildfires {
    /** Blocks on a side of one drought area. */
    public static final int CELL = 64;

    /** One running front. */
    static final class Front {
        private static long next = 1;
        final long id = next++;
        double x, z;
        int steps, starved, lit;

        Front(double x, double z) { this.x = x; this.z = z; }

        BlockPos at(int y) { return BlockPos.containing(x, y, z); }
    }

    private static final Map<ResourceKey<Level>, List<Front>> FRONTS = new HashMap<>();
    /** The season where a world stands; Serene Seasons' compat installs the real one. */
    private static BiFunction<Level, BlockPos, Wildfire.Season> seasons = (level, pos) -> Wildfire.Season.NONE;

    private Wildfires() {}

    public static void installSeasons(BiFunction<Level, BlockPos, Wildfire.Season> s) { seasons = s; }

    /** The season at a place (docs/sky.md § Seasons), from the seasons compat; {@code NONE} without one. */
    public static Wildfire.Season season(Level level, BlockPos pos) { return seasons.apply(level, pos); }

    static long cellKey(BlockPos pos) {
        return WeatherSaved.key(Math.floorDiv(pos.getX(), CELL), Math.floorDiv(pos.getZ(), CELL));
    }

    /** Records rain over the areas around each player; an area seen for the first time counts as just rained on. */
    static void sampleRain(ServerLevel level) {
        WeatherSaved data = WeatherSaved.get(level);
        long now = level.getGameTime();
        boolean dirty = false;
        for (ServerPlayer p : level.players()) {
            int pcx = Math.floorDiv(p.getBlockX(), CELL), pcz = Math.floorDiv(p.getBlockZ(), CELL);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    long key = WeatherSaved.key(pcx + dx, pcz + dz);
                    BlockPos centre = surface(level, (pcx + dx) * CELL + CELL / 2, (pcz + dz) * CELL + CELL / 2);
                    if (!data.lastRain.containsKey(key) || Sky.precipitating(level, centre)) {
                        data.lastRain.put(key, now);
                        dirty = true;
                    }
                }
            }
        }
        if (dirty) data.setDirty();
    }

    /** Ticks since it last rained on {@code pos}'s area, 0 for an area never watched. */
    public static long ticksSinceRain(ServerLevel level, BlockPos pos) {
        WeatherSaved data = WeatherSaved.get(level);
        long key = cellKey(pos);
        return data.lastRain.containsKey(key) ? level.getGameTime() - data.lastRain.get(key) : 0;
    }

    /** Whether the land at {@code pos} would burn if lightning struck it now. */
    public static boolean tinder(ServerLevel level, BlockPos pos) {
        Biome.ClimateSettings climate = level.getBiome(pos).value().getModifiedClimateSettings();
        return Wildfire.tinder(WeatherTable.rules().wildfire(), ticksSinceRain(level, pos), climate.temperature(),
                climate.downfall(), seasons.apply(level, pos));
    }

    /** Lightning struck {@code pos}: on tinder-dry land it starts a wildfire. True when one started. */
    public static boolean strike(ServerLevel level, BlockPos pos) {
        WeatherTable.Rules rules = WeatherTable.rules();
        if (!rules.wildfireOn() || !tinder(level, pos)) return false;
        List<Front> fronts = FRONTS.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        if (fronts.size() >= rules.wildfire().maxFronts()) return false;
        Front f = new Front(pos.getX() + 0.5, pos.getZ() + 0.5);
        fronts.add(f);
        step(level, f, rules.wildfire());
        WeatherEvents.fire(WeatherEvents.Kind.WILDFIRE_LIT, level, pos, 0, f.id);
        return true;
    }

    /** Fronts burning in a world now. */
    public static int fronts(ServerLevel level) { return FRONTS.getOrDefault(level.dimension(), List.of()).size(); }

    static void tick(ServerLevel level) {
        List<Front> fronts = FRONTS.get(level.dimension());
        if (fronts == null || fronts.isEmpty()) return;
        Wildfire.Config c = WeatherTable.rules().wildfire();
        if (level.getGameTime() % c.stepTicks() != 0) return;
        for (Iterator<Front> it = fronts.iterator(); it.hasNext(); ) {
            Front f = it.next();
            if (!step(level, f, c)) {
                it.remove();
                WeatherEvents.fire(WeatherEvents.Kind.WILDFIRE_OUT, level, surface(level, (int) f.x, (int) f.z), f.steps, f.id);
            } else if (f.lit > 0) {
                WeatherEvents.fire(WeatherEvents.Kind.WILDFIRE_BURNS, level, surface(level, (int) f.x, (int) f.z), f.steps, f.id);
            }
        }
    }

    /** One step of a front; false when it has gone out. */
    static boolean step(ServerLevel level, Front f, Wildfire.Config c) {
        BlockPos here = surface(level, (int) Math.floor(f.x), (int) Math.floor(f.z));
        if (!level.isLoaded(here) || Sky.precipitating(level, here) || ++f.steps > c.lifeSteps()) return false;
        Vec3 wind = Sky.wind(level, here);
        int lit = 0;
        for (int[] s : Wildfire.sparks(c, wind.x, wind.z, (java.util.random.RandomGenerator) level.random::nextLong)) {
            if (ignite(level, (int) Math.floor(f.x) + s[0], (int) Math.floor(f.z) + s[1])) lit++;
        }
        f.lit += lit;
        f.starved = lit == 0 ? f.starved + 1 : 0;
        double len = Math.hypot(wind.x, wind.z);
        if (len > 1e-6) {
            double d = Wildfire.drift(wind.x, wind.z);
            f.x += wind.x / len * d;
            f.z += wind.z / len * d;
        }
        return f.starved < c.starvedSteps();
    }

    /** Lights the top of the column at (x, z) if it is fuel: the air over a flammable top, or grass that burns. */
    static boolean ignite(ServerLevel level, int x, int z) {
        BlockPos top = surface(level, x, z).below();
        if (!level.isLoaded(top)) return false;
        BlockPos above = top.above();
        BlockState over = level.getBlockState(above);
        boolean fuel = over.isAir() ? level.getBlockState(top).isFlammable(level, top, Direction.UP)
                : over.canBeReplaced() && over.isFlammable(level, above, Direction.UP);
        if (!fuel) return false;
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            BlockState exposed=over.isAir()?level.getBlockState(top):over;
            var sample=com.cybersicilian.exile_core.matter.MaterialBlocks.of(exposed);
            if (sample.isPresent() && sample.get().dampFuel(
                    com.cybersicilian.exile_core.world.RoomClimates.outdoor(level,above).humidity(),
                    !exposed.getFluidState().isEmpty())) return false;
        }
        BlockState fire = BaseFireBlock.getState(level, above);
        if (!fire.canSurvive(level, above)) return false;
        return level.setBlock(above, fire, 11);
    }

    /** The first open block over the canopy or ground at (x, z). */
    static BlockPos surface(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
    }

    static void clear(ServerLevel level) { FRONTS.remove(level.dimension()); }
}
