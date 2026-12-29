package com.cybersicilian.exile.compat.travel;

import com.simibubi.create.infrastructure.config.AllConfigs;

/** Local tubes top out at the powered train's curve speed. Both paths use blocks per tick. */
public final class LocalTubeSpeed {
    private LocalTubeSpeed() {}

    public static float limit(float proposed) {
        float rail = AllConfigs.server().trains.poweredTrainTurningTopSpeed.getF();
        // Retain the native minimum braking speed if rail turns are configured unusually slowly.
        return Math.min(proposed, Math.max(0.4333f, rail / 20.0f));
    }
}
