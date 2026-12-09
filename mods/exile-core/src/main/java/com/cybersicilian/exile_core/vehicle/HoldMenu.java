package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A vehicle's hold: its slots in rows of nine and a weight it may not pass ({@link Loads}). Every slot takes only what
 * still fits under the weight, for clicks, drags and shift-clicks alike; the client builds the same menu from the rows
 * and capacity it is sent, so it predicts what the server allows. The screen shows the load as a gauge.
 */
public final class HoldMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ExileCore.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<HoldMenu>> TYPE =
            MENUS.register("hold", () -> IMenuTypeExtension.create(HoldMenu::new));

    private final Container hold;
    private final int rows;
    private final float capacity;

    /** The server's menu over a vehicle's container. */
    public HoldMenu(int id, Inventory inventory, Container hold, int rows, float capacity) {
        super(TYPE.get(), id);
        this.hold = hold;
        this.rows = rows;
        this.capacity = capacity;
        hold.startOpen(inventory.player);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < 9; c++) addSlot(new LoadSlot(r * 9 + c, 8 + c * 18, 18 + r * 18));
        }
        int top = (rows - 4) * 18;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, c + r * 9 + 9, 8 + c * 18, 103 + r * 18 + top));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, c, 8 + c * 18, 161 + top));
    }

    /** The client's copy, from what {@link #open} wrote. */
    private HoldMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readVarInt(), buf.readFloat());
    }

    private HoldMenu(int id, Inventory inventory, int rows, float capacity) {
        this(id, inventory, new SimpleContainer(rows * 9), rows, capacity);
    }

    public static void init(IEventBus modBus) {
        MENUS.register(modBus);
    }

    /** Opens a hold of {@code slots} (a multiple of nine) and {@code capacity} over {@code hold} for the player. */
    public static void open(ServerPlayer player, Container hold, int slots, float capacity, Component title) {
        int rows = Math.max(1, slots / 9);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new HoldMenu(id, inv, hold, rows, capacity), title), buf -> {
            buf.writeVarInt(rows);
            buf.writeFloat(capacity);
        });
    }

    public int rows() {
        return rows;
    }

    public float capacity() {
        return capacity;
    }

    /** The weight in the hold now. */
    public float load() {
        return Loads.of(hold, rows * 9);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int held = rows * 9;
        boolean moved = index < held ? moveItemStackTo(stack, held, slots.size(), true) : moveItemStackTo(stack, 0, held, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return hold.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        hold.stopOpen(player);
    }

    /** A hold slot: takes only as many as the weight left allows (never one that does not fit, so shift-click ends). */
    private final class LoadSlot extends Slot {
        LoadSlot(int index, int x, int y) {
            super(hold, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return Loads.room(hold, rows * 9, capacity, stack) >= 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            ItemStack here = getItem();
            int already = ItemStack.isSameItemSameComponents(here, stack) ? here.getCount() : 0;
            return Math.min(super.getMaxStackSize(stack), already + Loads.room(hold, rows * 9, capacity, stack));
        }
    }
}
