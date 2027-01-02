package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ExileContinence;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** A full water store must not request a drum turn for sewage it cannot admit. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ReclaimerDrumDemandGameTest {
    private ReclaimerDrumDemandGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="reclaimer_demand", timeoutTicks=100)
    public static void fullWaterStopsSewageDemandUntilDrained(GameTestHelper h) {
        var f=FormGameTest.build(h,Reclaimer.ID,FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h,f)==FormService.Outcome.FORMED,"formation");
            var m=(FormedMasterBlockEntity)h.getBlockEntity(f.controller());
            var tank=Reclaimer.water(m,h.getLevel());
            var inlet=Reclaimer.items(m,h.getLevel(),Reclaimer.INLET);
            var spec=ReclaimerSpec.of(m.definition());
            h.assertTrue(tank!=null && inlet!=null && spec.waterPerSewage()>0,"physical stores and water recipe");
            int capacity=tank.getTankCapacity(0);
            h.assertTrue(tank.fill(new FluidStack(spec.water(),capacity),FluidAction.EXECUTE)==capacity,"fill tank");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet,new ItemStack(ExileContinence.NIGHT_SOIL.get()),false).isEmpty(),"insert sewage");
            h.assertFalse(ReclaimerDrives.due(m),"full water tank requested a drum turn");
            h.assertTrue(Reclaimer.intake(m,h.getLevel(),spec)==0 && tank.getFluidInTank(0).getAmount()==capacity,"blocked intake changed water");
            h.assertTrue(tank.drain(spec.waterPerSewage(),FluidAction.EXECUTE).getAmount()==spec.waterPerSewage(),"make water room");
            h.assertTrue(ReclaimerDrives.due(m),"drum demand did not return");
            h.assertTrue(Reclaimer.intake(m,h.getLevel(),spec)==1 && tank.getFluidInTank(0).getAmount()==capacity,"sewage did not settle after drain");
            h.assertFalse(ReclaimerDrives.due(m),"consumed sewage still requests work");
        } finally {
            FormGameTest.clear(h,f);
        }
        h.succeed();
    }
}
