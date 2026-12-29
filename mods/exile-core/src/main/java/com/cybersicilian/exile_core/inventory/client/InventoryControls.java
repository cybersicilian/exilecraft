package com.cybersicilian.exile_core.inventory.client;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.inventory.ExileInventory;
import com.cybersicilian.exile_core.inventory.HandGrid;
import com.cybersicilian.exile_core.ui.client.KitButton;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The inventory's own controls and indicators, the same on every inventory screen (Exile's, and a worn backpack's):
 * sort your open rows, return your own grid's things to your rows, and the work on your grid's result. Controls are
 * {@link KitButton}s, brass studs with engraved marks named by their tooltips. While the result is being worked by
 * hand, the arrow fills with brass ({@link #workArrow}), the result shows faded under a parchment veil
 * ({@link #workVeil}), and hovering it says how long is left ({@link #workTooltip}). A crafting stump works at once.
 */
public final class InventoryControls {
    /** The eye's room left of an accessory place, in the column's frame: an eye and a pixel either side. */
    public static final int GUTTER = KitButton.SMALL + 2;
    /** The return-grid stud's x past the arrow's left edge: centred under it, beside the grid's last row. */
    public static final int UNDER_ARROW = (16 - KitButton.SIZE) / 2;
    /** The arrow between your grid and its result, 16 x 13, over the panel's own arrow. */
    private static final String[] ARROW = {
            "................",
            ".........##.....",
            ".........###....",
            ".........####...",
            ".........#####..",
            "###############.",
            "################",
            "###############.",
            ".........#####..",
            ".........####...",
            ".........###....",
            ".........##.....",
            "................"};
    private static final int ARROW_W = 16, VEIL = DuskArt.argb(Dusk.PANEL, 0xA8), ABOVE_ITEMS = 300;

    private InventoryControls() {}

    /** Sorts your open rows on the server (locked rows and the hotbar stay as they are). */
    public static KitButton sort(int x, int y) {
        return new KitButton(x, y, HudGlyph.SORT, Component.translatable("exile_core.inventory.sort"),
                () -> PacketDistributor.sendToServer(new ExileInventory.Sort()));
    }

    /** Shift-clicks each of your own grid's filled cells, so its things go back to your rows. */
    public static KitButton clearGrid(int x, int y, AbstractContainerMenu menu, HandGrid.Host host) {
        return new KitButton(x, y, HudGlyph.EMPTY_GRID, Component.translatable("exile_core.inventory.clear_grid"), () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode == null || mc.player == null) return;
            for (Slot cell : host.handCells()) {
                if (cell.hasItem()) mc.gameMode.handleInventoryMouseClick(menu.containerId, cell.index, 0, ClickType.QUICK_MOVE, mc.player);
            }
        });
    }

    /** True while the result lies in your grid but is still being worked. */
    public static boolean working(HandGrid.Host host) {
        return host.handResult().hasItem() && !host.handGrid().ready();
    }

    /** The arrow at x, y (screen pixels) fills with gilt from the left as the work goes; full and bright when done. */
    public static void workArrow(GuiGraphics g, int x, int y, HandGrid.Host host) {
        if (!host.handResult().hasItem()) return;
        float done = host.handGrid().progress();
        int filled = Math.round(ARROW_W * done), ink = done >= 1 ? DuskArt.opaque(Dusk.GILT_HI) : DuskArt.opaque(Dusk.GILT);
        for (int j = 0; j < ARROW.length; j++) {
            String row = ARROW[j];
            for (int i = 0; i < filled; i++) if (row.charAt(i) == '#') g.fill(x + i, y + j, x + i + 1, y + j + 1, ink);
        }
    }

    /** Over a slot just drawn (menu-local x, y, as in {@code renderSlot}): the result shows faded while it's worked. */
    public static void workVeil(GuiGraphics g, Slot slot, HandGrid.Host host) {
        if (slot != host.handResult() || !working(host)) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, ABOVE_ITEMS);
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, VEIL);
        g.pose().popPose();
    }

    /**
     * The result's tooltip while it's worked: the item's own lines, then how long is left of how long, and that a
     * crafting stump makes it at once. Null when the hovered slot isn't the worked result (the screen's own then).
     */
    @Nullable
    public static List<Component> workTooltip(@Nullable Slot hovered, ItemStack carried, HandGrid.Host host,
            Function<ItemStack, List<Component>> itemLines) {
        // Ordinary slots belong to the parent screen. Don't run every mod's tooltip hooks twice, or at all during a drag.
        if (hovered == null || !carried.isEmpty() || hovered != host.handResult() || !working(host)) return null;
        HandGrid grid = host.handGrid();
        List<Component> lines = new ArrayList<>(itemLines.apply(hovered.getItem()));
        lines.add(Component.translatable("exile_core.inventory.working", seconds(grid.ticksLeft()), seconds(grid.ticksNeeded()))
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("exile_core.inventory.working_stump").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20f);
    }
}
