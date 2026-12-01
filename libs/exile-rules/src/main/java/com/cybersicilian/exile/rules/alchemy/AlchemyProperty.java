package com.cybersicilian.exile.rules.alchemy;

import java.util.Locale;
import java.util.Optional;

/**
 * The four alchemy properties from the Materials tab, which are the four directions of the cauldron map
 * (Alchemy tab, the map): restorative north, stimulant east, toxic south, volatile west.
 */
public enum AlchemyProperty {
    RESTORATIVE(0, 1), STIMULANT(1, 0), TOXIC(0, -1), VOLATILE(-1, 0);

    private final Vec2 heading;

    AlchemyProperty(double x, double y) { this.heading = new Vec2(x, y); }

    public Vec2 heading() { return heading; }

    /** A path leg of {@code length} map units in this property's direction, on the plan (no rise or sink). */
    public Vec3 leg(double length) { return Vec3.of(heading.scale(length), 0); }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<AlchemyProperty> byId(String id) {
        try {
            return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
