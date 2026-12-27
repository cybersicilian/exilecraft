package com.cybersicilian.exile_core.client.optional;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiAfterDhInitEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;

/** The Distant Horizons half of {@link OptionalParts}; only loaded when DH is. */
final class OptionalDh {
    private OptionalDh() {}

    /** Disable background work at DH init, before the first tick. The tick also covers late registration. */
    static void whenReady() {
        DhApi.events.bind(DhApiAfterDhInitEvent.class, new DhApiAfterDhInitEvent() {
            @Override
            public void afterDistantHorizonsInit(DhApiEventParam<Void> event) { OptionalParts.refreshDh(); }
        });
    }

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
        var render = configs.graphics().renderingEnabled();
        var generate = configs.worldGenerator().enableDistantWorldGeneration();
        // Setting generation to true explicitly can replace the player's generation plan.
        boolean renderApplied = on ? render.clearValue() : render.setValue(false, "exile_core");
        boolean generationApplied = on ? generate.clearValue() : generate.setValue(false, "exile_core");
        return renderApplied && generationApplied;
    }
}
