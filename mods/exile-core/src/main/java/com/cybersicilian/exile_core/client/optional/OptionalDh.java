package com.cybersicilian.exile_core.client.optional;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;

/** The Distant Horizons half of {@link OptionalParts}; only loaded when DH is. */
final class OptionalDh {
    private OptionalDh() {}

    /**
     * On gives DH back the player's own settings; off holds its rendering and distant generation off. False while
     * DH's API isn't up yet, so the caller retries.
     */
    static boolean apply(boolean on) {
        IDhApiConfig configs = DhApi.Delayed.configs;
        if (configs == null) return false;
        if (on) {
            configs.graphics().renderingEnabled().clearValue();
            configs.worldGenerator().enableDistantWorldGeneration().clearValue();
        } else {
            configs.graphics().renderingEnabled().setValue(false);
            configs.worldGenerator().enableDistantWorldGeneration().setValue(false);
        }
        return true;
    }
}
