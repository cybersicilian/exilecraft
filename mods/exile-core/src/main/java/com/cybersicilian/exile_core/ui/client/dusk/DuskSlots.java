package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The same 16-pixel item in an 18-pixel well in a container and on a machine. Coordinates name the item. */
public final class DuskSlots {
    public static final int PITCH = 18;
    private static final List<Predicate<AbstractContainerScreen<?>>> STATIONS = new CopyOnWriteArrayList<>();

    private DuskSlots() {}

    /** Opt in a native screen that assembles its own slots from multiple textures. */
    public static void register(Predicate<AbstractContainerScreen<?>> test) { STATIONS.add(test); }

    /** Called after the screen has positioned, culled and unwrapped its visible slots, before vanilla draws the stack. */
    public static void background(AbstractContainerScreen<?> screen, GuiGraphics g, Slot slot) {
        for (var test : STATIONS) {
            if (!test.test(screen)) continue;
            // Table patterns and the outlines for the selected tool may already be painted into the background.
            boolean preserve = !slot.hasItem() && (!(slot.container instanceof Inventory) || slot.getNoItemIcon() != null);
            well(g, slot.x, slot.y, preserve);
            return;
        }
    }

    public static void well(GuiGraphics g, int x, int y, boolean preserve) {
        if (preserve) DuskArt.box(g, x - 1, y - 1, PITCH, PITCH, DuskArt.opaque(Dusk.SLOT_EDGE));
        else DuskArt.slot(g, x - 1, y - 1, PITCH, PITCH);
    }

    /** Keep the stack intact for modifier layers, rarity pips, durability, charge and custom counts. */
    public static void stack(GuiGraphics g, Font font, int x, int y, ItemStack stack, boolean selected, boolean lit) {
        well(g, x, y, false);
        contents(g, font, x, y, stack);
        if (lit || selected) DuskArt.box(g, x - 1, y - 1, PITCH, PITCH, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.GILT));
        if (selected) {
            int ink = DuskArt.opaque(Dusk.GILT_HI);
            g.fill(x + 5, y - 1, x + 11, y, ink);
            g.fill(x + 6, y, x + 10, y + 1, ink);
            g.fill(x + 7, y + 1, x + 9, y + 2, ink);
        }
    }

    /** Also used in shaped wells with their own rims. Keep the original native stack for every layer. */
    public static void contents(GuiGraphics g, Font font, int x, int y, ItemStack stack) {
        contents(g, font, x, y, stack, null);
    }

    /** A buffer with its own capacity reading can suppress the native count without changing its stack. */
    public static void contents(GuiGraphics g, Font font, int x, int y, ItemStack stack, @javax.annotation.Nullable String count) {
        if (stack.isEmpty()) return;
        ItemRank.glow(g, stack, x, y);
        g.renderItem(stack, x, y);
        if (count == null) g.renderItemDecorations(font, stack, x, y);
        else g.renderItemDecorations(font, stack, x, y, count);
    }
}
