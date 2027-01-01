package com.cybersicilian.exile.rules;

/**
 * A room's temperature and humidity (#436), as a pure rule. The room scanner records what moves a room's climate
 * ({@link Effects}), not a temperature, so day, night and season need no re-scan: a reader combines the effects with
 * the outdoor climate where the room stands. Players see the bands ({@link Warmth}, {@link Wetness}), not numbers.
 *
 * <p>The model, in order: shelter pulls the room from the outdoor temperature toward the ground's steady
 * {@link #GROUND_C} (earth overhead shelters most, walls a little); heat sources warm and cold blocks chill it, each
 * spread over the room's volume and kept in by shelter; glass under open sky adds sun by day. Humidity drifts from the
 * outdoor value toward middling with shelter, the earth dampens a buried room, water and crops add damp and fires dry
 * the air.
 */
public final class RoomClimate {
    /** The temperature the earth holds a buried room at, °C. */
    public static final double GROUND_C = 10.0;
    /** Blocks of cover above a room for full shelter (a cellar). */
    static final double FULL_COVER = 4.0;
    /** °C one heat source (or cold block) adds in a reference room of {@link #REF_VOLUME} open blocks. */
    static final double PER_SOURCE_C = 8.0;
    static final double REF_VOLUME = 64.0;
    /** °C a fully glass roof adds in full sun. */
    static final double SUN_C = 8.0;
    /** °C heavy air pollution (pressure 1) adds outdoors: smog and soot keep a works district warm (#3007). */
    public static final double POLLUTION_C = 3.0;

    private RoomClimate() {}

    /**
     * What the scan found.
     *
     * @param enclosed   the fill stayed inside walls; an open room is just outdoors
     * @param volume     open blocks inside
     * @param floorArea  columns the room covers
     * @param heat       lit heat sources inside or in the shell (campfire, furnace, magma...)
     * @param cold       cold blocks inside or in the shell (ice, packed ice, snow)
     * @param water      water sources and filled cauldrons
     * @param crops      crop or farmland blocks
     * @param skyGlass   glass in the shell with open sky above it (a glass roof)
     * @param cover      solid blocks between the room's ceiling and the sky
     * @param insulation the shell's average insulation, 0 (glass) to 1 (wool)
     * @param control    adjustable sources in the room, before spreading their effect over its volume
     * @param lamps      lit grow lights inside or in the shell, for the grow room's LIT test ({@link GrowRoom})
     */
    public record Effects(boolean enclosed, int volume, int floorArea, int heat, int cold, int water, int crops,
                          int skyGlass, int cover, double insulation, int lamps, Control control,
                          Ventilation.Mix ventilation, double thermalMass, double sorption) {
        public Effects(boolean enclosed, int volume, int floorArea, int heat, int cold, int water, int crops,
                       int skyGlass, int cover, double insulation, int lamps, Control control, Ventilation.Mix ventilation) {
            this(enclosed,volume,floorArea,heat,cold,water,crops,skyGlass,cover,insulation,lamps,control,ventilation,0,0);
        }
        public Effects {
            if (ventilation == null) ventilation = Ventilation.Mix.STILL;
        }

        public Effects(boolean enclosed, int volume, int floorArea, int heat, int cold, int water, int crops,
                       int skyGlass, int cover, double insulation, int lamps, Control control) {
            this(enclosed, volume, floorArea, heat, cold, water, crops, skyGlass, cover, insulation, lamps, control,
                    Ventilation.Mix.STILL);
        }

        public Effects ventilated(Ventilation.Mix mix) {
            return new Effects(enclosed, volume, floorArea, heat, cold, water, crops, skyGlass, cover, insulation,
                    lamps, control, mix, thermalMass, sorption);
        }

        public Effects(boolean enclosed, int volume, int floorArea, int heat, int cold, int water, int crops,
                       int skyGlass, int cover, double insulation, int lamps) {
            this(enclosed, volume, floorArea, heat, cold, water, crops, skyGlass, cover, insulation, lamps, Control.NONE);
        }

        /** No scan: the room reads as outdoors. */
        public static final Effects NONE = new Effects(false, 0, 0, 0, 0, 0, 0, 0, 0, 0.0, 0);

        /** A scan that counted no grow lights (callers that only read the climate). */
        public Effects(boolean enclosed, int volume, int floorArea, int heat, int cold, int water, int crops,
                       int skyGlass, int cover, double insulation) {
            this(enclosed, volume, floorArea, heat, cold, water, crops, skyGlass, cover, insulation, 0);
        }
    }

    /** Signed heat sources and percentage points of humidity per reference volume. */
    public record Control(int heat, int moisture) {
        public static final Control NONE = new Control(0, 0);

        public Control plus(Control other) {
            return new Control(heat + other.heat, moisture + other.moisture);
        }

        /** A shallow pan spreads the heat or chill beneath it. Water covers the salt until it evaporates. */
        public static Control pan(int water, int salt, boolean heated, boolean chilled) {
            return new Control((heated ? 1 : 0) - (chilled ? 1 : 0), water > 0 ? 10 * water : -10 * salt);
        }
    }

    /** The climate outside, where the room stands: °C and humidity 0-1. */
    public record Outdoor(double tempC, double humidity) {}

    public enum Warmth {
        FREEZING, COLD, COOL, WARM, HOT;

        /** The band for a temperature: freezing at or below 0 °C, cold below 5, cool below 12, warm below 26. */
        public static Warmth of(double c) {
            if (c <= 0) return FREEZING;
            if (c < 5) return COLD;
            if (c < 12) return COOL;
            if (c < 26) return WARM;
            return HOT;
        }

        public String id() { return name().toLowerCase(); }
    }

    public enum Wetness {
        DRY, NORMAL, DAMP;

        /** The band for a humidity: dry below 0.3, damp above 0.65. */
        public static Wetness of(double h) {
            if (h < 0.3) return DRY;
            if (h > 0.65) return DAMP;
            return NORMAL;
        }

        public String id() { return name().toLowerCase(); }
    }

    /** A room's climate at one moment. */
    public record Reading(double tempC, double humidity) {
        public Warmth warmth() { return Warmth.of(tempC); }

        public Wetness wetness() { return Wetness.of(humidity); }

        /** Crops grow here unless it is freezing (#750): frost stops them outdoors, and a warm glass room is a greenhouse. */
        public boolean cropsGrow() { return warmth() != Warmth.FREEZING; }

        /** How fast food ages here: a cool room is a cellar, a cold one an icebox, a freezing one a cold room. */
        public Spoilage.Storage storage() {
            return switch (warmth()) {
                case FREEZING -> Spoilage.Storage.COLD_ROOM;
                case COLD -> Spoilage.Storage.ICEBOX;
                case COOL -> Spoilage.Storage.CELLAR;
                case WARM -> Spoilage.Storage.WARM;
                case HOT -> Spoilage.Storage.HOT;
            };
        }
    }

    /** Sun on a glass roof: 1 at midday, 0 at night; 0.5 for a day's average (spoilage reads that). */
    public static final double AVERAGE_SUN = 0.5;

    /** The room's climate now. {@code sun} is 0 (night) to 1 (full day). */
    public static Reading read(Effects e, Outdoor out, double sun) {
        Reading local = sealed(e, out, sun);
        return e.enclosed() ? e.ventilation().blend(local, out, sun) : local;
    }

    static Reading sealed(Effects e, Outdoor out, double sun) {
        if (!e.enclosed() || e.volume() <= 0) return new Reading(out.tempC(), clamp(out.humidity(), 0, 1));
        double shelter = shelter(e);
        double spread = REF_VOLUME / Math.max(REF_VOLUME, e.volume());
        double kept = 0.5 + 0.5 * shelter;
        double t = out.tempC() + (GROUND_C - out.tempC()) * shelter;
        t += PER_SOURCE_C * spread * kept * (e.heat() - e.cold() + e.control().heat());
        double roof = e.floorArea() <= 0 ? 0 : Math.min(1.0, (double) e.skyGlass() / e.floorArea());
        // Dense walls buffer a daytime solar pulse independently of steady insulation.
        t += SUN_C * roof * clamp(sun, 0, 1) * (1 - .45 * clamp(e.thermalMass(), 0, 1));
        double depth = depthShelter(e);
        double h = out.humidity() + (0.5 - out.humidity()) * shelter + 0.2 * depth;
        h += spread * (0.1 * e.water() + 0.02 * e.crops() - 0.05 * e.heat() + e.control().moisture() / 100.0);
        // Equilibrium exchange, before ventilation. No per-block history or free liquid.
        h += (.5 - h) * .3 * clamp(e.sorption(), 0, 1) * spread;
        return new Reading(clamp(t, -30, 60), clamp(h, 0, 1));
    }

    /** 0 (open to the weather) to 0.95: earth overhead counts most, then the walls' insulation. */
    static double shelter(Effects e) {
        double depth = depthShelter(e);
        double walls = 0.5 * clamp(e.insulation(), 0, 1);
        return Math.min(0.95, depth + walls * (1 - depth));
    }

    static double depthShelter(Effects e) { return clamp(e.cover() / FULL_COVER, 0, 1); }

    /**
     * The outdoor temperature from a vanilla biome temperature (already cooled by altitude): 0.15, where snow starts
     * to fall, is 0 °C; plains (0.8) are about 16 °C; deserts (2.0) are 40 °C (the cap). Seasons come from the caller's
     * thermometer and pollution from {@link #polluted}.
     */
    public static double celsiusOfBiome(float biomeTemperature) {
        return clamp(25.0 * (biomeTemperature - 0.15), -30, 40);
    }

    /**
     * The vanilla biome temperature that reads as {@code celsius} (the inverse of {@link #celsiusOfBiome}), for mods
     * that judge climate on vanilla's scale, such as bees' temperature tolerance (#751).
     */
    public static float biomeTemperatureOf(double celsius) {
        return (float) (clamp(celsius, -30, 40) / 25.0 + 0.15);
    }

    /**
     * The outdoor temperature at height {@code y} from a biome's base temperature: vanilla's altitude cooling (0.05
     * of biome temperature per 40 blocks above y 80, without its noise), then {@link #celsiusOfBiome}.
     */
    public static double celsiusAt(float biomeTemperature, int y) {
        float cooled = y > 80 ? biomeTemperature - (y - 80) * 0.05f / 40f : biomeTemperature;
        return celsiusOfBiome(cooled);
    }

    /**
     * The outdoor temperature with local air pollution (#3007): {@code celsius} plus {@link #POLLUTION_C} times the air's
     * pressure (0 clean to 1 heavy, {@code AirEffects.pressure}), so heavy smog warms a spot by 3 °C, enough to move it a
     * band near an edge but never past the 40 °C cap.
     */
    public static double polluted(double celsius, double pressure) {
        if (!(pressure > 0)) return celsius;
        return Math.max(celsius, Math.min(40.0, celsius + POLLUTION_C * Math.min(1.0, pressure)));
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
}
