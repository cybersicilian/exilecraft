package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Slot policy regression; does not replace the mounted native pair test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AssemblerSidedSlotsGameTest {
    private AssemblerSidedSlotsGameTest() {}

    @GameTest(template="empty", batch="assembler_sided_slots")
    public static void feedAndOutputDoNotCross(GameTestHelper h) {
        var stock=new ItemStackHandler(5);
        stock.setStackInSlot(4,new ItemStack(Items.GOLD_INGOT,3));
        var feed=AssemblerBlockAccess.items(stock,true);
        var output=AssemblerBlockAccess.items(stock,false);
        var input=new ItemStack(Items.IRON_INGOT,2);
        h.assertTrue(feed.insertItem(4,input,false).getCount()==2,"Feed accepted output slot");
        h.assertTrue(output.insertItem(0,input,false).getCount()==2,"Output accepted feed");
        h.assertTrue(feed.insertItem(0,input,true).isEmpty() && stock.getStackInSlot(0).isEmpty(),
                "Feed simulation mutated stock");
        h.assertTrue(feed.insertItem(0,input,false).isEmpty(),"Feed did not reach native slot");
        h.assertTrue(output.extractItem(0,1,false).isEmpty(),"Output extracted input");
        h.assertTrue(output.extractItem(4,2,true).getCount()==2 && stock.getStackInSlot(4).getCount()==3,
                "Output simulation mutated stock");
        h.assertTrue(output.extractItem(4,2,false).getCount()==2 && stock.getStackInSlot(4).getCount()==1,
                "Output did not reach native slot");
        h.assertTrue(stock.getStackInSlot(0).getCount()==2,"Output changed feed stock");
        h.succeed();
    }
}
