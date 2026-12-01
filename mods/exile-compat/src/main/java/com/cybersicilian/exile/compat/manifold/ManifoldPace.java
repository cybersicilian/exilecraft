package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile_core.skills.ExileSkills;
import io.github.stainlessstasis.manifold.factory_component.machine.MachinePace;

/**
 * Engineering's machine speed on Manifold's machines (#1266): a factory machine runs at the best
 * {@code engineering.machine_speed} bonus of whoever built or has opened it (up to 20% faster at 99). Manifold reads
 * the pace only when a machine is placed or opened, so the bonus costs nothing per tick.
 */
public final class ManifoldPace {
    static final String STAT = "engineering.machine_speed";

    private ManifoldPace() {}

    public static void install() {
        MachinePace.install(p -> ExileSkills.bonus(p, STAT));
    }
}
