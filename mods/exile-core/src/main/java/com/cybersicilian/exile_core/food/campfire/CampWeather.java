package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Reads the weather around a camp station for {@link CampRules}: open sky, daylight, rain or snow, open sides (wind),
 * a lit fire below and the biome's temperature. Core has no climate model yet, so this reads the vanilla weather and
 * biome; when the climate lands, only this class changes.
 */
public final class CampWeather {
    private CampWeather() {}

    /** The weather at {@code pos}; a fire counts when it is lit and within {@code fireDepth} blocks below. */
    public static CampRules.Weather at(Level level, BlockPos pos, int fireDepth) {
        Biome biome = level.getBiome(pos).value();
        boolean sky = level.canSeeSky(pos.above());
        boolean wet = level.isRaining() && biome.hasPrecipitation();
        int open = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).isAir()) open++;
        }
        return new CampRules.Weather(sky, level.isDay(), wet, open, fireBelow(level, pos, fireDepth), biome.getBaseTemperature());
    }

    /** True when rain or snow is falling on this spot from an open sky. */
    public static boolean wetFromSky(Level level, BlockPos pos) {
        return level.isRaining() && level.canSeeSky(pos.above()) && level.getBiome(pos).value().hasPrecipitation();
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
