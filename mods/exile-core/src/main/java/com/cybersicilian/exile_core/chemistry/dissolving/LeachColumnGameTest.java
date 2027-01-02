package com.cybersicilian.exile_core.chemistry.dissolving;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Full column prevents payment; extracting one slot permits exactly one paid retry. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LeachColumnGameTest {
    private LeachColumnGameTest() {}

    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void fullColumnBlocksUntilExtraction(GameTestHelper h) {
        var f = FormGameTest.build(h, DissolvingPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strikeAt(h, f.controller(), f.hammer()) == FormService.Outcome.FORMED, "formation");
            var m = (FormedMasterBlockEntity) h.getBlockEntity(f.controller());
            var ore = BuiltInRegistries.ITEM.stream().map(ItemStack::new)
                    .filter(item -> !DissolvingPlant.product(item).isEmpty()).findFirst()
                    .orElseThrow(() -> new AssertionError("no configured dissolvable ore"));
            var dust = DissolvingPlant.product(ore);
            h.assertTrue(!dust.isEmpty(), "configured ore product");
            h.assertTrue(DissolvingPlant.load(m, DissolvingPlant.stock(m), ore) == 1, "washer load");
            var stock = DissolvingPlant.stock(m);
            int full = stock.slots() * dust.getMaxStackSize();
            h.assertTrue(stock.lay(dust.copyWithCount(full)) == 0, "fill column");
            DissolvingPlant.save(m, stock);
            var acid = BuiltInRegistries.FLUID.getTag(DissolvingPlant.ACID)
                    .flatMap(tag -> tag.stream().findFirst()).map(holder -> holder.value())
                    .orElseThrow(() -> new AssertionError("no hydrochloric acid in tag"));
            int mb = DissolvingPlant.acidPerOre(), fe = DissolvingPlant.fePerOre();
            h.assertTrue(DissolvingPlant.tank(m).fill(new FluidStack(acid, mb), FluidAction.EXECUTE) == mb, "acid fill");
            m.data().putInt("charge", fe);
            h.assertTrue(DissolvingPlant.dissolve(m, 1) == 0, "full column must block");
            h.assertTrue(DissolvingPlant.stock(m).total() == 1 && DissolvingPlant.stock(m).made() == full
                    && FormedFluidFaces.Tank.held(m, "acid").getAmount() == mb
                    && FormedEnergyFaces.Charge.stored(m, "charge") == fe, "blocked work debited stock");
            var output = DissolvingPlant.INSTANCE.ports(m).face(DissolvingPlant.COLUMN);
            h.assertTrue(output != null, "column port");
            var simulated = output.extractItem(0, 1, true);
            h.assertTrue(ItemStack.isSameItemSameComponents(simulated, dust) && simulated.getCount() == 1
                    && DissolvingPlant.stock(m).made() == full, "simulated extraction changed custody");
            var extracted = output.extractItem(0, 1, false);
            h.assertTrue(ItemStack.isSameItemSameComponents(extracted, dust) && extracted.getCount() == 1
                    && DissolvingPlant.stock(m).made() == full - 1, "column extraction");
            h.assertTrue(DissolvingPlant.dissolve(m, 1) == 1, "retry makes one dust");
            h.assertTrue(DissolvingPlant.stock(m).total() == 0 && DissolvingPlant.stock(m).made() == full
                    && FormedFluidFaces.Tank.held(m, "acid").isEmpty()
                    && FormedEnergyFaces.Charge.stored(m, "charge") == 0, "retry payment and output");
            h.assertTrue(DissolvingPlant.dissolve(m, 1) == 0, "no duplicate output");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }
}
