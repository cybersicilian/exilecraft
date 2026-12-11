package com.cybersicilian.exile_core.loot.find;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A find's menu: a chest's three rows over the player's own share, and every one of them take-only, for clicks, drags,
 * number keys and shift-clicks alike. The client builds the same menu, so it never predicts a deposit the server
 * would refuse. Shown with vanilla's chest screen.
 */
public final class FindMenu extends ChestMenu {
    public static final int ROWS = 3;

    /** The client's copy. */
    public FindMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(ROWS * 9));
    }

    /** The server's menu over a player's share. */
    public FindMenu(int id, Inventory inventory, Container share) {
        super(Finds.MENU.get(), id, inventory, share, ROWS);
    }

    /** Every slot of the share refuses what is offered (the player's own slots stay as they are). */
    @Override
    protected Slot addSlot(Slot slot) {
        if (!(slot.container instanceof Inventory)) {
            slot = new TakeOnly(slot.container, slot.getContainerSlot(), slot.x, slot.y);
        }
        return super.addSlot(slot);
    }

    /** Shift-clicking takes out of the share; from the player's own slots it moves nothing in. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return index < ROWS * 9 ? super.quickMoveStack(player, index) : ItemStack.EMPTY;
    }

    private static final class TakeOnly extends Slot {
        TakeOnly(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}
