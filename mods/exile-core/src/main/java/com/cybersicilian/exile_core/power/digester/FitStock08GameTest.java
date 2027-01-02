package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Source-only proposal: withdraw feed during an outlet blockage. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock08GameTest {
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "biogas_digester", timeoutTicks = 100)
    public static void withdrawFeedWhileOutletBlocked(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(BiogasDigester.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing digester parts");
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
        var b = pattern.bounds(0);
        var controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            TestMultiblocks.build(level, pattern, controller);
            var shell = controller.offset(-1, 0, 0);
            h.assertTrue(FormService.strike(level, shell, h.makeMockPlayer(GameType.SURVIVAL), hammer)
                    == FormService.Outcome.FORMED, "formation failed");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("no loaded master");
            var hatch = BiogasDigester.items(master, level, BiogasDigester.HATCH);
            var outlet = BiogasDigester.items(master, level, BiogasDigester.OUTLET);
            var dome = BiogasDigester.dome(master, level);
            h.assertTrue(hatch != null && outlet != null && dome != null, "missing kept stores");
            for (int i = 0; i < outlet.getSlots(); i++)
                h.assertTrue(outlet.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "could not block outlet");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(hatch, new ItemStack(ExileFood.ROT.get(), 9), false).isEmpty(), "feed charge");
            for (int i = 0; i < 8; i++)
                h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.DIGESTED, "digestion " + i);
            h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.OUTLET_FULL, "outlet did not stop work");
            h.assertTrue(BiogasDigester.load(master) == 1 && master.data().getFloat(BiogasDigester.SLUDGE) == 8, "buffer accounting");
            var gas = DigesterFeed.Spec.of(BiogasDigester.ID).gas(2000).orElseThrow();
            h.assertTrue(dome.getFluidInTank(0).getAmount() == 2000 &&
                    net.neoforged.neoforge.fluids.FluidStack.isSameFluidSameComponents(dome.getFluidInTank(0), gas), "methane accounting");
            // The first charge is already inside the tank. Withdraw a second charge
            // from the real hatch while the outlet is blocking that internal load.
            h.assertTrue(ItemHandlerHelper.insertItemStacked(hatch, new ItemStack(ExileFood.ROT.get()), false).isEmpty(), "second feed");
            int withdrawn = 0;
            for (int i = 0; i < hatch.getSlots(); i++) {
                ItemStack taken = hatch.extractItem(i, 64, false);
                h.assertTrue(taken.isEmpty() || taken.is(ExileFood.ROT.get()), "unexpected hatch stock");
                withdrawn += taken.getCount();
            }
            h.assertTrue(withdrawn == 1, "withdraw exactly one rot");
            h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.OUTLET_FULL, "still blocked");
            h.assertTrue(BiogasDigester.load(master) == 1 && master.data().getFloat(BiogasDigester.SLUDGE) == 8 &&
                    dome.getFluidInTank(0).getAmount() == 2000, "withdrawal changed stored production");
            for (int i = 0; i < outlet.getSlots(); i++) {
                ItemStack removed = outlet.extractItem(i, 64, false);
                h.assertTrue(removed.is(Items.COBBLESTONE) && removed.getCount() == 64, "blocked stock changed");
            }
            h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.DIGESTED, "admitted feed did not finish");
            h.assertTrue(BiogasDigester.load(master) == 0, "internal feed remains");
            float sludge = master.data().getFloat(BiogasDigester.SLUDGE);
            int methane = dome.getFluidInTank(0).getAmount();
            int meal = 0;
            for (int i = 0; i < outlet.getSlots(); i++) {
                ItemStack stack = outlet.getStackInSlot(i);
                h.assertTrue(stack.isEmpty() || stack.is(Items.BONE_MEAL), "unexpected outlet stock");
                meal += stack.getCount();
            }
            h.assertTrue(methane == 2250 && sludge == 1 && meal == 2, "completed charge accounting");
            h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.NO_FEED, "empty machine advanced");
            h.assertTrue(BiogasDigester.load(master) == 0 && master.data().getFloat(BiogasDigester.SLUDGE) == sludge &&
                    dome.getFluidInTank(0).getAmount() == methane, "empty cycle changed contents");
            int mealAfter = 0;
            for (int i = 0; i < outlet.getSlots(); i++) {
                ItemStack stack = outlet.getStackInSlot(i);
                h.assertTrue(stack.isEmpty() || stack.is(Items.BONE_MEAL), "empty cycle changed stock type");
                mealAfter += stack.getCount();
            }
            h.assertTrue(mealAfter == meal && withdrawn == 1, "empty cycle changed stock");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }
}
