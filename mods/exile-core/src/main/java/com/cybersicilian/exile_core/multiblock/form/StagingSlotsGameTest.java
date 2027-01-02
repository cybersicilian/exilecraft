package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StagingSlotsGameTest {
    private StagingSlotsGameTest() {}

    @GameTest(template="empty",batch="exile_frame_atlas")
    public static void stageAndDischarge(GameTestHelper h) {
        for (var layout:StagingSlots.Layout.values()) {
            var backing=new ItemStackHandler(layout.total);
            var input=new StagingSlots(backing,true,layout);
            var out=new StagingSlots(backing,false,layout);
            for (int i=0;i<layout.total;i++) {
                var test=new ItemStack(Items.COPPER_INGOT);
                h.assertTrue(input.insertItem(i,test,true).isEmpty()==(i<layout.feed),"wrong intake window "+layout);
                h.assertTrue(backing.getStackInSlot(i).isEmpty(),"simulated input changed stock");
                h.assertTrue(!out.insertItem(i,test,false).isEmpty(),"eject side admitted stock");
                backing.setStackInSlot(i,test.copy());
                h.assertTrue(input.extractItem(i,1,false).isEmpty(),"extracted through intake");
                boolean release=layout!=StagingSlots.Layout.LAUNCH &&
                        (i>=layout.feed || layout==StagingSlots.Layout.CHAMBER && i<2);
                h.assertTrue(out.extractItem(i,1,true).isEmpty()!=release,"wrong discharge view");
                h.assertTrue(!backing.getStackInSlot(i).isEmpty(),"quote consumed the payload");
                h.assertTrue(out.extractItem(i,1,false).isEmpty()!=release,"wrong debit");
                h.assertTrue(out.extractItem(i,1,false).isEmpty(),"double debit");
            }
            h.assertTrue(new StagingSlots(new ItemStackHandler(layout.total+1),true,layout).getSlots()==0,
                    "unrecognized controller shape");
        }
        var lock=new ItemStackHandler(8) {
            @Override public ItemStack extractItem(int i,int n,boolean simulate) { return ItemStack.EMPTY; }
        };
        lock.setStackInSlot(1,new ItemStack(Items.GLASS_BOTTLE));
        var sealed=new StagingSlots(lock,false,StagingSlots.Layout.CHAMBER);
        h.assertTrue(sealed.getStackInSlot(1).isEmpty() && sealed.extractItem(1,1,false).isEmpty(),"opened a sealed cell");
        h.succeed();
    }
}
