package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile_core.compat.pack.PackHosting;
import com.cybersicilian.exile_core.compat.pack.PackInventoryMenu;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.BackSlot;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/**
 * The worn-pack half of {@link KindSlotGameTest} (#2819): the inventory a worn Sophisticated backpack hosts
 * ({@link PackInventoryMenu}) shift-clicks into and out of a kind slot as the plain inventory does. Loaded only with
 * Curios and Sophisticated Backpacks.
 */
final class PackKindSlotChecks {
    /** Sophisticated's plain backpack, by id so nothing here names its item registry. */
    private static final ResourceLocation BACKPACK = ResourceLocation.fromNamespaceAndPath("sophisticatedbackpacks", "backpack");
    /** Your own rows come after the storage in the pack's menu: rows 9-35 first, then the hotbar. */
    private static final int HOTBAR_AFTER_STORAGE = 27;

    private PackKindSlotChecks() {}

    /**
     * Shift-click from the hotbar puts cobblestone in an open hod (Sophisticated tries the body's slots first, with the
     * grid, offhand and vanity shut), shift-click on the hod sends it back to your rows, and raw iron never goes in.
     */
    static void shiftClickInTheWornPackMovesBetweenTheBagAndAKindSlot(GameTestHelper helper) {
        KindSlotChecks.withHod(helper, p -> inPack(helper, p));
    }

    private static void inPack(GameTestHelper helper, ServerPlayer p) {
        ICurioStacksHandler back = KindSlotChecks.handler(p, PackHosting.BACK);
        back.getStacks().setStackInSlot(0, ItemStack.EMPTY);
        Optional<Item> pack = BuiltInRegistries.ITEM.getOptional(BACKPACK);
        if (pack.isEmpty() || !BackSlot.wear(p, new ItemStack(pack.get())) || !PackHosting.wornPack(p)) {
            helper.fail("Could not put " + BACKPACK + " on the player's back");
            return;
        }
        PackInventoryMenu menu = new PackInventoryMenu(0, p, PackInventoryMenu.worn(), AccessorySlots.column(p));
        try {
            int hotbar = menu.getNumberOfStorageInventorySlots() + HOTBAR_AFTER_STORAGE;
            KindSlotChecks.checkMoves(helper, p, menu, hotbar, 0);
        } finally {
            menu.removed(p);
            back.getStacks().setStackInSlot(0, ItemStack.EMPTY);
        }
    }
}
