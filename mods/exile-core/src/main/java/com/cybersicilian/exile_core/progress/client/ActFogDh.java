package com.cybersicilian.exile_core.progress.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiFogFalloff;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiHeightFogMixMode;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeFogRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiFogRenderParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiMutableFogRenderParam;

/**
 * Distant Horizons under the act fog ({@link ActFogClient}, #3153). The act fog spans DH's whole view: each frame,
 * DH's own far fog (the player's settings) is drawn nearer by {@link ActFogClient#dhFogScale}, and made opaque at
 * its end, so Act 0 sees a bit over half of DH's distance and Act 5 sees DH as the player set it. DH's fog distances
 * are fractions of its LOD distance (its fog shader divides by {@code lodChunkRenderDistanceRadius * 16}), so
 * scaling both ends moves the fog's edge to the act's edge in blocks. While the act fog is in, DH's fog is held on
 * through its API (an override, never saved), so a player who turned it off can't see past the act's edge. With a
 * shader pack on, the pack may draw DH's fog itself. Only loaded when DH is.
 */
final class ActFogDh {
    private ActFogDh() {}

    private static boolean bound;

    /** DH's LOD distance in blocks while it draws, else 0. */
    static int lodBlocks() {
        IDhApiConfig configs = DhApi.Delayed.configs;
        if (configs == null || !Boolean.TRUE.equals(configs.graphics().renderingEnabled().getValue())) return 0;
        Integer chunks = configs.graphics().chunkRenderDistance().getValue();
        return chunks == null ? 0 : chunks * 16;
    }

    /** Holds DH's fog on, or gives the player's setting back; false while DH isn't up yet, so the caller retries. */
    static boolean forceFog(boolean on) {
        IDhApiConfig configs = DhApi.Delayed.configs;
        if (configs == null) return false;
        if (!bound) {
            DhApi.events.bind(DhApiBeforeFogRenderEvent.class, new ActFog());
            bound = true;
        }
        IDhApiConfigValue<Boolean> fog = configs.graphics().fog().enableDhFog();
        if (on) fog.setValue(true,"exile_core");
        else fog.clearValue();
        return true;
    }

    /**
     * Holds Minecraft's own fog on (DH turns it off by default), or gives the player's setting back; false while DH
     * isn't up yet.
     */
    static boolean forceVanillaFog(boolean on) {
        IDhApiConfig configs = DhApi.Delayed.configs;
        if (configs == null) return false;
        IDhApiConfigValue<Boolean> fog = configs.graphics().fog().enableVanillaFog();
        if (on) fog.setValue(true,"exile_core");
        else fog.clearValue();
        return true;
    }

    /** Draws DH's far fog nearer, by the act's share or to a nearer fog's edge. */
    private static final class ActFog extends DhApiBeforeFogRenderEvent {
        @Override
        public void beforeRender(DhApiCancelableEventParam<EventParam> event) {
            float scale = ActFogClient.dhFogScale();
            if (scale >= 1.0F) return;
            DhApiFogRenderParam own = event.value.getOriginalFogRenderParam();
            DhApiMutableFogRenderParam fog = event.value.getFogRenderParam();
            boolean near = ActFogClient.hasNearFog();
            int lod = Math.max(1,lodBlocks());
            if (near || Math.abs(DhCoverage.edge()-scale*lod)<0.5F) {
                // A cloud or weather system sets both planes in blocks. Scaling the
                // player's DH curve alone makes its start a different distance.
                float start = near ? ActFogClient.nearStart()/lod : scale*0.9F;
                fog.setFarFogFalloff(EDhApiFogFalloff.LINEAR);
                fog.setHeightFogMixingMode(!near || ActFogClient.cylindrical()
                        ? EDhApiHeightFogMixMode.CYLINDRICAL : EDhApiHeightFogMixMode.SPHERICAL);
                fog.setFarFogStartPercent(Math.max(0,Math.min(start,scale-0.00001F)));
                fog.setFarFogEndPercent(scale);
                fog.setFarFogMinThickness(0);
                fog.setFarFogMaxThickness(1);
                return;
            }
            fog.setFarFogStartPercent(own.getFarFogStartPercent() * scale);
            fog.setFarFogEndPercent(own.getFarFogEndPercent() * scale);
            fog.setFarFogMaxThickness(1.0F);
        }
    }
}
