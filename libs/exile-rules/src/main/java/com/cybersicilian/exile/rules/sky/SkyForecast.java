package com.cybersicilian.exile.rules.sky;

import java.util.Optional;

/**
 * A daylight overlap predicted from the same rotating sky and apparent discs
 * as the observer. Forecasts assume the calendar keeps advancing normally.
 * The current cover is measured separately, including the local horizon.
 */
public final class SkyForecast {
    private SkyForecast() {}

    public record Passage(long ticksAhead, double cover) {}

    /** Finds the strongest sampled daylight overlap in the coming synodic month.
     * Sample this once when writing a chart, never as a per-tick effect. */
    public static Optional<Passage> next(Sky.Moment now, double yearDay, double latitude, double longitude) {
        var c = now.calibration();
        if (c.synodicMonth() <= 0 || !Double.isFinite(c.synodicMonth())) return Optional.empty();
        int day = SkyCalibration.DAY_TICKS;
        long span = Math.round(c.synodicMonth() * day);
        if (span <= 0) return Optional.empty();
        long step = Math.max(1, Math.ceilDiv(span, 768L));
        double best = 0;
        long at = 0;
        for (long i = 1; i <= 768 && i <= span / step; i++) {
            long offset = i * step;
            double year = yearDay + (double) offset / day;
            var moment = Sky.at(c, now.dayTime() + offset, year);
            if (CelestialEvents.obscuredByOrbit(moment) <= best) continue;
            var view = Sky.view(moment, latitude, longitude);
            double cover = CelestialEvents.obscured(view.sun(), view.moon());
            if (cover > best) {
                best = cover;
                at = offset;
            }
        }
        return best <= 0 ? Optional.empty() : Optional.of(new Passage(at, best));
    }

    /** World compass degrees. Vertical sights do not have a bearing. */
    public static double compass(Dir ray) {
        if (Math.hypot(ray.x(), ray.z()) < 1.e-9) return Double.NaN;
        return (360. + Math.toDegrees(Math.atan2(ray.x(), -ray.z()))) % 360.;
    }
}
