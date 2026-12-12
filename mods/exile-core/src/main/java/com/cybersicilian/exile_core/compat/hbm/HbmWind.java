package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.hbm.ntm.api.Wind;

/** The nuclear port's {@link Wind}, answered by the pack's weather (#3401): a crater's fallout plume runs downwind. */
final class HbmWind {
    private HbmWind() {}

    static void install() { Wind.install(Sky::wind); }
}
