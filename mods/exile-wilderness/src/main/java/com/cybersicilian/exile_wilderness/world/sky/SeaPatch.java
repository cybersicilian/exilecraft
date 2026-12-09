package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile.rules.weather.CloudSea;
import com.cybersicilian.exile.rules.weather.Storm;
import javax.annotation.Nullable;

/**
 * One patch of weather on the cloud sea's top, as {@link SeaStorms} sends it and the client's deck draws it
 * (docs/welkin.md, "What the sea shows"). Pure, so the unit tests hold the choices without the game.
 *
 * @param x       centre, block x
 * @param z       centre, block z
 * @param radius  blocks it covers
 * @param dark    0 to 1: how much of the cloud's light it takes
 * @param rise    blocks the sea's top swells under its middle
 * @param flashes lightning lights it from inside (the client flashes and rumbles; the Welkin's own cells flash with
 *                real bolts from the server instead)
 */
public record SeaPatch(float x, float z, float radius, float dark, float rise, boolean flashes) {
    /**
     * An overworld storm seen from above: grey for rain or snow, dark and flashing where it thunders, darkest over hail
     * and a funnel. Null where nothing reaches the cloud tops (a sandstorm, a dry front).
     */
    public static @Nullable SeaPatch below(Storm s) {
        float x = (float) s.x(), z = (float) s.z(), r = (float) s.radius();
        return switch (s.kind()) {
            case SANDSTORM -> null;
            case RAIN -> s.precipitating() ? new SeaPatch(x, z, r, 0.28f, 2, false) : null;
            case SNOWSTORM -> new SeaPatch(x, z, r, 0.15f + 0.15f * (float) s.intensity(), 2, false);
            case HIGH_WIND, THUNDER -> new SeaPatch(x, z, r, 0.5f, 5, true);
            case HAIL -> new SeaPatch(x, z, r, 0.6f, 7, true);
            case TORNADO, CYCLONE -> new SeaPatch(x, z, r, 0.7f, 9, true);
        };
    }

    /** One of the Welkin's thunderheads: a dark swell standing out of the sea, as strong as the cell is now. */
    public static SeaPatch thunderhead(CloudSea.Cell c) {
        float s = (float) c.strength();
        return new SeaPatch((float) c.x(), (float) c.z(), (float) c.radius(), 0.45f * s, 16 * s, false);
    }
}
