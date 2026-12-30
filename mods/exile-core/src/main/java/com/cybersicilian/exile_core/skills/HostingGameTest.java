package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HostingGameTest {
    private HostingGameTest() {}

    @GameTest(template = "empty",batch = "perk_verbs")
    public static void fourGuestsByIdentityWithCancellation(GameTestHelper h) {
        var list = new ListTag();
        var bed = new BlockPos(11,65,-7);
        for (int i=0;i<4;i++) h.assertTrue(Hosting.toggle(list,new UUID(0,i),bed,"home",123),"invite");
        h.assertTrue(!Hosting.toggle(list,new UUID(0,4),bed,"home",123),"fifth invitation");
        var saved = list.copy();
        h.assertTrue(Hosting.toggle(saved,new UUID(0,1),bed,"home",123) && Hosting.index(saved,new UUID(0,1))<0,
                "withdraw only this name");
        h.assertTrue(Hosting.toggle(saved,new UUID(0,4),bed,"home",123) && saved.size()==4,"free one seat");
        h.assertTrue(saved.getCompound(3).getLong("dusk")==123 && saved.getCompound(3).getLong("bed")==bed.asLong(),
                "the original local dusk and house must survive");
        h.succeed();
    }

    @GameTest(template = "empty",batch = "perk_verbs")
    public static void aSingleGuestMustEatOnThreeDays(GameTestHelper h) {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var meals = new ListTag();
        h.assertTrue(RegularGuests.record(meals,a,0)==1 && RegularGuests.record(meals,a,0)==0,"no double feed");
        h.assertTrue(RegularGuests.record(meals,b,1)==1 && RegularGuests.record(meals,a,2)==2,"separate guests");
        var resumed = meals.copy();
        h.assertTrue(RegularGuests.record(resumed,a,3)==3 && RegularGuests.record(resumed,b,3)==2,"three meals survive");
        h.assertTrue(RegularGuests.record(resumed,a,4)==0,"one promised defence");
        h.succeed();
    }

    @GameTest(template = "empty",batch = "perk_verbs")
    public static void noStewBeforeMorning(GameTestHelper h) {
        var pot = new CompoundTag();
        h.assertTrue(!HomeMeals.mature(pot,8) && !HomeMeals.bowl(new ItemStack(Items.STICK)),"no free claim");
        pot.putLong("day",8);
        h.assertTrue(!HomeMeals.mature(pot,8) && !HomeMeals.mature(pot,7),"wait overnight");
        h.assertTrue(HomeMeals.mature(pot.copy(),9) && HomeMeals.bowl(new ItemStack(Items.BOWL)),"dawn");
        h.succeed();
    }
}
