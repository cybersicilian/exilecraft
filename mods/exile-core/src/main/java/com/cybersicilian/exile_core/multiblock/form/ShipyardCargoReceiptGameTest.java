package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Exercises the shipyard's staging view with a controlled inventory, not a formed yard. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ShipyardCargoReceiptGameTest {
    private ShipyardCargoReceiptGameTest() {}

    @GameTest(template="empty", batch="shipyard_cargo_receipt")
    public static void fullDeliveryAndPartialReceipt(GameTestHelper h) {
        var stock = new ItemStackHandler(20);
        var input = new StagingSlots(stock, true, StagingSlots.Layout.SHIPYARD);
        var output = new StagingSlots(stock, false, StagingSlots.Layout.SHIPYARD);
        stock.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 4));
        stock.setStackInSlot(12, new ItemStack(Items.COPPER_INGOT, 64));
        var cargo = new ItemStack(Items.COPPER_INGOT, 3);
        h.assertTrue(input.insertItem(12, cargo, false).getCount() == 3, "delivery accepted input");
        h.assertTrue(output.extractItem(0, 1, false).isEmpty(), "receipt took material");
        h.assertTrue(output.extractItem(12, 5, true).getCount() == 5, "receipt quote failed");
        h.assertTrue(stock.getStackInSlot(12).getCount() == 64, "receipt quote changed delivery");
        h.assertTrue(output.extractItem(12, 5, false).getCount() == 5, "partial receipt failed");
        h.assertTrue(stock.getStackInSlot(12).getCount() == 59, "partial receipt debited wrong count");
        h.assertTrue(stock.getStackInSlot(0).getCount() == 4, "receipt changed materials");
        h.assertTrue(output.extractItem(12, 100, false).getCount() == 59
                && stock.getStackInSlot(12).isEmpty(), "receipt did not conserve remaining delivery");
        h.succeed();
    }
}
