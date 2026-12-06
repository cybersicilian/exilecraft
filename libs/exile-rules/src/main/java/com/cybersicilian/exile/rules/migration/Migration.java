package com.cybersicilian.exile.rules.migration;

import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile.rules.sky.SkyCalibration;

/**
 * Animals that arrive and leave with the season (docs/migrants.md, #1780). A migrant follows the warmth: in its
 * hemisphere's summer it stands round its summer latitude and in winter round its winter one, nearer the equator.
 * Seasons are the place's own ({@link LocalSeason}).
 */
public final class Migration {
    private Migration() {
    }

    /**
     * One migrant's year, in degrees from the equator in either hemisphere.
     *
     * @param summer the latitude the middle of the range reaches at midsummer
     * @param winter the latitude it falls back to at midwinter
     * @param spread degrees from the middle to where none are left; all of them are within half of it
     */
    public record Migrant(double summer, double winter, double spread) {
        public Migrant {
            if (!(summer >= 0 && summer <= 90 && winter >= 0 && winter <= 90)) throw new IllegalArgumentException("latitudes out of range");
            if (!(spread > 0)) throw new IllegalArgumentException("a migrant needs a spread");
        }

        /** The middle of its range on a day of its hemisphere's year. */
        public double middle(double hemisphereDay) {
            SkyCalibration c = SkyCalibration.FALL;
            double warmth = (1 + Math.cos(2 * Math.PI * (hemisphereDay - c.summerSolstice()) / c.yearDays())) / 2;
            return winter + (summer - winter) * warmth;
        }

        /** The share of its kind that is at a latitude now, 0 to 1. */
        public double presence(LocalSeason season, double latitude) {
            double off = Math.abs(Math.abs(latitude) - middle(season.hemisphereDay()));
            return Math.max(0, Math.min(1, 2 - 2 * off / spread));
        }
    }

    /**
     * The way flocks fly over a place along its meridian: toward the equator in its own autumn, back toward its pole
     * in its spring. 1 is northward, -1 southward, 0 when none pass. Close to the equator autumn and spring never come,
     * so none do.
     */
    public static int heading(LocalSeason season, double latitude) {
        int poleward = latitude < 0 ? -1 : 1;
        if (season.season() == Season.AUTUMN) return -poleward;
        return season.season() == Season.SPRING ? poleward : 0;
    }
}
