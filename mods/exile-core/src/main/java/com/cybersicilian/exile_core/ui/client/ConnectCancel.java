package com.cybersicilian.exile_core.ui.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Keeps Cancel under the words on the connecting screen. Vanilla writes the status at {@code height / 2 - 50} and puts
 * Cancel at {@code height / 4 + 132}, so in a tall window (a big screen at a small GUI scale) the two meet.
 */
public final class ConnectCancel {
    /** Vanilla's place for the status line, from the middle of the screen. */
    private static final int STATUS_FROM_MIDDLE = -50;
    /** From the top of the status line to the top of Cancel: the line and a clear gap. */
    private static final int BELOW_STATUS = 24;

    private ConnectCancel() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ConnectCancel::place);
    }

    private static void place(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ConnectScreen screen)) return;
        int lowest = screen.height / 2 + STATUS_FROM_MIDDLE + BELOW_STATUS;
        for (GuiEventListener child : event.getListenersList()) {
            if (child instanceof Button cancel) cancel.setY(Math.max(cancel.getY(), lowest));
        }
    }
}
