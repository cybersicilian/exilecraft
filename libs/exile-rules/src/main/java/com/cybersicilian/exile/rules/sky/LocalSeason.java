package com.cybersicilian.exile.rules.sky;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.calendar.Season;
import java.util.Optional;

/**
 * The season where you stand (docs/sky.md § Seasons, #1786). North of the equator a place has the calendar's season;
 * south of it the season is half a year on, as the sun is. Poleward of the tropics (the axial tilt's latitude) the
 * year swings through all of its months; inside them the swing fades to nothing at the equator, where it is midsummer
 * all year, so no seam runs along it. The calendar itself (months, feasts, dates) is one for the world.
 *
 * @param month        the calendar month whose weather this place has now (an index into the reckoning's months)
 * @param season       that month's season
 * @param dayOfYear    the day of the year whose weather this place has: in {@code month}, as far through it as the
 *                     calendar is through its own
 * @param hemisphereDay the day of this hemisphere's year, before the tropics' fading: the calendar's, or half a year on
 * @param swing        how much of the seasonal swing reaches here: 0 on the equator, 1 from the tropics to the poles
 */
public record LocalSeason(int month, Season season, double dayOfYear, double hemisphereDay, double swing) {

    // values() clones the array. This lookup runs for each seasonal grass and leaf tint.
    private static final Season[] SEASONS = Season.values();

    /** The season on the pack's calendar and sky at a day of the year (0 at its start) and a latitude in degrees. */
    public static LocalSeason at(double dayOfYear, double latitude) {
        return at(Reckonings.FALL, SkyCalibration.FALL, dayOfYear, latitude);
    }

    public static LocalSeason at(Reckoning r, SkyCalibration c, double dayOfYear, double latitude) {
        double year = r.yearDays();
        double day = SkyCalibration.floorMod(latitude < 0 ? dayOfYear + year / 2 : dayOfYear, year);
        double swing = swing(c, latitude);
        int months = r.months().size();
        int own = Math.min(months - 1, (int) (day / r.daysPerMonth()));
        int midsummer = (int) (c.summerSolstice() / r.daysPerMonth());
        int off = Math.floorMod(own - midsummer, months);
        if (off > months / 2) off -= months;
        // Whole months, so a place's season changes only when the calendar's month does.
        int month = Math.floorMod(midsummer + (int) Math.rint(off * swing), months);
        return new LocalSeason(month, SEASONS[month / r.monthsPerSeason()],
                month * r.daysPerMonth() + (day - own * r.daysPerMonth()), day, swing);
    }

    /**
     * The next turn of season at a place (#2236): the season it turns to, the calendar month whose weather brings it
     * there, and the days until it does. A place's season changes only when the calendar's month does, so this looks
     * at each month's start over the coming year. Empty where the season never turns (the deep tropics).
     */
    public record Turn(Season season, int month, double days) {
    }

    /** {@link #nextTurn(Reckoning, SkyCalibration, double, double)} on the pack's calendar and sky. */
    public static Optional<Turn> nextTurn(double dayOfYear, double latitude) {
        return nextTurn(Reckonings.FALL, SkyCalibration.FALL, dayOfYear, latitude);
    }

    public static Optional<Turn> nextTurn(Reckoning r, SkyCalibration c, double dayOfYear, double latitude) {
        Season now = at(r, c, dayOfYear, latitude).season();
        double perMonth = r.daysPerMonth();
        double monthStart = Math.floor(dayOfYear / perMonth) * perMonth;
        for (int k = 1; k <= r.months().size(); k++) {
            double day = monthStart + k * perMonth;
            LocalSeason then = at(r, c, day, latitude);
            if (then.season() != now) return Optional.of(new Turn(then.season(), then.month(), day - dayOfYear));
        }
        return Optional.empty();
    }

    /** How much of the seasonal swing reaches a latitude: from none on the equator to all of it at the tropics. */
    public static double swing(SkyCalibration c, double latitude) {
        return c.axialTilt() <= 0 ? 1 : Math.min(1, Math.abs(latitude) / c.axialTilt());
    }
}
