package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FermentCareGameTest {
    private FermentCareGameTest() {}

    @GameTest(template="empty",batch="perk_verbs")
    public static void skimIsSelectiveAndCannotRepeat(GameTestHelper h) {
        var slots=new ItemStackHandler(3);
        for (int i=0;i<3;i++) {
            var fruit=new ItemStack(Items.APPLE,2);
            fruit.set(ExileFood.STAMP.get(),FoodStamp.of(i==0 ? 9 : i==1 ? 3 : 0,2,60,new Spoilage.Shelf(2,8,true)));
            slots.setStackInSlot(i,fruit);
        }
        h.assertTrue(FermentCare.lift(slots,10,true).getCount()==2,"Missing spoiling batch");
        h.assertTrue(slots.getStackInSlot(1).getCount()==2,"Preview spent fruit");
        var actual=FermentCare.lift(slots,10,false);
        var stamp=actual.get(ExileFood.STAMP.get());
        h.assertTrue(stamp!=null && stamp.batchDay()==3 && stamp.grade()==2 && stamp.rotDays()==9,"Wrong rescue");
        h.assertTrue(slots.getStackInSlot(1).isEmpty() && slots.getStackInSlot(0).getCount()==2
                && slots.getStackInSlot(2).getCount()==2,"Disturbed fresh or rotten fruit");
        slots.setStackInSlot(1,actual);
        h.assertTrue(FermentCare.lift(slots,11,false).isEmpty(),"Repeated extra day");
        h.succeed();
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void cellarBandsAndBottledWeek(GameTestHelper h) {
        int[] masks={1,3,14,24,16};
        for (int target=1;target<=5;target++) {
            for (int temp=1;temp<=5;temp++)
                h.assertTrue(FermentCare.fits(temp,target)==((masks[target-1] & 1<<(temp-1))!=0),"Wrong temperature band");
            h.assertFalse(FermentCare.fits(-1,target),"Unknown temperature matched");
        }
        for (int day=-1;day<12;day++)
            h.assertValueEqual(100+10*Math.clamp(day,0,7),CellarDrink.matured(5,5+day,100),"Age cap");
        h.assertTrue(CellarDrink.blend(new ItemStack(Items.STICK),new ItemStack(Items.DIAMOND)).isEmpty(),"Unrelated inputs blended");
        h.succeed();
    }
}
