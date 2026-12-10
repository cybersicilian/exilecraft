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
import net.minecraft.world.item.Items;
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
        ServerPlayer p = KindSlotChecks.carrier(helper, KindSlotChecks.RUBBLE_FILL);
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
            ICurioStacksHandler hod = KindSlotChecks.handler(p, KindSlotChecks.HOD);
            p.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 16));
            menu.quickMoveStack(p, hotbar);
            ItemStack inHod = hod.getStacks().getStackInSlot(0);
            if (!inHod.is(Items.COBBLESTONE) || inHod.getCount() != 16 || !p.getInventory().getItem(0).isEmpty()) {
                helper.fail("In the worn pack, shift-clicking 16 cobblestone from the hotbar left the hod at " + inHod);
                return;
            }
            int hodAt = -1;
            for (int i = 0; i < menu.slots.size() && hodAt < 0; i++) {
                if (menu.slots.get(i).getItem() == inHod) hodAt = i;
            }
            if (hodAt < 0) {
                helper.fail("The hod slot is not among the worn pack's body slots");
                return;
            }
            menu.quickMoveStack(p, hodAt);
            if (!hod.getStacks().getStackInSlot(0).isEmpty() || p.getInventory().countItem(Items.COBBLESTONE) != 16) {
                helper.fail("In the worn pack, shift-clicking the hod left " + hod.getStacks().getStackInSlot(0) + " in it");
                return;
            }
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 4));   // no ore bag open, and the hod refuses it
            menu.quickMoveStack(p, hotbar);
            if (!hod.getStacks().getStackInSlot(0).isEmpty()) {
                helper.fail("In the worn pack, shift-clicking raw iron put it in the hod");
                return;
            }
            helper.succeed();
        } finally {
            menu.removed(p);
            back.getStacks().setStackInSlot(0, ItemStack.EMPTY);   // the FakePlayer is shared between tests
            p.getInventory().clearContent();
        }
    }
}
