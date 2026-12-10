package com.cybersicilian.exile.compat.afflictions;

import net.minecraft.world.level.Level;

/**
 * Night and the full moon for the afflictions, by the sun over the place being looked at (docs/sky.md § The local sun;
 * #3057). Werewolves' own rule reads the world clock ({@code dayTime % 24000} between 12786 and 23216); those two ticks
 * are where vanilla's time of day crosses 0.25 and 0.75, the sun on the horizon, so the same rule read off
 * {@link Level#getTimeOfDay} answers for the ticked place on the server (Exile Core's {@code LocalSky} under its
 * {@code SkyContext}) and for the camera on the client, and is the world clock's wherever the sun is not local.
 *
 * <p>The moon's phase stays the world's ({@link Level#getMoonPhase}), as for Exile Core's own werewolf form and the
 * moon drawn in the sky: one moon over the whole globe, seen at each place's own night.
 */
public final class LocalNight {
    /** Vanilla time of day at sunset and sunrise: the sun on the horizon. */
    public static final float DUSK = 0.25F, DAWN = 0.75F;

    private LocalNight() {}

    /** Whether the sun is down over the place being looked at, in a level that has days at all. */
    public static boolean night(Level level) {
        if (level.dimensionType().hasFixedTime()) return false;
        float t = level.getTimeOfDay(1.0F);
        return t > DUSK && t < DAWN;
    }

    /** Whether it is night here under the full moon. */
    public static boolean fullMoon(Level level) {
        return night(level) && level.getMoonPhase() == 0;
    }
}
