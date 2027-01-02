package com.cybersicilian.exile_core.chemistry.dissolving;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A cached plant valve follows quarantine and returns to normal after recovery. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario26GameTest {
    private Scenario26GameTest() {}

    @GameTest(template = "empty", batch = "dissolving_plant", timeoutTicks = 100)
    public static void cachedValveTracksRecovery(GameTestHelper h) {
        var f = FormGameTest.build(h, DissolvingPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "formation");
            var m = (FormedMasterBlockEntity) h.getBlockEntity(f.controller());
            h.assertTrue(!f.placed().isEmpty(), "formation fixture has no members");
            var ore = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("superbwarfare:scheelite")).orElseThrow(), 1);
            var acid = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("chemlib:hydrochloric_acid_fluid")).orElseThrow();
            h.assertTrue(acid.defaultFluidState().is(DissolvingPlant.ACID), "acid tag");
            h.assertTrue(!DissolvingPlant.product(ore).isEmpty(), "ore product");
            h.assertTrue(DissolvingPlant.load(m, DissolvingPlant.stock(m), ore) == 1, "ore loaded");
            var valve = new LeachFeed.Valve(m);
            int amount = DissolvingPlant.acidPerOre();
            h.assertTrue(valve.fill(new FluidStack(acid, amount), FluidAction.EXECUTE) == amount, "acid loaded");
            m.data().putInt("charge", DissolvingPlant.fePerOre());
            h.assertTrue(DissolvingPlant.dissolve(m, 1) == 1 && DissolvingPlant.stock(m).made() == 1, "one dust made");
            h.assertTrue(FormedFluidFaces.Tank.put(m, LeachFeed.RECOVERY, Integer.MAX_VALUE,
                    new FluidStack(Fluids.WATER, 1)) == 1, "recovery precondition failed");
            h.assertTrue(valve.fill(new FluidStack(acid, amount), FluidAction.EXECUTE) == 0, "quarantine blocks fill");
            var quote = valve.drain(1, FluidAction.SIMULATE);
            h.assertTrue(quote.getFluid() == Fluids.WATER && quote.getAmount() == 1, "cached valve quotes recovery");
            h.assertTrue(FormedFluidFaces.Tank.held(m, LeachFeed.RECOVERY).getAmount() == 1, "quote preserves recovery");
            var recovered = valve.drain(1, FluidAction.EXECUTE);
            h.assertTrue(recovered.getFluid() == Fluids.WATER && recovered.getAmount() == 1, "cached valve drains recovery");
            h.assertTrue(FormedFluidFaces.Tank.held(m, LeachFeed.RECOVERY).isEmpty(), "recovery did not clear");
            h.assertTrue(valve.fill(new FluidStack(acid, amount), FluidAction.EXECUTE) == amount, "cached valve resumes normal fill");
            h.assertTrue(DissolvingPlant.acid(m) == amount, "resumed fill did not reach plant tank");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }
}
