package com.cybersicilian.exile.rules.weather;

/**
 * Being caught out in a whiteout. A snowstorm chills: frost builds on a player under the open sky as it would in
 * powder snow, up to a cap set by the storm's thickness, so only a full blizzard freezes you to the point of harm. Warm
 * clothing (vanilla's freeze-immune wearables), a fire close by, or a Warm Belly dish keep it off. A sandstorm scours:
 * under the open sky without a face covering it hurts a little every few seconds, and it wears worn armour either
 * way. Shelter (no open sky above you) ends both.
 */
public final class Exposure {
    /** Vanilla's frozen-tick count at which freezing starts to hurt. */
    public static final int FULLY_FROZEN = 140;

    /**
     * @param minIntensity     a whiteout thinner than this does nothing
     * @param harmIntensity    from this thickness on, a snowstorm can freeze you fully
     * @param scourTicks       ticks between a sandstorm's scours
     * @param scourDamage      health (half-hearts) a scour takes from a bare face
     * @param armourWear       durability a scour takes from each worn armour piece
     */
    public record Config(double minIntensity, double harmIntensity, int scourTicks, float scourDamage, int armourWear) {
        public static final Config DEFAULT = new Config(0.3, 0.8, 60, 1.0F, 1);
    }

    /** What a whiteout does to someone. */
    public enum Hazard { NONE, CHILL, SCOUR }

    private Exposure() {}

    /** The hazard from a storm of this kind and thickness, on someone under the open sky or not. */
    public static Hazard hazard(Config c, Storm.Kind kind, double intensity, boolean openSky) {
        if (!openSky || intensity < c.minIntensity()) return Hazard.NONE;
        return switch (kind) {
            case SNOWSTORM -> Hazard.CHILL;
            case SANDSTORM -> Hazard.SCOUR;
            default -> Hazard.NONE;
        };
    }

    /** The frozen ticks a snowstorm of this thickness can build up to on someone not kept warm; 0 when warm. */
    public static int frostCap(Config c, double intensity, boolean warm) {
        if (warm || intensity < c.minIntensity()) return 0;
        return (int) Math.round(FULLY_FROZEN * Math.min(1, intensity / c.harmIntensity()));
    }
}
