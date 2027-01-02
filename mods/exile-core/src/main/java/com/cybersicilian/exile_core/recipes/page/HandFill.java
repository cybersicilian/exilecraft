package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.inventory.CarriedSlots;
import com.cybersicilian.exile_core.storage.nearby.GridTopUp;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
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
 * hand would make. Only recipes assigned to the hand grid get a fill action. Check the diagram against
 * the same physical dimensions before indexing slots.
 */
final class HandFill implements Leaf.Fill {
    /** A stack's worth at the most: the grid makes one at a time. */
    private static final int MOST = 64;

    private final AbstractContainerMenu menu;
    private final HandGrid.Host host;
    private final List<Slot> carried;
    private final int[] cells;
    private final List<Things> inputs;
    private final GridPlan plan;

    private HandFill(AbstractContainerMenu menu, HandGrid.Host host, List<Slot> carried, int[] cells, List<Things> inputs) {
        this.menu = menu;
        this.host = host;
        this.carried = carried;
        this.cells = cells;
        this.inputs = inputs;
        this.plan = plan(MOST);
    }

    static Leaf.Fill of(AbstractContainerScreen<?> screen, int[] cells, List<Things> inputs) {
        return screen.getMenu() instanceof HandGrid.Host host && host instanceof CarriedSlots from
                && cells.length == inputs.size() && fits(cells)
                ? new HandFill(screen.getMenu(), host, from.carriedSlots(), cells, inputs) : null;
    }

    static boolean fits(int[] cells) {
        int occupied = 0;
        for (int cell : cells) {
            if (cell < 0 || cell >= HandGrid.SIZE * HandGrid.SIZE || (occupied & (1 << cell)) != 0) return false;
            occupied |= 1 << cell;
        }
        return occupied != 0;
    }

    @Override
    public boolean ready() { return plan.sets() > 0; }

    @Override
    public List<Component> why() {
        return plan.sets() > 0 ? List.of() : List.of(Paper.tr("fill.missing"));
    }

    @Override
    public void go(boolean most) {
        var order = most ? plan : plan(1);
        if (order.sets() == 0 || !menu.getCarried().isEmpty()) return;
        for (Slot cell : host.handCells()) if (cell.hasItem()) click(cell, 0, ClickType.QUICK_MOVE);
        if (host.handCells().stream().anyMatch(Slot::hasItem)) return;
        var missing = new ArrayList<GridTopUp.Cell>();
        for (int i = 0; i < cells.length; i++) {
            Slot target = host.handCells().get(cells[i]);
            String key = order.choices().get(i);
            lay(key, target, order.sets());
            if (target.getItem().getCount() < order.sets()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                if (id != null) missing.add(new GridTopUp.Cell(cells[i], id, order.sets()));
            }
        }
        if (!missing.isEmpty()) PacketDistributor.sendToServer(new GridTopUp(menu.containerId, missing));
    }

    private void lay(String key, Slot cell, int n) {
        for (Slot from : sources()) {
            if (n <= 0) return;
            if (!ItemThing.of(from.getItem()).key().equals(key) || !cell.mayPlace(from.getItem())) continue;
            if (cell.hasItem() && !net.minecraft.world.item.ItemStack.isSameItemSameComponents(cell.getItem(), from.getItem())) continue;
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

    private GridPlan plan(int max) {
        List<Slot> from = new ArrayList<>(sources());
        host.handCells().stream().filter(Slot::hasItem).forEach(from::add);
        Map<String, Integer> carried = new HashMap<>(), nearby = new HashMap<>(), limits = new HashMap<>();
        for (var slot : from) {
            var item = ItemThing.of(slot.getItem());
            carried.merge(item.key(), slot.getItem().getCount(), Integer::sum);
            limits.put(item.key(), slot.getItem().getMaxStackSize());
        }
        var stock = NearbyPanel.supplies();
        List<List<String>> options = new ArrayList<>();
        for (var input : inputs) {
            var keys = new ArrayList<String>();
            for (var option : input.options()) {
                if (!(option instanceof ItemThing item)) continue;
                if (item.key().equals(item.family()) && stock.containsKey(item.id())) {
                    nearby.put(item.key(), (int) Math.min(MOST * cells.length, stock.get(item.id())));
                    limits.put(item.key(), item.stack().getMaxStackSize());
                }
                if (limits.containsKey(item.key())) keys.add(item.key());
            }
            options.add(keys);
        }
        return GridPlan.choose(options, carried, nearby, limits, max);
    }
}
