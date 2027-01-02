package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Exercises the fabricator view against changing native port policy, without a native machine. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FabricatorStagingFilterGameTest {
    private FabricatorStagingFilterGameTest() {}

    @GameTest(template = "empty", batch = "exile_frame_atlas")
    public static void fabricatorRespectsChangingNativeFilters(GameTestHelper h) {
        class Port extends ItemStackHandler {
            boolean accepts;
            boolean releases;
            Port() { super(12); }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return accepts && slot == 2 && stack.is(Items.IRON_INGOT);
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return releases ? super.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
        }
        var port = new Port();
        var input = new StagingSlots(port, true, StagingSlots.Layout.FABRICATOR);
        var output = new StagingSlots(port, false, StagingSlots.Layout.FABRICATOR);
        var iron = new ItemStack(Items.IRON_INGOT, 2);
        h.assertTrue(input.insertItem(2, iron, false).getCount() == 2, "closed native filter accepted stock");
        port.accepts = true;
        h.assertTrue(input.insertItem(1, iron, false).getCount() == 2, "wrong native slot accepted stock");
        h.assertTrue(input.insertItem(2, new ItemStack(Items.GOLD_INGOT), false).getCount() == 1, "wrong item accepted");
        h.assertTrue(input.insertItem(2, iron, true).isEmpty() && port.getStackInSlot(2).isEmpty(), "quote changed stock");
        h.assertTrue(input.insertItem(2, iron, false).isEmpty() && port.getStackInSlot(2).getCount() == 2, "valid feed lost stock");
        port.setStackInSlot(9, new ItemStack(Items.DIAMOND, 2));
        h.assertTrue(output.extractItem(9, 1, false).isEmpty() && port.getStackInSlot(9).getCount() == 2, "locked receipt was debited");
        port.releases = true;
        h.assertTrue(output.extractItem(9, 1, true).getCount() == 1 && port.getStackInSlot(9).getCount() == 2, "receipt quote changed stock");
        h.assertTrue(output.extractItem(9, 1, false).getCount() == 1 && port.getStackInSlot(9).getCount() == 1, "receipt retry failed");
        h.assertTrue(output.extractItem(2, 1, false).isEmpty() && port.getStackInSlot(2).getCount() == 2, "receipt exposed feed");
        h.succeed();
    }
}
