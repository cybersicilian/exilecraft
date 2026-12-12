package com.cybersicilian.exile.rules;

/**
 * Where water comes from, as rates the place sets (#475, docs/irrigation-and-water.md). Pure rule, no Minecraft.
 *
 * <p>Four ways to catch water, each strong where the others are weak: a cistern fills from rain ({@link #rainMb}),
 * a dew cairn from the night's chill ({@link #dewMb}), a well from the aquifer under a region ({@link #rechargeMb},
 * {@link #draw}), and the Spring House, a formed cistern, from ground water that never runs out
 * ({@link #springMbMinute}). The numbers are shown before a block is built, so every rate here is a plain function of the
 * place: its downfall, its temperature drop, what water lies near.
 */
public final class WaterCapture {
    private WaterCapture() {}

    /** mB a cistern gains per catchment block per minute of rain, at a downfall of 1. */
    public static final double RAIN_MB_PER_BLOCK_MINUTE = 4.0;
    /** Ticks in a minute. */
    public static final int MINUTE_TICKS = 1200;
    /** The most dew a cairn gathers a night, mB. */
    public static final int DEW_MAX_MB = 250;
    /** What a cairn gathers even where the air is bone dry and the night barely cools, mB. */
    public static final int DEW_FLOOR_MB = 20;
    /** What a dew cairn standing in cloud gathers a day, mB: a full tank, all day long, not only at dawn (the Welkin, #3393). */
    public static final int CLOUD_MB_DAY = 1000;
    /** Where the cloud layer lies: from its underside over the overworld up to the cloud sea's top in the Welkin. */
    public static final int CLOUD_FROM_Y = 256;
    public static final int CLOUD_TO_Y = 296;

    /**
     * Whether a block at height {@code y} stands in the cloud layer. The overworld holds the cloud from its underside up
     * (to its top at 320), the Welkin from its floor up to the sea's top, so a cairn on a flank just under or over the
     * crossing is in it on both sides.
     */
    public static boolean inCloud(boolean welkin, int y) {
        return welkin ? y <= CLOUD_TO_Y : y >= CLOUD_FROM_Y;
    }

    /** mB a cairn in cloud gathers over {@code ticks}: {@link #CLOUD_MB_DAY} spread evenly over the day. */
    public static double cloudMb(long ticks) {
        return CLOUD_MB_DAY * Math.max(0, ticks) / 24000.0;
    }

    /** A night's drop in temperature that gives a full dew, °C. */
    public static final double FULL_DROP_C = 15.0;
    /** A cairn, cistern or well tank holds this much, mB. */
    public static final int TANK_MB = 1000;
    /** An aquifer's capacity per region, mB. */
    public static final int AQUIFER_MB = 16000;
    /** Recharge a day at a downfall of 1, mB; the aquifer is full again in about a week of wet weather. */
    public static final double RECHARGE_MB_DAY = 3000.0;
    /** What a region always recharges, even in a desert, mB a day (deep water that never quite leaves). */
    public static final int RECHARGE_FLOOR_MB_DAY = 150;
    /** A river, oasis or swamp near the well multiplies recharge by this. */
    public static final double WET_NEIGHBOUR = 1.5;
    /** An open cistern loses this share of its water each hot day (a covered one loses none). */
    public static final double EVAPORATION_HOT_DAY = 0.05;

    /** Ground an open cistern's apron drains into it, in blocks (a 3 by 3 around it). */
    public static final int OPEN_CATCH = 9;

    /** The roof a cistern catches from: its room's floor area when it stands in a closed room, else {@link #OPEN_CATCH}. */
    public static int catchBlocks(boolean enclosed, int roomFloorArea) {
        return enclosed ? Math.max(1, roomFloorArea) : OPEN_CATCH;
    }

    /** A night's drop in temperature, °C: deserts swing hard, damp air holds its warmth. Humidity 0..1. */
    public static double nightDropC(double humidity) { return 4.0 + 20.0 * (1.0 - clamp01(humidity)); }

    /** mB a cistern gains over {@code rainTicks} of rain across {@code catchBlocks} of roof, at {@code downfall} (0..1). */
    public static double rainMb(int catchBlocks, double downfall, long rainTicks) {
        return RAIN_MB_PER_BLOCK_MINUTE * Math.max(0, catchBlocks) * clamp01(downfall) * Math.max(0, rainTicks) / MINUTE_TICKS;
    }

    /**
     * mB of dew one dawn: the night's temperature drop over {@link #FULL_DROP_C} times the air's humidity, scaled to
     * {@link #DEW_MAX_MB}, never under {@link #DEW_FLOOR_MB}. A desert's cold night and a swamp's damp one both give some.
     */
    public static int dewMb(double nightDropC, double humidity) {
        double drop = clamp01(nightDropC / FULL_DROP_C);
        double damp = 0.5 + 0.5 * clamp01(humidity); // dry air still dews on a cold night
        return (int) Math.max(DEW_FLOOR_MB, Math.round(DEW_MAX_MB * drop * damp));
    }

    /** mB a region's aquifer recharges a day: its downfall, more with water near, never under {@link #RECHARGE_FLOOR_MB_DAY}. */
    public static int rechargeMb(double downfall, boolean wetNeighbour) {
        double mb = RECHARGE_MB_DAY * clamp01(downfall) * (wetNeighbour ? WET_NEIGHBOUR : 1.0);
        return (int) Math.max(RECHARGE_FLOOR_MB_DAY, Math.round(mb));
    }

    /** An aquifer after a draw: what it still holds, and what it gave. It never goes under empty. */
    public record Draw(int heldMb, int givenMb) {}

    /** Takes up to {@code wantMb} from an aquifer holding {@code heldMb}. */
    public static Draw draw(int heldMb, int wantMb) {
        int held = Math.max(0, heldMb), given = Math.min(held, Math.max(0, wantMb));
        return new Draw(held - given, given);
    }

    /** An aquifer after a day's recharge, capped at {@link #AQUIFER_MB}. */
    public static int recharged(int heldMb, int rechargeMb) {
        return (int) Math.min(AQUIFER_MB, (long) Math.max(0, heldMb) + Math.max(0, rechargeMb));
    }

    /** The water table as a share of full, 0..1: a well pumped dry reads 0 until it recharges. */
    public static double tableLevel(int heldMb) { return clamp01((double) heldMb / AQUIFER_MB); }

    /** mB a cistern keeps after a day: an open one in a hot place loses {@link #EVAPORATION_HOT_DAY}. */
    public static int afterEvaporation(int storedMb, boolean covered, boolean hot) {
        return covered || !hot ? storedMb : (int) Math.floor(storedMb * (1.0 - EVAPORATION_HOT_DAY));
    }

    // ---- The Spring House (#475 step 5): GregTech's primitive water pump, as a roofed stone house over a cistern ----

    /** What a spring house seeps at a humidity of 1, mB a minute: ground water rising into its basin, never used up. */
    public static final double SPRING_MB_MINUTE = 300.0;
    /** What a spring house seeps even in a desert, mB a minute: a slow trickle, so the dew cairn stays the desert's tool. */
    public static final int SPRING_FLOOR_MB_MINUTE = 10;
    /** A river, lake or swamp near a spring house multiplies its seep by this (the well's {@link #WET_NEIGHBOUR}). */
    public static final double SPRING_WET = WET_NEIGHBOUR;
    /** Under freezing the basin skins over and its roof takes snow: only this share still seeps up under the ice. */
    public static final double SPRING_FROZEN = 0.25;
    /** A spring house's roof, in blocks: it catches rain as a roofed cistern does. */
    public static final int SPRING_ROOF = 9;
    /** A spring house's basin holds this much, mB. */
    public static final int SPRING_TANK_MB = 8000;

    /**
     * mB a minute a spring house gives at a place: the seep ({@link #SPRING_MB_MINUTE} times the outdoor humidity,
     * {@link #SPRING_WET} with water near, never under {@link #SPRING_FLOOR_MB_MINUTE}) plus, while it rains, what its
     * roof catches ({@link #rainMb} over {@link #SPRING_ROOF} blocks). Below 0 °C the seep falls to
     * {@link #SPRING_FROZEN} of itself and the roof catches nothing (it snows). Unlike a well it draws on no aquifer:
     * it is the pack's first endless water, slow and set by the place.
     */
    public static int springMbMinute(double humidity, boolean wetNeighbour, double tempC, boolean raining) {
        double seep = Math.max(SPRING_FLOOR_MB_MINUTE, SPRING_MB_MINUTE * clamp01(humidity) * (wetNeighbour ? SPRING_WET : 1.0));
        boolean frozen = tempC < 0.0;
        if (frozen) seep *= SPRING_FROZEN;
        double rain = raining && !frozen ? rainMb(SPRING_ROOF, humidity, MINUTE_TICKS) : 0.0;
        return (int) Math.round(seep + rain);
    }

    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }
}
