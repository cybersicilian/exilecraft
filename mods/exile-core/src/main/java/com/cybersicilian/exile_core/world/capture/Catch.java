package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.WaterCapture;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;

/**
 * What a place gives a water-capture block (#475): the readings that feed {@link WaterCapture}'s pure rates, and the
 * rate line shown on placing, on Jade and on a bare-hand use. Server side.
 */
public final class Catch {
    static final int WET_REACH = 8;
    /** The Welkin, the cloud layer's upper side (Exile Wilderness; named here so Core needs no compile dependency). */
    static final ResourceKey<Level> WELKIN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "welkin"));
    private Catch() {}

    /** The biome's downfall at {@code pos}, 0..1. */
    public static double downfall(Level level, BlockPos pos) {
        return RoomClimates.outdoor(level, pos).humidity();
    }

    /** Whether a river, oasis or swamp lies within reach of {@code pos}: water in the box around it, off its own column. */
    public static boolean wetNeighbour(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-WET_REACH, -2, -WET_REACH), pos.offset(WET_REACH, 2, WET_REACH))) {
            if ((p.getX() != pos.getX() || p.getZ() != pos.getZ()) && level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** The roof a cistern at {@code pos} catches from, in blocks. */
    public static int catchBlocks(Level level, BlockPos pos) {
        RoomClimate.Effects fx = RoomClimates.effectsAt(level, pos);
        return WaterCapture.catchBlocks(fx.enclosed(), fx.floorArea());
    }

    /** The region's recharge, mB a day, as a well at {@code pos} sees it. */
    public static int recharge(Level level, BlockPos pos) {
        return WaterCapture.rechargeMb(downfall(level, pos), wetNeighbour(level, pos));
    }

    /**
     * Whether a cairn at {@code pos} stands in the cloud layer under open sky (#3393): then it drinks the cloud all day
     * ({@link WaterCapture#CLOUD_MB_DAY}) instead of waiting for dawn.
     */
    public static boolean inCloud(Level level, BlockPos pos) {
        boolean welkin = level.dimension() == WELKIN;
        if (!welkin && level.dimension() != Level.OVERWORLD) return false;
        return WaterCapture.inCloud(welkin, pos.getY()) && level.canSeeSky(pos.above());
    }

    /** The night's dew at {@code pos}, mB. */
    public static int dew(Level level, BlockPos pos) {
        double h = downfall(level, pos);
        return WaterCapture.dewMb(WaterCapture.nightDropC(h), h);
    }

    /** The rate of a block of {@code kind} at {@code pos}: a cistern's mB per minute of rain, the others' mB a day. */
    public static int rate(CaptureKind kind, Level level, BlockPos pos) {
        return switch (kind) {
            case CISTERN -> (int) Math.round(WaterCapture.rainMb(catchBlocks(level, pos), downfall(level, pos), WaterCapture.MINUTE_TICKS));
            case DEW_CAIRN -> inCloud(level, pos) ? WaterCapture.CLOUD_MB_DAY : dew(level, pos);
            case WELL -> recharge(level, pos);
        };
    }

    /** The rate as a line: "Rain: 14 mB per minute of rain", "Dew: 125 mB a day", "Aquifer: 600 mB a day". */
    public static Component rateLine(CaptureKind kind, int rate) {
        return switch (kind) {
            case CISTERN -> Component.translatableWithFallback("exile_core.water.rate.rain", "Rain: %s mB per minute of rain", rate);
            case DEW_CAIRN -> Component.translatableWithFallback("exile_core.water.rate.dew", "Dew: %s mB a day", rate);
            case WELL -> Component.translatableWithFallback("exile_core.water.rate.well", "Aquifer: recharges %s mB a day", rate);
        };
    }

    /** The day number, the clock the daily rules run on. */
    public static long today(Level level) { return level.getDayTime() / 24000L; }
}
