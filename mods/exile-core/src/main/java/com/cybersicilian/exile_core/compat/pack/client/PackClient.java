package com.cybersicilian.exile_core.compat.pack.client;

import com.cybersicilian.exile_core.compat.pack.PackHosting;
import com.cybersicilian.exile_core.compat.pack.PackInventoryMenu;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;

/**
 * The client side of a worn backpack hosting the inventory: its screen, an inventory view ({@link InventoryViews}), so
 * the name plate and the nearby-storage sheet come with it. Loaded only with Sophisticated Backpacks.
 */
public final class PackClient {
    private PackClient() {}

    /** Right of the panel: the vanity strip, and below it Sophisticated's settings tabs (24 wide). */
    private static final int SETTINGS = 24, RIGHT_INSET = Math.max(SETTINGS, VanityLayout.STRIP_WIDTH);

    public static void init(IEventBus modBus) {
        InventoryViews.register(s -> s instanceof PackInventoryScreen, RIGHT_INSET, 1,
                PackInventoryScreen.BAND, s -> ((PackInventoryScreen) s).left(),
                s -> InventoryViews.Shelf.below(((PackInventoryScreen) s).strip(), SETTINGS));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.<BackpackContainer, PackInventoryScreen>register(PackHosting.MENU.get(),
                (menu, inv, title) -> new PackInventoryScreen((PackInventoryMenu) menu, inv, title)));
    }
}
