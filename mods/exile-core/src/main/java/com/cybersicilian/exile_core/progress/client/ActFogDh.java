package com.cybersicilian.exile_core.progress.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;

/**
 * Distant Horizons under the act fog ({@link ActFogClient}). The act fog closes in short of the vanilla render
 * distance, and DH draws only past its overdraw edge, so while the fog is in nothing DH draws should be seen. Left on,
 * its dithered fade-in showed over a band of solid fog and its far terrain stood sharp beyond it. So DH's drawing is
 * switched off through its API (an override, never saved: the player's own setting comes back when it is cleared).
 * Only loaded when DH is.
 */
final class ActFogDh {
    private ActFogDh() {}

    /** Hides or restores DH's far terrain; false while DH's config isn't up yet, so the caller tries again. */
    static boolean hideFarTerrain(boolean hide) {
        IDhApiConfig configs = DhApi.Delayed.configs;
        if (configs == null) return false;
        IDhApiConfigValue<Boolean> rendering = configs.graphics().renderingEnabled();
        if (hide) rendering.setValue(false);
        else rendering.clearValue();
        return true;
    }
}
