package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Disconnected-port regression only; a mounted two-assembler fixture is still required. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OxcellsPathGameTest {
    private OxcellsPathGameTest() {}

    @GameTest(template="empty", batch="oxcells_path")
    public static void blockedAndDisconnectedFeedCanRetry(GameTestHelper h) {
        var first = new ItemStackHandler(5);
        var second = new ItemStackHandler(5);
        first.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        second.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 3));
        var feed = new AssemblerCells(null, AssemblerBlockAccess.items(first, true));
        var offered = new ItemStack(Items.IRON_INGOT, 2);
        h.assertTrue(feed.insertItem(0, offered, false).getCount() == 2,
                "Full local input consumed offered stock");
        h.assertTrue(feed.insertItem(5, offered, false).getCount() == 2,
                "Disconnected second cell consumed offered stock");
        h.assertTrue(second.getStackInSlot(0).getCount() == 3,
                "Disconnected second cell changed");
        first.setStackInSlot(0, ItemStack.EMPTY);
        h.assertTrue(feed.insertItem(0, offered, true).isEmpty()
                && first.getStackInSlot(0).isEmpty(), "Simulation changed stock");
        h.assertTrue(feed.insertItem(0, offered, false).isEmpty()
                && first.getStackInSlot(0).getCount() == 2, "Local retry failed");
        h.assertTrue(second.getStackInSlot(0).getCount() == 3,
                "Local retry copied stock to second inventory");
        h.succeed();
    }
}
