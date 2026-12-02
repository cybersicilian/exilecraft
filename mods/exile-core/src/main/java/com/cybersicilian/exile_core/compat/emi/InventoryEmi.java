package com.cybersicilian.exile_core.compat.emi;

import com.cybersicilian.exile_core.inventory.ExileInventory;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.inventory.client.ExileInventoryScreen;
import com.cybersicilian.exile_core.ui.client.BuffTray;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.widget.Bounds;
import java.util.function.Consumer;
import net.minecraft.client.renderer.Rect2i;
import net.neoforged.fml.ModList;

/**
 * The inventory screens in EMI (#401): EMI's side panels keep clear of what stands outside each panel (the accessory
 * column, the vanity strip, the buff tray; with a backpack worn, the body band, the rail and Sophisticated's upgrade column and tabs too,
 * {@link PackEmi}), and EMI's "+" fills your own grid within its ring ({@link OwnGridHandler}).
 */
final class InventoryEmi {
    private InventoryEmi() {}

    static void register(EmiRegistry r) {
        r.addExclusionArea(ExileInventoryScreen.class, (screen, out) -> {
            add(screen.column(), out);
            add(screen.strip(), out);
        });
        r.addGenericExclusionArea((screen, out) -> add(BuffTray.area(screen), out));
        // your rows, the hotbar and the worn pack's rows: everything between the offhand and the accessories
        r.addRecipeHandler(ExileInventory.MENU.get(), new OwnGridHandler<ExileInventoryMenu>(
                m -> m.slots.subList(ExileInventoryMenu.OWN, Math.min(m.slots.size(), ExileInventoryMenu.ACCESSORIES))));
        if (ModList.get().isLoaded("sophisticatedbackpacks")) PackEmi.register(r);
    }

    static void add(Rect2i rect, Consumer<Bounds> out) {
        if (rect != null) out.accept(new Bounds(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight()));
    }
}
