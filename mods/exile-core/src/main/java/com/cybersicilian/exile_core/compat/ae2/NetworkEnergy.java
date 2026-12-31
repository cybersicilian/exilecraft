package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.config.PowerUnit;

/** Only loaded on AE2 readouts. Respect the common config's live input ratio. */
public final class NetworkEnergy {
    private NetworkEnergy() {}

    public static double fePerUnit() {
        return PowerUnit.AE.convertTo(PowerUnit.FE, 1);
    }
}
