package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Tests the refinery's route views without placing or operating the gated machine. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TaintedRefinerySeparationGameTest {
    private TaintedRefinerySeparationGameTest() {}

    @GameTest(template = "empty", batch = "tainted_refinery_separation")
    public static void itemViewsDoNotCross(GameTestHelper h) {
        var nativeItems = new ItemStackHandler(2);
        nativeItems.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 5));
        nativeItems.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 3));
        var input = NativeRoutes.items("oritech:tainted_refinery_block", nativeItems, true, Direction.NORTH);
        var output = NativeRoutes.items("oritech:tainted_refinery_block", nativeItems, false, Direction.NORTH);
        h.assertTrue(input != null && output != null, "missing refinery views");
        h.assertTrue(input.extractItem(0, 1, false).isEmpty() && input.extractItem(1, 1, false).isEmpty(), "input extracted stock");
        h.assertTrue(output.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1
                && output.insertItem(1, new ItemStack(Items.DIRT), false).getCount() == 1, "output accepted stock");
        h.assertTrue(input.insertItem(1, new ItemStack(Items.DIRT), false).getCount() == 1, "input reached product");
        h.assertTrue(output.extractItem(0, 1, false).isEmpty(), "output reached feed");
        h.assertTrue(output.extractItem(1, 2, true).getCount() == 2
                && nativeItems.getStackInSlot(1).getCount() == 3, "simulation changed product");
        h.assertTrue(output.extractItem(1, 2, false).getCount() == 2
                && nativeItems.getStackInSlot(0).getCount() == 5
                && nativeItems.getStackInSlot(1).getCount() == 1, "product extraction changed feed");
        var wrong = NativeRoutes.items("oritech:tainted_refinery_block", new ItemStackHandler(3), true, Direction.NORTH);
        h.assertTrue(wrong != null && wrong.getSlots() == 0
                && wrong.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "wrong shape exposed");
        h.succeed();
    }
}
