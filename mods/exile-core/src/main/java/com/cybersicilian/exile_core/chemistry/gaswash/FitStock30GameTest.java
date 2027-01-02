package com.cybersicilian.exile_core.chemistry.gaswash;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Removing the drum input while the chute is blocked cannot create or consume work. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock30GameTest {
    private FitStock30GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_stock30_gas_wash", timeoutTicks = 100)
    public static void removedInputCannotWashAfterChuteClears(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(GasWashPlant.ID), "gas-wash fixture must be placeable");
        var oxygen = BuiltInRegistries.FLUID.getTag(GasWashPlant.OXYGEN)
                .flatMap(set -> set.stream().findFirst()).map(holder -> holder.value())
                .orElseThrow(() -> new AssertionError("gas-wash fixture requires an oxygen provider"));
        var level = h.getLevel();
        var f = FormGameTest.build(h, GasWashPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "plant did not form");
            if (!(level.getBlockEntity(h.absolutePos(f.controller())) instanceof FormedMasterBlockEntity m))
                throw new AssertionError("no master at drum");
            var raw = new ItemStack(Items.RAW_IRON, 2);
            h.assertTrue(GasWashPlant.load(m, level, GasWashPlant.stock(m), raw) == 2, "raw iron did not load");
            var power = GasWashPlant.charge(m);
            for (int i = 0; i < 4; i++) power.receiveEnergy(GasWashPlant.fePerOre(), false);
            FormedFluidFaces.Tank.put(m, GasWashPlant.GAS, GasWashPlant.TANK_MB,
                    new FluidStack(oxygen, GasWashPlant.gasPerOre()));
            h.assertTrue(GasWashPlant.wash(m, 1, false) == 1, "first ore did not wash");
            var stock = GasWashPlant.stock(m);
            h.assertTrue(stock.count() == 1 && stock.made() == GasWashPlant.oxygenYield(), "unexpected first wash stock");
            var output = stock.lift(-1);
            h.assertTrue(output.size() == 1 && output.getFirst().is(Items.IRON_INGOT)
                    && output.getFirst().getCount() == GasWashPlant.oxygenYield(), "first output was not retained");
            for (int i = 0; i < 9; i++)
                h.assertTrue(stock.lay(FormGameTest.fullStack(Items.STONE)) == 0, "chute fixture did not fit");
            GasWashPlant.save(m, stock);
            FormedFluidFaces.Tank.put(m, GasWashPlant.GAS, GasWashPlant.TANK_MB,
                    new FluidStack(oxygen, GasWashPlant.gasPerOre()));
            int gas = GasWashPlant.gas(m).getAmount();
            int charge = power.getEnergyStored();
            h.assertTrue(gas >= GasWashPlant.gasPerOre() && charge >= GasWashPlant.fePerOre(), "supplies missing");
            h.assertTrue(GasWashPlant.wash(m, 1, false) == 0, "full chute accepted a wash");
            stock = GasWashPlant.stock(m);
            h.assertTrue(stock.count() == 1 && stock.made() == 9 * new ItemStack(Items.STONE).getMaxStackSize(), "blocked wash changed stock");
            h.assertTrue(GasWashPlant.gas(m).getAmount() == gas && power.getEnergyStored() == charge,
                    "blocked wash consumed supplies");
            var removed = stock.clearBed();
            h.assertTrue(removed.size() == 1 && removed.getFirst().is(Items.RAW_IRON)
                    && removed.getFirst().getCount() == 1, "did not withdraw the remaining ore");
            GasWashPlant.save(m, stock);
            var blockedStock = m.data().getCompound(GasWashPlant.STOCK).copy();
            h.assertTrue(GasWashPlant.wash(m, 1, false) == 0, "wash ran without input while blocked");
            h.assertTrue(m.data().getCompound(GasWashPlant.STOCK).equals(blockedStock), "blocked stock changed");
            stock = GasWashPlant.stock(m);
            for (int i = stock.table().size() - 1; i >= 0; i--)
                if (stock.table().get(i).is(Items.STONE)) stock.lift(i);
            GasWashPlant.save(m, stock);
            var before = m.data().getCompound(GasWashPlant.STOCK).copy();
            h.assertTrue(GasWashPlant.wash(m, 1, false) == 0, "wash ran without input after chute cleared");
            h.assertTrue(m.data().getCompound(GasWashPlant.STOCK).equals(before), "stock or output changed without input");
            h.assertTrue(GasWashPlant.stock(m).made() == 0 && output.getFirst().getCount() == GasWashPlant.oxygenYield(),
                    "original output was lost or duplicated");
            h.assertTrue(GasWashPlant.gas(m).getAmount() == gas, "gas changed without a wash");
            h.assertTrue(power.getEnergyStored() == charge, "power changed without a wash");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }
}
