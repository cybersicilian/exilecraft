package com.cybersicilian.exile_core.compat.pack;

import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BodySlots;
import com.cybersicilian.exile_core.inventory.CarriedSlots;
import com.cybersicilian.exile_core.inventory.HandGrid;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

/**
 * The inventory when a Sophisticated backpack is on your back: the backpack's own menu (its storage, scrolled when
 * large; its upgrade slots, upgrade tabs, sort and settings, all native), with the body added as its extra slots, so
 * the inventory still holds everything at once: your own 3x3 grid ({@link HandGrid}), armour and offhand
 * ({@link BodySlots}), the accessory column ({@link AccessorySlots}), the vanity places and their dyes ({@link
 * Vanity#slots}), and your own rows, locked ones blocked.
 *
 * <p>Sophisticated builds its slots inside its constructor and rebuilds them whenever an upgrade changes, always
 * through {@link #initSlotsAndContainers}; the body is built there the first time (so its fields have no initialisers,
 * which would reset them after the super constructor) and handed back on every rebuild. Extra slots carry no
 * position: {@code PackInventoryScreen} places them, since where the band sits depends on the storage rows shown.
 */
public final class PackInventoryMenu extends BackpackContainer implements HandGrid.Host, CarriedSlots {
    /** The worn pack's context: the Curios back slot, opened as the inventory (not "from the inventory"). */
    public static BackpackContext worn() {
        return new BackpackContext.Item(PackHosting.CURIOS_HANDLER, PackHosting.BACK, 0);
    }

    private static final ThreadLocal<List<AccessorySlots.Place>> COLUMN = new ThreadLocal<>();

    private List<AccessorySlots.Place> column;
    private HandGrid grid;
    private List<Slot> body;
    private Slot result;
    /** The vanity places, then their dyes: the body's last slots. */
    private List<Slot> vanity;
    /** Which column place each accessory slot stands in. */
    private int[] places;
    private boolean bulk;

    public PackInventoryMenu(int id, Player player, BackpackContext context, List<AccessorySlots.Place> column) {
        super(id, stash(player, column), context);
        COLUMN.remove();
        grid.dataSlots().forEach(this::addDataSlot);
        grid.tick();
    }

    /** The client's menu: the column first, then Sophisticated's context. */
    public static PackInventoryMenu fromBuffer(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        List<AccessorySlots.Place> column = AccessorySlots.Place.LIST.decode(buf);
        return new PackInventoryMenu(id, inv.player, BackpackContext.fromBuffer(buf, inv.player.level()), column);
    }

    private static Player stash(Player player, List<AccessorySlots.Place> column) {
        COLUMN.set(List.copyOf(column));
        return player;
    }

    @Override
    public MenuType<?> getType() { return PackHosting.MENU.get(); }

    @Override
    protected void initSlotsAndContainers(Player player, int storageItemSlotIndex, boolean lockStorageItemSlot, List<Slot> extra) {
        if (body == null) buildBody(player);
        super.initSlotsAndContainers(player, storageItemSlotIndex, lockStorageItemSlot, body);
    }

    /** Result, the nine cells, armour head to feet, offhand, the open accessories, then the vanity, in that order. */
    private void buildBody(Player player) {
        column = COLUMN.get();
        grid = new HandGrid(this, player);
        body = new ArrayList<>();
        Inventory inv = player.getInventory();
        result = grid.resultSlot(0, 0);
        body.add(result);
        for (int r = 0; r < HandGrid.SIZE; r++) {
            for (int c = 0; c < HandGrid.SIZE; c++) body.add(grid.cell(r, c, 0, 0, () -> bulk));
        }
        for (int k = 0; k < BodySlots.ARMOUR_SLOTS; k++) body.add(BodySlots.armour(inv, k, 0, 0));
        body.add(BodySlots.offhand(inv, 0, 0, () -> bulk));
        List<Integer> at = new ArrayList<>();
        for (int n = 0; n < column.size(); n++) {
            Slot slot = AccessorySlots.slot(player, column.get(n), 0, 0);
            if (slot == null) continue;
            body.add(slot);
            at.add(n);
        }
        places = at.stream().mapToInt(Integer::intValue).toArray();
        vanity = Vanity.slots(player, VanityLayout.UNPLACED, () -> bulk);   // shut while Sophisticated shift-clicks
        body.addAll(vanity);
    }

    /** Your own rows, in Sophisticated's order (9-35, then the hotbar); locked rows stay, blocked. */
    @Override
    protected void addPlayerInventorySlots(Inventory inv, int storageItemSlotIndex, boolean lockStorageItemSlot) {
        for (int i = 9; i < 36; i++) addSlot(BodySlots.own(inv, i, 0, 0));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 0, 0));
    }

    @Override
    public List<Slot> getExtraSlots() { return body; }

    /** The body's slots, in {@link #buildBody}'s order. */
    public static final int CELLS = 1, ARMOUR = CELLS + HandGrid.SIZE * HandGrid.SIZE, OFFHAND = ARMOUR + BodySlots.ARMOUR_SLOTS,
            ACCESSORIES = OFFHAND + 1;

    public List<AccessorySlots.Place> column() { return column; }

    /** The column place of accessory slot {@code k} (body index {@code ACCESSORIES + k}). */
    public int placeOf(int k) { return places[k]; }

    public int accessories() { return places.length; }

    /** The vanity places, then their dyes (the screen places them). */
    public List<Slot> vanity() { return vanity; }

    public int handRing() { return grid.ringNow(); }

    @Override
    public HandGrid handGrid() { return grid; }

    @Override
    public Slot handResult() { return result; }

    @Override
    public List<Slot> handCells() { return body.subList(CELLS, ARMOUR); }

    /** The backpack's storage, then your rows and the hotbar: Sophisticated's slot order. */
    @Override
    public List<Slot> carriedSlots() { return slots.subList(0, getNumberOfStorageInventorySlots() + 36); }

    @Override
    public void broadcastChanges() {
        grid.tick();
        super.broadcastChanges();
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (type == ClickType.QUICK_CRAFT && getQuickcraftHeader(button) == 2) {
            grid.batch(() -> super.clicked(slot, button, type, player));
        } else {
            super.clicked(slot, button, type, player);
        }
    }

    @Override
    public void slotsChanged(Container container) {
        if (grid != null && grid.owns(container)) grid.update(result.index);
        else super.slotsChanged(container);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        grid.removed(player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !grid.isResult(slot) && !(slot.container instanceof VanityContainer) && super.canTakeItemForPickAll(stack, slot);
    }

    /**
     * Shift-click: the result goes to your rows, crafting as vanilla's grid does; the vanity places and dyes move as in
     * every inventory ({@link Vanity#quickMove}, your rows and hotbar the bag); anything else moves Sophisticated's way
     * (your rows, the body's slots, the open tab, storage), with the grid, the offhand and the vanity shut so they don't
     * swallow it. Armour and accessories still take what fits them.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (slot == result) return craftOut(player);
        int own = getNumberOfStorageInventorySlots();
        ItemStack look = Vanity.quickMove(slot, index >= own && index < own + 36, vanity, s -> moveItemStackTo(s, own, own + 36, false));
        if (look != null) return look;
        bulk = true;
        try {
            return super.quickMoveStack(player, index);
        } finally {
            bulk = false;
        }
    }

    /**
     * Sophisticated scans extra slots backwards. Scan our body in display order, as the ordinary inventory does,
     * so an empty hod gets building blocks before an empty ammo slot takes them as sling ammunition.
     */
    @Override
    protected boolean mergeItemStack(Slot source, ItemStack stack, int from, int to, boolean reverse, boolean oneStack) {
        boolean intoBody = bulk && from == result.index && to == from + body.size();
        return super.mergeItemStack(source, stack, from, to, reverse && !intoBody, oneStack);
    }

    private ItemStack craftOut(Player player) {
        if (!result.hasItem() || !result.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = result.getItem();
        ItemStack before = stack.copy();
        stack.getItem().onCraftedBy(stack, player.level(), player);
        int own = getNumberOfStorageInventorySlots();
        if (!moveItemStackTo(stack, own, own + 36, true)) return ItemStack.EMPTY;
        result.onQuickCraft(stack, before);
        if (stack.isEmpty()) result.setByPlayer(ItemStack.EMPTY, before);
        else result.setChanged();
        if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
        result.onTake(player, stack);
        return before;
    }
}
