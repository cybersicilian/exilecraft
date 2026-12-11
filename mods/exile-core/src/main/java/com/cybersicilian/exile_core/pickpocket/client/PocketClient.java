package com.cybersicilian.exile_core.pickpocket.client;

import com.cybersicilian.exile_core.pickpocket.PocketNet;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Hooks the pocket view to its messages (#1430); called from Exile Core's client init only. */
public final class PocketClient {
    private PocketClient() {}

    public static void init() {
        PocketNet.onView = PocketScreen::show;
        PocketNet.onClose = PocketScreen::close;
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent e) -> PocketScreen.holdCrouch(e.getInput()));
    }
}
