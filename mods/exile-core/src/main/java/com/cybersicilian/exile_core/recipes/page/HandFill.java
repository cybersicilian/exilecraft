package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.inventory.CarriedSlots;
import com.cybersicilian.exile_core.inventory.HandGrid;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;

/**
 * Lays a recipe's things out on your own 3x3 grid, in whichever menu hosts it ({@link HandGrid.Host}), by the clicks a
 * hand would make. Only a page your own grid can make ({@link StationPages.OwnGrid}) has one, and it is ready only while
 * its cells lie inside your ring, so the Ledger never offers what the grid would refuse.
 */
final class HandFill implements Leaf.Fill {
    /** A stack's worth at the most: the grid makes one at a time. */
    private static final int MOST = 64;

    private final AbstractContainerMenu menu;
    private final HandGrid.Host host;
    private final List<Slot> carried;
    private final int[] cells;
    private final List<Things> inputs;
    private final boolean reach;
    private final int makes;

    private HandFill(AbstractContainerMenu menu, HandGrid.Host host, List<Slot> carried, int[] cells, List<Things> inputs) {
        this.menu = menu;
        this.host = host;
        this.carried = carried;
        this.cells = cells;
        this.inputs = inputs;
        this.reach = fits(cells, host.handGrid().ringNow());
        this.makes = reach ? makes() : 0;
    }

    static Leaf.Fill of(AbstractContainerScreen<?> screen, int[] cells, List<Things> inputs) {
        return screen.getMenu() instanceof HandGrid.Host host && host instanceof CarriedSlots from
                ? new HandFill(screen.getMenu(), host, from.carriedSlots(), cells, inputs) : null;
    }

    /** Whether every cell lies inside ring {@code ring}. */
    static boolean fits(int[] cells, int ring) {
        for (int i : cells) if (CraftGrid.ringOf(i / HandGrid.SIZE, i % HandGrid.SIZE) > ring) return false;
        return true;
    }

    @Override
    public boolean ready() { return makes > 0; }

    @Override
    public List<Component> why() {
        if (!reach) return List.of(Paper.tr(host.handResult().isActive() ? "fill.ring" : "hand.tip"));
        return makes > 0 ? List.of() : List.of(Paper.tr("fill.missing"));
    }

    @Override
    public void go(boolean most) {
        for (Slot cell : host.handCells()) if (cell.hasItem()) click(cell, 0, ClickType.QUICK_MOVE);
        int n = most ? makes : 1;
        for (int i = 0; i < cells.length; i++) lay(inputs.get(i), host.handCells().get(cells[i]), n);
    }

    private void lay(Things what, Slot cell, int n) {
        for (Slot from : sources()) {
            if (n <= 0) return;
            if (!does(what, from)) continue;
            int have = from.getItem().getCount();
            click(from, 0, ClickType.PICKUP);
            if (have <= n) {
                click(cell, 0, ClickType.PICKUP);
                n -= have;
            } else {
                for (; n > 0; n--) click(cell, 1, ClickType.PICKUP);
            }
            if (!menu.getCarried().isEmpty()) click(from, 0, ClickType.PICKUP);
        }
    }

    private void click(Slot slot, int button, ClickType type) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, button, type, mc.player);
    }

    private List<Slot> sources() {
        return carried.stream().filter(s -> s.isActive() && s.hasItem() && s.mayPickup(Minecraft.getInstance().player)).toList();
    }

    private static boolean does(Things what, Slot from) { return what.takes(ItemThing.of(from.getItem())); }

    /** How many times over the carried things, and what already lies in the grid, make the recipe. */
    private int makes() {
        List<Slot> from = new ArrayList<>(sources());
        host.handCells().stream().filter(Slot::hasItem).forEach(from::add);
        Map<Slot, Integer> left = new HashMap<>();
        from.forEach(s -> left.put(s, s.getItem().getCount()));
        for (int n = 0; n < MOST; n++) {
            for (Things what : inputs) {
                Slot use = from.stream().filter(s -> left.get(s) > 0 && does(what, s)).findFirst().orElse(null);
                if (use == null) return n;
                left.merge(use, -1, Integer::sum);
            }
        }
        return MOST;
    }
}
