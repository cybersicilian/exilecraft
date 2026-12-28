package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.cue.Tell;
import java.util.Locale;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Reads the weather around a camp station for {@link CampRules}: open sky, daylight, rain or snow, open sides (wind),
 * a lit fire below, and the air's temperature and humidity: outdoors under open sky, else the station's room
 * ({@link RoomClimates#nearby}, #436), so a rack in a warm dry loft dries faster than one in a damp cellar. Rain comes from {@link Sky}, which asks the weather engine (its storms
 * are local, so vanilla's world-wide rain flag would be wrong here).
 */
public final class CampWeather {
    private CampWeather() {}

    /** The weather at {@code pos}; a fire counts when it is lit and within {@code fireDepth} blocks below. */
    public static CampRules.Weather at(Level level, BlockPos pos, int fireDepth) {
        return at(level, pos, fireDepth, null);
    }

    /** Use a freshly validated room reading for processes requiring enclosure. */
    public static CampRules.Weather at(Level level, BlockPos pos, int fireDepth, RoomClimate.Reading reading) {
        boolean sky = openSky(level, pos);
        boolean wet = Sky.precipitating(level, pos);
        int open = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).isAir()) open++;
        }
        RoomClimate.Reading air = reading != null ? reading : RoomClimates.nearby(level, pos, sky);
        return new CampRules.Weather(sky, LocalSky.dayAt(level, pos), wet, open, fireBelow(level, pos, fireDepth), air.tempC(),
                air.humidity());
    }

    /** Round humidity down so every dry reading shows less than 30%. */
    public static Tell.Figure airFigure(CampRules.Weather air) {
        return Tell.Figure.of("exile_core:slip_air", Items.WATER_BUCKET,
                String.format(Locale.ROOT, "%.1f °C  %d%%", air.tempC(), (int) Math.floor(100 * air.humidity())));
    }

    /** True when rain or snow is falling on this spot from an open sky. */
    public static boolean wetFromSky(Level level, BlockPos pos) {
        return openSky(level, pos) && Sky.precipitating(level, pos);
    }

    /**
     * True when nothing is overhead: the sky is in view and no motion-blocking block (a roof, thatch, shingles,
     * leaves) stands above, which is vanilla's own rain rule. Partial roof blocks such as Macaw's can let sky light
     * through, so sky light alone would count a fire under them as out in the rain (#168, #320).
     */
    public static boolean openSky(Level level, BlockPos pos) {
        BlockPos up = pos.above();
        return level.canSeeSky(up) && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, up).getY() <= up.getY();
    }

    /** A lit heat source (the alchemy heat tag: campfires, fire, lava, magma) within {@code depth} blocks below. */
    public static boolean fireBelow(Level level, BlockPos pos, int depth) {
        for (int i = 1; i <= depth; i++) {
            BlockState b = level.getBlockState(pos.below(i));
            if (b.is(AlchemistCauldronBlock.HEAT_SOURCES)) {
                return !b.hasProperty(BlockStateProperties.LIT) || b.getValue(BlockStateProperties.LIT);
            }
            if (!b.isAir()) return false;
        }
        return false;
    }

    /**
     * Extra progress ticks this tick for a station running at {@code rate} (1.0: as written), on top of the one tick
     * the station adds itself: -1 skips the tick, 0 keeps it, 1 or more adds ticks. Its mean is {@code rate - 1}.
     */
    public static int extraTicks(double rate, RandomSource random) {
        int whole = (int) Math.floor(rate);
        double frac = rate - whole;
        int ticks = whole + (random.nextDouble() < frac ? 1 : 0);
        return ticks - 1;
    }
}
