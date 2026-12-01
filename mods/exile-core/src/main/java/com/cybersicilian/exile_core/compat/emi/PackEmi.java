package com.cybersicilian.exile_core.compat.emi;

import com.cybersicilian.exile_core.compat.pack.PackHosting;
import com.cybersicilian.exile_core.compat.pack.PackInventoryMenu;
import com.cybersicilian.exile_core.compat.pack.client.PackInventoryScreen;
import dev.emi.emi.api.EmiRegistry;

/**
 * The inventory a worn backpack hosts, in EMI. Sophisticated registers its exclusion areas for {@code BackpackScreen}
 * itself, and EMI matches the exact class, so our subclass names them again: the upgrade column, the settings tabs and
 * the sort buttons, plus our band, accessory rail and vanity strip. Loaded only with Sophisticated Backpacks.
 */
final class PackEmi {
    private PackEmi() {}

    static void register(EmiRegistry r) {
        r.addExclusionArea(PackInventoryScreen.class, (screen, out) -> {
            InventoryEmi.add(screen.band(), out);
            InventoryEmi.add(screen.rail(), out);
            InventoryEmi.add(screen.strip(), out);
            screen.getUpgradeSlotsRectangle().ifPresent(rect -> InventoryEmi.add(rect, out));
            screen.getUpgradeSettingsControl().getTabRectangles().forEach(rect -> InventoryEmi.add(rect, out));
            screen.getSortButtonsRectangle().ifPresent(rect -> InventoryEmi.add(rect, out));
        });
        // the backpack's storage, then your rows and the hotbar: Sophisticated's slot order
        r.addRecipeHandler(PackHosting.MENU.get(), new OwnGridHandler<PackInventoryMenu>(
                m -> m.slots.subList(0, m.getNumberOfStorageInventorySlots() + 36)));
    }
}
