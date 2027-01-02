package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Source fixture for a reclaimed bowl and a subsequent identical load. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class QueueOwnerEdgeGameTest {
    private QueueOwnerEdgeGameTest() {}

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin")
    public static void reclaimedFeedCannotCarryWorkToAnIdenticalLoad(GameTestHelper h) {
        var frame=FormGameTest.build(h,MillstoneBasin.ID,FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h,frame)==FormService.Outcome.FORMED,"bowl did not form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(frame.controller());
        var port=MillstoneBasin.INSTANCE.ports(m).face("hopper");
        h.assertTrue(port!=null && port.insertItem(0,new ItemStack(Items.WHEAT,8),false).isEmpty(),"feed");
        var plan=BasinRecipes.get(m.level(),new ItemStack(Items.WHEAT));
        h.assertTrue(plan!=null,"wheat recipe unavailable");
        m.data().putString("runner_recipe",plan.id().toString());
        m.data().put("runner_feed",new ItemStack(Items.WHEAT).save(m.level().registryAccess()));
        m.data().putDouble("runner_work",plan.cost());
        var bed=MillstoneBasin.stock(m);
        bed.use(1);
        MillstoneBasin.save(m,bed);
        h.assertTrue(BasinDrive.progress(m,plan,new ItemStack(Items.WHEAT))==plan.cost(),"partial take lost credit");
        bed=MillstoneBasin.stock(m);
        bed.clearBed();
        MillstoneBasin.save(m,bed);
        h.assertTrue(port.insertItem(0,new ItemStack(Items.WHEAT,8),false).isEmpty(),"refill");
        h.assertTrue(BasinDrive.progress(m,plan,new ItemStack(Items.WHEAT))==0,"reclaimed work replayed");
        h.succeed();
    }
}
