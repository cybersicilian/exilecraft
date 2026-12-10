package com.cybersicilian.exile.rules.wild;

import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile.rules.weather.Storm;
import java.util.Collection;

/**
 * When wild creatures sing (#1777, #1778, #1779): birds at the local dawn, crickets on warm nights at a rate their
 * temperature sets, cicadas in the heat of the day, frogs while a storm is on its way. Times of day are Minecraft's
 * celestial angle at the place (0 noon, 0.25 dusk, 0.5 midnight, 0.75 sunrise), as {@code LocalSky} gives it.
 */
public final class WildVoices {
    /** The dawn chorus: it starts before the sun, is fullest just after it, and dies away through the morning. */
    static final double DAWN_FROM = 0.70, DAWN_PEAK = 0.76, DAWN_TO = 0.84;
    static final double NIGHT_FROM = 0.28, NIGHT_TO = 0.72;
    /** Below this a cricket is too cold to chirp, above {@link #CRICKET_HOT} too hot, °C. */
    public static final double CRICKET_COLD = 8.0, CRICKET_HOT = 38.0;
    /** Cicadas need the heat of the day, °C. */
    public static final double CICADA_WARM = 20.0;
    private static final double TICKS_PER_MINUTE = 1200.0;

    private WildVoices() {}

    /** How full the dawn chorus is, 0 (silent) to 1. */
    public static double dawn(double timeOfDay) {
        if (timeOfDay <= DAWN_FROM || timeOfDay >= DAWN_TO) return 0;
        return timeOfDay < DAWN_PEAK ? (timeOfDay - DAWN_FROM) / (DAWN_PEAK - DAWN_FROM)
                : (DAWN_TO - timeOfDay) / (DAWN_TO - DAWN_PEAK);
    }

    public static boolean night(double timeOfDay) {
        return timeOfDay > NIGHT_FROM && timeOfDay < NIGHT_TO;
    }

    public static boolean day(double timeOfDay) {
        return timeOfDay < 0.22 || timeOfDay > 0.80;
    }

    /** A cricket's chirps a minute at {@code celsius} (Dolbear's law, 1897), 0 when it is too cold or too hot to chirp. */
    public static double cricketChirpsPerMinute(double celsius) {
        if (celsius < CRICKET_COLD || celsius > CRICKET_HOT) return 0;
        return 7.0 * celsius - 30.0;
    }

    /** Ticks from one chirp to the next at {@code celsius}, or 0 for silence. */
    public static int cricketInterval(double celsius) {
        double n = cricketChirpsPerMinute(celsius);
        return n <= 0 ? 0 : Math.max(1, (int) Math.round(TICKS_PER_MINUTE / n));
    }

    /** Whether cicadas sing: by day, in the heat. */
    public static boolean cicadas(double timeOfDay, double celsius) {
        return day(timeOfDay) && celsius >= CICADA_WARM;
    }

    /** Whether frogs at (x, z) call: one of the sky's storms will reach them within {@code horizon} ticks. */
    public static boolean frogsCall(Collection<Storm> storms, double x, double z, long horizon) {
        return Forecast.next(storms, x, z, horizon).isPresent();
    }
}
