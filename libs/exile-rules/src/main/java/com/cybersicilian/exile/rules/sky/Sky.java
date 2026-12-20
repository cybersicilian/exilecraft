package com.cybersicilian.exile.rules.sky;

/**
 * The sky over a place on the globe (docs/sky.md): where the sun, the moon and the stars stand for an observer at a
 * latitude and longitude, at a moment of the world's clocks. Pure, so the server, the client and tests agree.
 *
 * <p><b>The planet</b> spins about the axis through the Foundry (90° N) and the Rising (90° S), once every
 * {@link SkyCalibration#DAY_TICKS} ticks, tilted {@link SkyCalibration#axialTilt} to its orbit; the sun goes round the
 * ecliptic once a calendar year and the moon round its phases every {@link SkyCalibration#synodicMonth} days.
 *
 * <p><b>Calibration.</b> A place's local time is the world clock shifted by its longitude (a day per 360°), and the
 * sun's hour angle there follows vanilla's time-of-day curve at that local time, which lingers round noon so days run
 * long. So at an equinox every place on the equator has vanilla's day exactly, at its own local time, and on the
 * prime meridian (due south of the Foundry) the world clock is the local time: the sun, the light and every darkness
 * rule there are vanilla's, tick for tick. The curve fades to a steady turn toward the sky's poles ({@link #hourAngle}).
 *
 * <p><b>More day than night.</b> The sky's pole is turned off the Foundry, more the nearer a place is to it
 * ({@link #place}), so the Foundry has a day of its own on the prime meridian's clock; the sun shows part of its
 * seasonal climb and leans toward each place ({@link #declination}), so no place's nights outlast its days. On the
 * equator none of it applies.
 *
 * <p><b>The sky frame</b> ({@link View#sky}) is the one every renderer turns by. It is vanilla's (and CelesTech's)
 * celestial frame: the sun sits on its +y axis, a body at right ascension {@code ra} and declination {@code dec} sits
 * at {@code (sin dec, cos dec cos ra, cos dec sin ra)}, and at the calibration point it is exactly vanilla's
 * {@code rotY(-90°) rotX(timeOfDay * 360°)}. Its pole (+x) is the ecliptic's south pole and its right ascension runs
 * along the ecliptic away from the sun, so the planets CelesTech places by elongation lie on the ecliptic. The
 * frame turns with the sun through the year, so the stars keep their place against the sun from season to season.
 */
public final class Sky {
    static final double TAU = Math.PI * 2;
    static final double DAY = SkyCalibration.DAY_TICKS;

    private Sky() {
    }

    /**
     * Vanilla's time of day ({@code DimensionType.timeOfDay}): 0 with the sun at its highest, 0.25 at sunset, 0.5 at
     * its lowest, 0.75 at sunrise. Its curve lingers round noon, so vanilla's days run longer than its nights.
     */
    public static double vanillaTimeOfDay(double dayTime) {
        double d = frac(dayTime / DAY - 0.25);
        double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
        return (d * 2.0 + e) / 3.0;
    }

    /**
     * The tick within the day (0 sunrise, 6,000 noon, 18,000 midnight) at which vanilla's clock shows this time of day:
     * {@link #vanillaTimeOfDay} inverted by bisection. What a rule kept in vanilla's hours reads at a local sun.
     */
    public static long vanillaTickOfDay(double timeOfDay) {
        double t = frac(timeOfDay), lo = 0, hi = 1;
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            if ((mid * 2 + 0.5 - Math.cos(mid * Math.PI) / 2) / 3 < t) lo = mid;
            else hi = mid;
        }
        return Math.floorMod(Math.round(((lo + hi) / 2 + 0.25) * DAY), (long) DAY);
    }

    /** Vanilla's moon phase for a day time: 0 full, 4 new, one a day. */
    public static int vanillaMoonPhase(long dayTime) {
        return (int) Math.floorMod(Math.floorDiv(dayTime, (long) DAY), (long) SkyCalibration.MOON_PHASES);
    }

    /**
     * The world's clocks at an instant: {@code dayTime} is the overworld's day time (ticks, never wrapped) and
     * {@code dayOfYear} the calendar's day of the year (0 at the start of its first day, fractions within a day).
     * Angles are radians.
     */
    public record Moment(double dayTime, double sunLongitude, double sunRightAscension, double sunDeclination,
                         double obliquity, double moonElongation, double moonLatitude, SkyCalibration calibration) {
    }

    public static Moment at(SkyCalibration c, double dayTime, double dayOfYear) {
        double eps = Math.toRadians(c.axialTilt());
        double ls = TAU * (dayOfYear - c.springEquinox()) / c.yearDays();
        double ra = Math.atan2(Math.sin(ls) * Math.cos(eps), Math.cos(ls));
        double dec = Math.asin(Math.sin(ls) * Math.sin(eps));
        // Full at the prime meridian's midnight of each phase-0 day, as vanilla draws it; 45° on a day.
        double elongation = Math.PI + TAU * (dayTime / DAY - 0.75) / c.synodicMonth();
        double beta = Math.asin(Math.sin(Math.toRadians(c.moonInclination()))
                * Math.sin(ls + elongation - Math.toRadians(c.moonNode())));
        return new Moment(dayTime, ls, ra, dec, eps, elongation, beta, c);
    }

    /**
     * The sky as one observer sees it, in world axes.
     *
     * @param sky       sky frame to world (see the class note); renderers turn the sun, moon and stars by it
     * @param sun       unit direction to the sun
     * @param moon      unit direction to the moon
     * @param pole      unit direction to the celestial north pole, the spin axis as this place sees it: the point the
     *                  stars wheel round, as high as the place's sky latitude ({@link #place})
     * @param timeOfDay the vanilla time of day whose sun stands as high as this one, on the same side of noon: what
     *                  vanilla's colours, light and darkness read
     */
    public record View(Rotation sky, Dir sun, Dir moon, Dir pole, double timeOfDay) {
        public double sunAltitude() {
            return sun.altitude();
        }
    }

    /**
     * Where a place stands under the sky, in radians: its latitude and longitude from a spin axis turned {@code turn}
     * off the Foundry toward the far side's meridian (so the Foundry stands on the prime meridian's side of it). The
     * turn is {@code poleTurn} times the sine of the latitude: none on the equator, all of it at the Foundry, the other
     * way round in the south. Every sky that has time zones has a still point in each half where they meet; the turn
     * moves them from the Foundry and the Rising to the far side's meridian, about 51° north and south.
     */
    record Place(double latitude, double longitude, double turn) {
    }

    static Place place(SkyCalibration c, double phi, double lambda) {
        double sp = Math.sin(phi), cp = Math.cos(phi), turn = Math.toRadians(c.poleTurn()) * sp;
        double x = cp * Math.cos(lambda), st = Math.sin(turn), ct = Math.cos(turn);
        double z = sp * ct - x * st;
        return new Place(Math.asin(Math.max(-1, Math.min(1, z))), Math.atan2(cp * Math.sin(lambda), x * ct + sp * st), turn);
    }

    /** Planet to world for an observer at a place, under the spin axis the place sees. */
    private static Rotation underSky(Place p, double phi, double lambda) {
        return observer(phi, lambda).times(Rotation.about(new Dir(0, 1, 0), -p.turn()));
    }

    /** Unit direction to the celestial north pole at a place (degrees): {@link View#pole}, the same at every moment. */
    public static Dir pole(SkyCalibration c, double latitude, double longitude) {
        double phi = Math.toRadians(latitude), lambda = Math.toRadians(longitude);
        return underSky(place(c, phi, lambda), phi, lambda).apply(0, 0, 1);
    }

    /** The sun's declination as a place sees it: part of its seasonal climb, leaning toward the place. */
    static double declination(Moment m, Place p) {
        SkyCalibration c = m.calibration();
        return c.sunSwing() * m.sunDeclination() + Math.toRadians(c.sunLean()) * Math.sin(p.latitude());
    }

    /** Local mean solar clock. Midnight is independent of how far below the horizon the sun gets. */
    public static long solarTickOfDay(Moment m, double latitude, double longitude) {
        Place p = place(m.calibration(), Math.toRadians(latitude), Math.toRadians(longitude));
        return Math.floorMod(Math.round(m.dayTime() + DAY * p.longitude() / TAU), (long) DAY);
    }

    /** The sun's hour angle (radians) at a place. */
    private static double hour(Moment m, Place p) {
        return TAU * hourAngle(m.dayTime() + DAY * p.longitude() / TAU, Math.cos(p.latitude()));
    }

    /**
     * The sun's hour angle (turns, 0 at noon) at a local time. Vanilla's curve at full {@code weight}; a steady turn at
     * none. The weight is the cosine of the sky latitude: the curve is in local time, which loses its meaning toward the
     * sky's poles, where every meridian meets and an uneven turn would set the sky at a different angle down each one.
     */
    static double hourAngle(double localTime, double weight) {
        double steady = frac(localTime / DAY - 0.25);
        return steady + weight * (vanillaTimeOfDay(localTime) - steady);
    }

    /** The sky at a latitude and longitude (degrees, as {@code world.Geo} gives them). */
    public static View view(Moment m, double latitude, double longitude) {
        double phi = Math.toRadians(latitude), lambda = Math.toRadians(longitude);
        Place p = place(m.calibration(), phi, lambda);
        double hour = hour(m, p), ra = m.sunRightAscension();
        Rotation planet = underSky(p, phi, lambda);
        // The whole frame turns up or down the sun's hour circle to the declination this place sees.
        Rotation climb = Rotation.about(new Dir(Math.sin(ra), -Math.cos(ra), 0), declination(m, p) - m.sunDeclination());
        Rotation sky = planet
                .times(Rotation.aboutZ(-(hour - p.longitude() + ra)))
                .times(climb)
                .times(frame(m.sunLongitude(), m.obliquity()));
        Dir sun = sky.apply(0, 1, 0);
        return new View(sky, sun, sky.apply(moonInFrame(m)), planet.apply(0, 0, 1),
                timeOfDay(sun.y(), Math.sin(hour) < 0));
    }

    public static View view(SkyCalibration c, double dayTime, double dayOfYear, double latitude, double longitude) {
        return view(at(c, dayTime, dayOfYear), latitude, longitude);
    }

    /**
     * Just the vanilla time of day at a place ({@link View#timeOfDay}), without the rest of the sky: what the server
     * reads for light, darkness and sleep. The sun's height is {@code sin φ sin δ + cos φ cos δ cos H}.
     */
    public static double timeOfDay(Moment m, double latitude, double longitude) {
        Place p = place(m.calibration(), Math.toRadians(latitude), Math.toRadians(longitude));
        double phi = p.latitude(), hour = hour(m, p), dec = declination(m, p);
        double sin = Math.sin(phi) * Math.sin(dec) + Math.cos(phi) * Math.cos(dec) * Math.cos(hour);
        return timeOfDay(sin, Math.sin(hour) < 0);
    }

    /**
     * Vanilla's own sky, for a world off the globe: {@code rotY(-90°) rotX(timeOfDay * 360°)}, the moon opposite,
     * turning about the line from north to south on the horizon.
     */
    public static View vanillaView(double dayTime) {
        double tod = vanillaTimeOfDay(dayTime), a = TAU * tod, c = Math.cos(a), s = Math.sin(a);
        Rotation sky = new Rotation(0, -s, -c, 0, c, -s, 1, 0, 0);
        return new View(sky, sky.apply(0, 1, 0), sky.apply(0, -1, 0), new Dir(0, 0, -1), tod);
    }

    /**
     * The view with its whole sky turned up or down its sun's vertical circle, {@code blend} of the way to holding the
     * sun at {@code altitude} degrees (a biome's eternal dusk). The sun keeps its bearing; the stars turn with it.
     */
    public static View held(View v, double altitude, double blend) {
        if (blend <= 0) return v;
        double turn = Math.toRadians((altitude - v.sunAltitude()) * Math.min(1, blend));
        Rotation r = Rotation.about(v.sun().horizontal().cross(Dir.UP), turn);
        Rotation sky = r.times(v.sky());
        Dir sun = sky.apply(0, 1, 0);
        boolean morning = v.timeOfDay() > 0.5;
        return new View(sky, sun, r.apply(v.moon()), r.apply(v.pole()), timeOfDay(sun.y(), morning));
    }

    /** The vanilla time of day whose sun has this height ({@code sin} of its altitude), before or after noon. */
    public static double timeOfDay(double sinAltitude, boolean morning) {
        double t = Math.acos(Math.max(-1, Math.min(1, sinAltitude))) / TAU;
        return morning ? 1 - t : t;
    }

    /**
     * Vanilla's sky darkness (0 bright day to 11 dark night, {@code Level.updateSkyBrightness}) with the sun at this
     * height: full day from 14.5° up, full night from 14.5° down. Rain and thunder are 0 to 1.
     */
    public static int skyDarken(double sinSunAltitude, double rain, double thunder) {
        double r = 1.0 - rain * 5.0F / 16.0;
        double t = 1.0 - thunder * 5.0F / 16.0;
        double light = 0.5 + 2.0 * Math.max(-0.25, Math.min(0.25, (float) sinSunAltitude));
        return (int) ((1.0 - light * r * t) * 11.0);
    }

    /** Vanilla's day: sky darkness under 4 (the sun about 4° up in clear weather). */
    public static boolean isDay(int skyDarken) {
        return skyDarken < 4;
    }

    /** The height ({@code sin} of the altitude) of vanilla's sun when a night's sleep ends, at 0 ticks: 12.4°. */
    public static final double WAKING_SUN = Math.cos(TAU * vanillaTimeOfDay(0));

    /**
     * Ticks from now until a sleeper at a place wakes (the year's clock running with the day's), or -1 if no morning
     * comes within {@code within} ticks (a polar night). They wake in the clear-weather day once the sun stands as
     * high as vanilla's does at waking ({@link #WAKING_SUN}), or at its highest that day if it climbs no higher. So on
     * the prime meridian's equator at an equinox it is vanilla's sleep, to the tick. Asleep by day (through a storm),
     * they wake the morning after the night to come, as in vanilla.
     */
    public static long ticksToMorning(SkyCalibration c, double dayTime, double dayOfYear, double latitude,
                                      double longitude, long within) {
        boolean was = awake(c, dayTime, dayOfYear, latitude, longitude, 0);
        long step = 50, lo = 0;
        for (long t = step; t <= within + step - 1; t += step) {
            long at = Math.min(t, within);
            boolean now = awake(c, dayTime, dayOfYear, latitude, longitude, at);
            if (now && !was) {
                long hi = at;
                while (hi - lo > 1) {
                    long mid = (lo + hi) >>> 1;
                    if (awake(c, dayTime, dayOfYear, latitude, longitude, mid)) hi = mid;
                    else lo = mid;
                }
                return hi;
            }
            was = now;
            lo = at;
        }
        return -1;
    }

    /**
     * Ticks from now until the place's deepest night within {@code within} ticks: the moment its sun stands lowest, to
     * the nearest {@code 50} ticks. -1 if the sun never sets far enough to make it night there (a polar day, or the
     * long-day latitudes in their summer). For an operator's "bring the night" (a boss called by command, #2695).
     */
    public static long ticksToMidnight(SkyCalibration c, double dayTime, double dayOfYear, double latitude,
                                       double longitude, long within) {
        long step = 50, best = -1;
        double lowest = Double.MAX_VALUE;
        for (long t = 0; t <= within; t += step) {
            double sin = Math.cos(TAU * timeOfDay(at(c, dayTime + t, dayOfYear + t / DAY), latitude, longitude));
            if (sin < lowest) {
                lowest = sin;
                best = t;
            }
        }
        return best >= 0 && !isDay(skyDarken(lowest, 0, 0)) ? best : -1;
    }

    /**
     * Ticks from now until dusk at a place: the first moment its clear-weather sky is no longer day (vanilla's own
     * test, the one a bed asks). 0 if it is night there already; -1 if no dusk comes within {@code within} ticks (a
     * polar day). For a sleeper who rests by day and rises with the dark (the vampire's Coffin Rest, #1108).
     */
    public static long ticksToDusk(SkyCalibration c, double dayTime, double dayOfYear, double latitude,
                                   double longitude, long within) {
        if (!sunUp(c, dayTime, dayOfYear, latitude, longitude, 0)) return 0;
        long step = 50, lo = 0;
        for (long t = step; t <= within + step - 1; t += step) {
            long at = Math.min(t, within);
            if (!sunUp(c, dayTime, dayOfYear, latitude, longitude, at)) {
                long hi = at;
                while (hi - lo > 1) {
                    long mid = (lo + hi) >>> 1;
                    if (sunUp(c, dayTime, dayOfYear, latitude, longitude, mid)) lo = mid;
                    else hi = mid;
                }
                return hi;
            }
            lo = at;
        }
        return -1;
    }

    private static boolean sunUp(SkyCalibration c, double dayTime, double dayOfYear, double lat, double lon, long dt) {
        double tod = timeOfDay(at(c, dayTime + dt, dayOfYear + dt / DAY), lat, lon);
        return isDay(skyDarken(Math.cos(TAU * tod), 0, 0));
    }

    private static boolean awake(SkyCalibration c, double dayTime, double dayOfYear, double lat, double lon, long dt) {
        double tod = timeOfDay(at(c, dayTime + dt, dayOfYear + dt / DAY), lat, lon);
        double sin = Math.cos(TAU * tod);
        return isDay(skyDarken(sin, 0, 0)) && (sin >= WAKING_SUN - 1e-12 || tod < 0.5);
    }

    /**
     * Planet to world for an observer at latitude {@code phi}, longitude {@code lambda}. The planet's axes: +z the
     * spin axis toward the Foundry, +x out through the equator on the prime meridian, +y through 90° E. The world's:
     * east is the way longitude grows, (cos λ, 0, -sin λ) on the map; north is toward the Foundry,
     * (-sin λ, 0, -cos λ); up is +y. At the pole every longitude gives the same turn.
     */
    static Rotation observer(double phi, double lambda) {
        double sp = Math.sin(phi), cp = Math.cos(phi), sl = Math.sin(lambda), cl = Math.cos(lambda);
        Dir upP = new Dir(cp * cl, cp * sl, sp), eastP = new Dir(-sl, cl, 0), northP = new Dir(-sp * cl, -sp * sl, cp);
        Dir eastW = new Dir(cl, 0, -sl), northW = new Dir(-sl, 0, -cl);
        Rotation toLocal = Rotation.columns(eastP, northP, upP).transposed(); // planet -> (east, north, up)
        Rotation toWorld = Rotation.columns(eastW, northW, Dir.UP);           // (east, north, up) -> world
        return toWorld.times(toLocal);
    }

    /**
     * The sky frame in celestial axes (+x the spring equinox, +z the celestial north pole) with the sun at ecliptic
     * longitude {@code ls}: +x to the ecliptic's south pole, +y to the sun, +z back along the ecliptic.
     */
    static Rotation frame(double ls, double eps) {
        double se = Math.sin(eps), ce = Math.cos(eps), sl = Math.sin(ls), cl = Math.cos(ls);
        Dir pole = new Dir(0, se, -ce);
        Dir sun = new Dir(cl, sl * ce, sl * se);
        return Rotation.columns(pole, sun, pole.cross(sun));
    }

    /** The moon in the sky frame: {@code moonElongation} along the ecliptic from the sun, {@code moonLatitude} off it. */
    static Dir moonInFrame(Moment m) {
        double e = m.moonElongation(), b = m.moonLatitude();
        return new Dir(-Math.sin(b), Math.cos(b) * Math.cos(e), -Math.cos(b) * Math.sin(e));
    }

    static double frac(double v) {
        return v - Math.floor(v);
    }
}
