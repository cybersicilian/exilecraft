package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.client.prep.WaitPanel;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Keeps Cancel under the status panel on the connecting screen ({@link WaitPanel}, drawn by
 * {@code mixin.prep.ConnectScreenPanelMixin}). Vanilla puts Cancel at {@code height / 4 + 132}, so in a tall window (a
 * big screen at a small GUI scale) the two would meet.
 */
public final class ConnectCancel {
    /** From the panel's bottom edge to the top of Cancel. */
    private static final int BELOW_PANEL = 8;

    private ConnectCancel() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ConnectCancel::place);
    }

    private static void place(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ConnectScreen screen)) return;
        int lowest = WaitPanel.bottom(screen.height) + BELOW_PANEL;
        for (GuiEventListener child : event.getListenersList()) {
            if (child instanceof Button cancel) cancel.setY(Math.max(cancel.getY(), lowest));
        }
    }
}
