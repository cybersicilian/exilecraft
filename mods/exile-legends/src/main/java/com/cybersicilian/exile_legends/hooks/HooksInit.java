package com.cybersicilian.exile_legends.hooks;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** Registers the Chronicle's event hooks (boss deaths, player deaths, first wakes). */
public final class HooksInit {
    private HooksInit() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.register(ChronicleHooks.class);
    }
}
