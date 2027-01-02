package com.cybersicilian.exile_core.inventory.client;

import com.cybersicilian.exile_core.inventory.ExileInventory;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of the inventory: its screen, and the inventory key opening it in place of vanilla's (the server opens
 * the menu and sends the screen back). Creative keeps its own screen. It counts as the inventory for what sits on the
 * inventory ({@link InventoryViews}: the name plate, the nearby-storage sheet, which sits under the vanity strip).
 */
public final class InventoryClient {
    private InventoryClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(ExileInventory.MENU.get(), ExileInventoryScreen::new));
        // the vanity strip right of the panel; the eyes stand in the column's gutter
        InventoryViews.register(s -> s instanceof ExileInventoryScreen, VanityLayout.STRIP_WIDTH, 1, 0,
                s -> ((ExileInventoryScreen) s).left(),
                s -> InventoryViews.Shelf.below(((ExileInventoryScreen) s).strip(), 0));
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof InventoryScreen && openInstead()) e.setCanceled(true);
        });
    }

    /** Asks the server for the inventory instead of a screen about to open; false when this player keeps vanilla's. */
    public static boolean openInstead() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isCreative() || player.isSpectator() || player.connection == null) return false;
        PacketDistributor.sendToServer(new ExileInventory.Open());
        NearbyPanel.prefetch();
        return true;
    }
}
