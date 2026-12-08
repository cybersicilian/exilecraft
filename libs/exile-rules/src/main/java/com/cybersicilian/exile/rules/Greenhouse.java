package com.cybersicilian.exile.rules;

import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Reading;
import com.cybersicilian.exile.rules.RoomClimate.Warmth;

/**
 * The formed greenhouse's climate (#2381), pure. Its verb is to hold a climate: the glass keeps the wind off and lets
 * the sun in, the stove holds a warm floor while it burns, and an open vent keeps a sunny house from overheating. A
 * reading is {@link RoomClimate}'s, so frost ({@link Reading#cropsGrow}) and spoilage read it the same way. The numbers
 * are drafts (rule: don't block on balance).
 */
public final class Greenhouse {
    /** °C the glass adds over the open air, sun aside. */
    static final double GLASS_C = 4.0;
    /** The floor a burning stove holds the house at, °C: the middle of the Warm band. */
    static final double STOVE_FLOOR_C = 18.0;
    /** What an open vent holds a sunny house under, °C: the top of the Warm band (never below the open air). */
    static final double VENT_CAP_C = 24.0;
    /** Burn ticks one unit of fuel energy gives a 3x3 bed (coal, 1600 units, keeps it three days). */
    public static final int TICKS_PER_UNIT = 45;
    /** Bed columns a stove's {@link #TICKS_PER_UNIT} is reckoned for: a 5x5 house's 3x3 bed. */
    static final int REF_BEDS = 9;
    /** The most burn time a stove holds, ticks: four days. */
    public static final long MAX_BURN_TICKS = 4 * 24000L;

    private Greenhouse() {}

    /** The climate the house holds now. {@code sun} is 0 (night) to 1 (full day). */
    public static Reading hold(Outdoor out, boolean stoveLit, boolean ventOpen, double sun) {
        double t = out.tempC() + GLASS_C + RoomClimate.SUN_C * Math.max(0, Math.min(1, sun));
        if (stoveLit) t = Math.max(t, STOVE_FLOOR_C);
        if (ventOpen) t = Math.min(t, Math.max(VENT_CAP_C, out.tempC()));
        double h = out.humidity() + (0.6 - out.humidity()) * 0.5;   // glass keeps the damp of the beds in
        return new Reading(t, Math.max(0, Math.min(1, h)));
    }

    /** Crops grow out of season where the house holds Warm: too cold is winter, too hot a summer that wilts. */
    public static boolean outOfSeason(Reading held) { return held.warmth() == Warmth.WARM; }

    /** Burn ticks one fuel's {@code energy} gives a stove warming {@code beds} bed columns: bigger houses burn faster. */
    public static long burnTicks(int energy, int beds) {
        return (long) energy * TICKS_PER_UNIT * REF_BEDS / Math.max(REF_BEDS, beds);
    }

    /**
     * How many pieces of a fuel worth {@code perFuel} burn ticks stoke a stove with {@code left} ticks of burn to full
     * (#2824): the stove's fuel load, so a hauler or a player brings it in one go. At least one while it has room.
     */
    public static int fuelToFill(long left, long perFuel) {
        long room = MAX_BURN_TICKS - Math.max(0, left);
        if (room <= 0) return 0;
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, (room + Math.max(1, perFuel) - 1) / Math.max(1, perFuel)));
    }

    /** Where the stove's burn ends after stoking: added to what is left, capped at {@link #MAX_BURN_TICKS} from now. */
    public static long stoke(long now, long burnsUntil, long ticks) {
        return Math.min(now + MAX_BURN_TICKS, Math.max(now, burnsUntil) + ticks);
    }
}
