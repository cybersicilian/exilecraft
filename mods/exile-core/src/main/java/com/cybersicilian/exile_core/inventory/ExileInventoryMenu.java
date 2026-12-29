package com.cybersicilian.exile_core.inventory;

import static com.cybersicilian.exile_core.inventory.InventoryLayout.*;

import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * The player's inventory as the pack has it: every slot you can carry, at once (design bible: Inventory). Your own
 * 3x3 grid, armour, offhand, your own three rows and the hotbar, the worn pack's rows (up to 36 more, {@link
 * PackRows}), the accessory column ({@link AccessorySlots}), and last the vanity places and their dyes ({@link
 * Vanity#slots}, in the strip right of the panel). Slots the player doesn't have yet are inactive: grid cells past
 * your ring ({@link HandGrid}), which the screen draws blocked, and own rows not open yet ({@link BodySlots}) and pack
 * rows past the worn pack, which it closes up over ({@link InventoryRows}: the screen places the rows and the column);
 * blocked accessory places have no slot. Opened in place of
 * vanilla's inventory ({@link ExileInventory#open}), unless the worn pack hosts the inventory in its own menu (a
 * Sophisticated backpack, {@code compat/pack}); vanilla's menu stays the player's own.
 */
public final class ExileInventoryMenu extends AbstractContainerMenu implements HandGrid.Host, CarriedSlots {
    public static final int RESULT = 0, CRAFT = 1, ARMOR = 10, OFFHAND = 14, OWN = 15, HOTBAR = 42, PACK = 51;
    public static final int ACCESSORIES = PACK + PackRows.MAX;

    private final Player player;
    private final HandGrid grid;
    private final WornPack worn;
    private final List<AccessorySlots.Place> column;
    /** Which column place each accessory slot stands in. */
    private final int[] places;
    /** The vanity places, then their dyes: the menu's last slots. */
    private final List<Slot> vanity;
    /** Open pack slots: computed on the server, synced to the client's screen. */
    private final DataSlot packSize = DataSlot.standalone();

    /** The server's menu, with the column it sent to the client. */
    public ExileInventoryMenu(int id, Inventory inv, List<AccessorySlots.Place> column) {
        super(ExileInventory.MENU.get(), id);
        this.player = inv.player;
        this.grid = new HandGrid(this, player);
        this.column = List.copyOf(column);
        worn = player.level().isClientSide ? null : new WornPack(player);
        IItemHandlerModifiable pack = worn == null ? new ItemStackHandler(PackRows.MAX) : worn;
        addSlot(grid.resultSlot(RESULT_X, RESULT_Y));
        for (int r = 0; r < CRAFT_SIZE; r++) {
            for (int c = 0; c < CRAFT_SIZE; c++) addSlot(grid.cell(r, c, CRAFT_X + c * SLOT, CRAFT_Y + r * SLOT, () -> false));
        }
        for (int k = 0; k < BodySlots.ARMOUR_SLOTS; k++) addSlot(BodySlots.armour(inv, k, ARMOR_X, ARMOR_Y + k * SLOT));
        addSlot(BodySlots.offhand(inv, OFFHAND_X, OFFHAND_Y, () -> false));
        for (int i = 9; i < 36; i++) addSlot(BodySlots.own(inv, i, LEFT + (i % 9) * SLOT, InventoryRows.FULL.ownY(i)));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, LEFT + c * SLOT, HOTBAR_Y));
        for (int i = 0; i < PackRows.MAX; i++) addSlot(new PackSlot(pack, i));
        IntStream.Builder at = IntStream.builder();
        for (int n = 0; n < this.column.size(); n++) {
            Slot slot = AccessorySlots.slot(player, this.column.get(n), InventoryRows.FULL.columnX(n), InventoryRows.FULL.columnY(n));
            if (slot == null) continue;
            addSlot(slot);
            at.add(n);
        }
        places = at.build().toArray();
        vanity = Vanity.slots(player, VANITY);
        vanity.forEach(this::addSlot);
        addDataSlot(packSize);
        grid.dataSlots().forEach(this::addDataSlot);
        measure();
    }

    /** The client's menu, built from what the server sent. */
    public ExileInventoryMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, AccessorySlots.Place.LIST.decode(buf));
    }

    /** The accessory column, open and blocked places, top to bottom. */
    public List<AccessorySlots.Place> column() { return column; }

    /** Accessory slots (from {@link #ACCESSORIES}), and the column place each stands in. */
    public int accessories() { return places.length; }

    public int placeOf(int k) { return places[k]; }

    /** Pack slots open now. */
    public int packSize() { return packSize.get(); }

    /** Your own grid's ring: the top-left {@code ring x ring} cells are yours, the rest show blocked. */
    public int handRing() { return grid.ringNow(); }

    @Override
    public HandGrid handGrid() { return grid; }

    @Override
    public Slot handResult() { return slots.get(RESULT); }

    @Override
    public List<Slot> handCells() { return slots.subList(CRAFT, CRAFT + CRAFT_SIZE * CRAFT_SIZE); }

    @Override
    public List<Slot> carriedSlots() { return slots.subList(OWN, Math.min(slots.size(), ACCESSORIES)); }

    /** Each server tick: the worn pack's slots, your own grid's ring and its work. */
    private void measure() {
        if (worn == null || !(player instanceof ServerPlayer)) return;
        packSize.set(worn.size());
        grid.tick();
    }

    @Override
    public void broadcastChanges() {
        if (worn == null) super.broadcastChanges();
        else worn.broadcast(() -> {
            measure();
            super.broadcastChanges();
        });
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
    public void slotsChanged(net.minecraft.world.Container container) {
        if (grid.owns(container)) grid.update(RESULT);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        grid.removed(p);
    }

    @Override
    public boolean stillValid(Player p) { return true; }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !grid.isResult(slot) && !(slot.container instanceof VanityContainer) && super.canTakeItemForPickAll(stack, slot);
    }

    /** Shift-click: the vanity places and dyes as in every inventory ({@link Vanity#quickMove}), your rows, hotbar and pack the bag. */
    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        ItemStack look = Vanity.quickMove(slot, index >= OWN && index < ACCESSORIES, vanity, s -> moveItemStackTo(s, OWN, ACCESSORIES, false));
        if (look != null) return look;
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index == RESULT) {
            if (!slot.mayPickup(p)) return ItemStack.EMPTY;   // still being worked
            stack.getItem().onCraftedBy(stack, p.level(), p);
            if (!move(stack, true, HOTBAR, PACK, OWN, HOTBAR, PACK, ACCESSORIES)) return ItemStack.EMPTY;
            slot.onQuickCraft(stack, before);
        } else if (index < OWN || index >= ACCESSORIES) {
            if (!move(stack, false, OWN, HOTBAR, HOTBAR, PACK, PACK, ACCESSORIES)) return ItemStack.EMPTY;
        } else if (!equip(stack)) {
            boolean moved = index < HOTBAR ? move(stack, false, PACK, ACCESSORIES, HOTBAR, PACK)
                    : index < PACK ? move(stack, false, OWN, HOTBAR, PACK, ACCESSORIES)
                    : move(stack, false, OWN, HOTBAR, HOTBAR, PACK);
            if (!moved) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY, before);
        else slot.setChanged();
        if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
        slot.onTake(p, stack);
        if (index == RESULT) p.drop(stack, false);
        return before;
    }

    /** Shift-click from your rows puts armour on, then an accessory in its slot (a backpack on the back). */
    private boolean equip(ItemStack stack) {
        int k = BodySlots.armourFor(player, stack);
        if (k >= 0) {
            int target = ARMOR + k;
            if (!slots.get(target).hasItem() && moveItemStackTo(stack, target, target + 1, false)) return true;
        }
        int looks = vanity.get(0).index;
        return looks > ACCESSORIES && moveItemStackTo(stack, ACCESSORIES, looks, false);
    }

    /** Moves into each [from, to) range in turn until the stack is gone; true when anything moved. */
    private boolean move(ItemStack stack, boolean reverse, int... ranges) {
        boolean moved = false;
        for (int i = 0; i + 1 < ranges.length && !stack.isEmpty(); i += 2) {
            moved |= moveItemStackTo(stack, ranges[i], ranges[i + 1], reverse);
        }
        return moved;
    }

    /** One of the pack's slots: usable while the worn pack has that many; a pack can't go in a pack. */
    private final class PackSlot extends SlotItemHandler {
        PackSlot(IItemHandlerModifiable pack, int i) { super(pack, i, packX(i), InventoryRows.FULL.packY(i)); }

        @Override
        public boolean isActive() { return getSlotIndex() < packSize.get(); }

        @Override
        public boolean mayPlace(ItemStack stack) { return isActive() && !PackRows.wornOnBack(stack) && super.mayPlace(stack); }

        @Override
        public boolean mayPickup(Player p) { return isActive() && super.mayPickup(p); }

        /** Vanilla grows and shrinks the stack a slot returns, then calls this: hand the result to the pack. */
        @Override
        public void setChanged() { ((IItemHandlerModifiable) getItemHandler()).setStackInSlot(getSlotIndex(), getItem()); }
    }
}
