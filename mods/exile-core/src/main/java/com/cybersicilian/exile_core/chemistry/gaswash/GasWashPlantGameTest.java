package com.cybersicilian.exile_core.chemistry.gaswash;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The gas-wash plant's done criteria (#2340): built from its own file and struck with a forming hammer, it forms; a
 * stone block doesn't load in the drum, raw iron does; one raw iron washed with oxygen lays three of what it smelts to
 * (iron ingots) on the chute; at the acid grade, one washed with hydrochloric acid lays four, and acid without the grade washes nothing;
 * breaking the manifold unforms it and drops the ore left. The grade is given to the wash directly, as upgrades and
 * cores have their own tests. Where this runtime has no fluid in {@code #c:oxygen} or {@code #c:hydrochloric_acid}
 * (ChemLib), that cycle is skipped with a log line.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GasWashPlantGameTest {
    private GasWashPlantGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "gas_wash_plant", timeoutTicks = 100)
    public static void aGasWashPlantFormsWashesThreeAndFourAndUnforms(GameTestHelper h) {
        if (!FormGameTest.placeable(GasWashPlant.ID)) {
            ExileCore.LOGGER.warn("Gas-wash plant GameTest skipped: {} not placeable here", GasWashPlant.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, GasWashPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the gas-wash plant didn't form");
            BlockPos controller = h.absolutePos(f.controller());
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity m)) throw new AssertionError("no master at the drum");
            ItemStack stone = new ItemStack(Items.STONE, 4);
            h.assertTrue(GasWashPlant.load(m, level, GasWashPlant.stock(m), stone) == 0, "the drum takes no stone");
            ItemStack raw = new ItemStack(Items.RAW_IRON, 4);
            h.assertTrue(GasWashPlant.load(m, level, GasWashPlant.stock(m), raw) == 4, "raw iron loads in the drum");
            var port = GasWashPlant.charge(m);
            for (int i = 0; i < 8; i++) port.receiveEnergy(GasWashPlant.fePerOre(), false);

            Optional<Fluid> oxygen = first(GasWashPlant.OXYGEN), acid = first(GasWashPlant.ACID);
            int left = 4;
            if (oxygen.isPresent()) {
                FormedFluidFaces.Tank.put(m, GasWashPlant.GAS, GasWashPlant.TANK_MB, new FluidStack(oxygen.get(), GasWashPlant.gasPerOre()));
                h.assertTrue(GasWashPlant.wash(m, 1, false) == 1, "oxygen for one ore washes one");
                h.assertTrue(ingots(m) == GasWashPlant.oxygenYield(), "one raw iron washed with oxygen gives three ingots: " + ingots(m));
                left--;
            } else {
                ExileCore.LOGGER.info("Gas-wash GameTest: no fluid in #c:oxygen here; the oxygen cycle is skipped");
            }
            if (acid.isPresent()) {
                int before = ingots(m);
                FormedFluidFaces.Tank.put(m, GasWashPlant.GAS, GasWashPlant.TANK_MB, new FluidStack(acid.get(), GasWashPlant.gasPerOre()));
                h.assertTrue(GasWashPlant.wash(m, 1, false) == 0, "acid below the Act 7 grade washes nothing");
                h.assertTrue(GasWashPlant.wash(m, 1, true) == 1, "at the acid grade, acid for one ore washes one");
                h.assertTrue(ingots(m) - before == GasWashPlant.acidYield(), "one raw iron washed with acid gives four ingots: " + (ingots(m) - before));
                left--;
            } else {
                ExileCore.LOGGER.info("Gas-wash GameTest: no fluid in #c:hydrochloric_acid here; the acid cycle is skipped");
            }

            level.destroyBlock(controller.west(), true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the manifold unforms the plant");
            int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                    .filter(e -> e.getItem().is(Items.RAW_IRON)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(dropped == left, "the drum's ore drops: " + dropped + " of " + left);
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }

    private static int ingots(FormedMasterBlockEntity m) {
        FormedStock s = GasWashPlant.stock(m);
        ItemStack metal = GasWashPlant.metal(m.level(), new ItemStack(Items.RAW_IRON));   // what this pack smelts raw iron to
        return s.table().stream().filter(i -> !metal.isEmpty() && i.is(metal.getItem())).mapToInt(ItemStack::getCount).sum();
    }

    private static Optional<Fluid> first(TagKey<Fluid> tag) {
        return BuiltInRegistries.FLUID.getTag(tag).flatMap(set -> set.stream().findFirst()).map(holder -> holder.value());
    }
}
