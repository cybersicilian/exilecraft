package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HoardStockGameTest {
    private HoardStockGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void sleepIsDifferentFromSitting(GameTestHelper h) {
        var at=new net.minecraft.core.BlockPos(1,1,1);
        var dog=h.spawn(net.minecraft.world.entity.EntityType.WOLF,at);
        dog.setOrderedToSit(true);
        dog.setInSittingPose(true);
        h.assertTrue(!HoardPerks.resting(dog),"sitting alone is not sleeping");
        dog.startSleeping(h.absolutePos(at));
        h.assertTrue(HoardPerks.resting(dog),"sleeping guard");
        dog.stopSleeping();
        h.assertTrue(!HoardPerks.resting(dog),"awake again");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void onlyLooseBeadsMakeBait(GameTestHelper h) {
        var box = new SimpleContainer(3);
        box.setItem(0,new ItemStack(Items.GOLD_INGOT,64));
        box.setItem(1,Purse.coin(Purse.Kind.GARNET,14));
        box.setItem(2,Purse.coin(Purse.Kind.TOPAZ,1));
        h.assertTrue(!HoardLure.stocked(box),"gold and exchange value cannot stand in for beads");
        box.setItem(1,Purse.coin(Purse.Kind.GARNET,15));
        h.assertTrue(HoardLure.stocked(box),"sixteen physical beads across stacks");
        box.removeItem(1,1);
        h.assertTrue(!HoardLure.stocked(box),"one short after removal");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void lotQuotesRespectBothPurses(GameTestHelper h) {
        var large = HoardStock.price(1200,4,5000,0);
        var small = HoardStock.price(1000,4,99,0);
        h.assertTrue(new HoardStock.Quote(1000,4000).equals(large),"the full thousand");
        h.assertTrue(new HoardStock.Quote(24,96).equals(small),"no unfunded units");
        h.assertTrue(HoardStock.price(64,4,7,0) == null && HoardStock.price(64,4,100,Long.MAX_VALUE-4) == null,
                "single items and overflow do not quote");
        h.assertTrue(!large.key().equals(small.key()) && !large.key().equals(new HoardStock.Quote(1000,3999).key()),
                "a changed quote cannot reuse the earlier selection");
        h.succeed();
    }
}
