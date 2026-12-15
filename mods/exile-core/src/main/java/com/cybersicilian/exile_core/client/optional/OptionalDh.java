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
        // Supply a caller ID. DH 3.4.1's one-argument setter crashes on an unnamed module.
        // Older profiles can still enable DH's GL 4.3 generic shader on Apple's GL 4.1.
        // Its null shader aborts the whole frame, including the terrain pass.
        if (net.minecraft.Util.getPlatform() == net.minecraft.Util.OS.OSX)
            configs.graphics().genericRendering().renderingEnabled().setValue(false, "exile_core");
        if (on) {
            configs.graphics().renderingEnabled().clearValue();
            configs.worldGenerator().enableDistantWorldGeneration().clearValue();
        } else {
            configs.graphics().renderingEnabled().setValue(false, "exile_core");
            configs.worldGenerator().enableDistantWorldGeneration().setValue(false, "exile_core");
        }
        return true;
    }
}
