package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile_core.lockpick.client.LockPickClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Lockpicking (#1431, docs/realms.md § R10): locks on doors, trapdoors, gates and containers ({@link Locks}), the
 * lock and pick items ({@link LockItems}), the pick itself ({@link LockPicking}) and its world hooks
 * ({@link LockEvents}). Rules (tiers, tension, overset odds, wear) are {@code exile-rules} {@code lockpick}.
 */
public final class Lockpick {
    private Lockpick() {}

    public static void init(IEventBus modBus) {
        Locks.init(modBus);
        LockItems.init(modBus);
        LockPicking.init(modBus);
        LockEvents.init();
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(LockpickGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) LockPickClient.init();
    }
}
