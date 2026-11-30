package com.cybersicilian.exile_ramps;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Exile Ramps: Eco-style ramps (Ian, 29 Nov 2026: "ramps like in Eco that are smooth for vehicles", as their own mod).
 * Four-block slopes that mounts, carts and walkers ride up, made from any stairs, with outer and inner corners. It
 * stands alone; see {@link RampRegistry} for what it adds.
 */
@Mod(ExileRamps.MODID)
public final class ExileRamps {
    public static final String MODID = "exile_ramps";

    public ExileRamps(IEventBus modBus) {
        RampRegistry.init(modBus);
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(RampGameTest.class);
            e.register(RampCornerGameTest.class);
        });
    }
}
