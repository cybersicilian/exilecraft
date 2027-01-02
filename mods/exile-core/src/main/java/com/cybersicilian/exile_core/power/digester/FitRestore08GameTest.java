package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore08GameTest {
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "biogas_digester", timeoutTicks = 100)
    public static void digesterWorkSurvivesDeserialization(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(BiogasDigester.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing digester parts");
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
        var b = pattern.bounds(0);
        var controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            TestMultiblocks.build(level, pattern, controller);
            h.assertTrue(FormService.strike(level, controller.offset(-1, 0, 0),
                    h.makeMockPlayer(GameType.SURVIVAL), hammer) == FormService.Outcome.FORMED, "formation failed");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("no loaded master");
            var hatch = BiogasDigester.items(master, level, BiogasDigester.HATCH);
            var outlet = BiogasDigester.items(master, level, BiogasDigester.OUTLET);
            var dome = BiogasDigester.dome(master, level);
            h.assertTrue(hatch != null && outlet != null && dome != null, "missing kept stores");
            for (int i = 0; i < outlet.getSlots(); i++)
                h.assertTrue(outlet.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "block outlet");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(hatch, new ItemStack(ExileFood.ROT.get(), 9), false).isEmpty(), "feed");
            for (int i = 0; i < 8; i++)
                h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.DIGESTED, "digestion " + i);
            h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.OUTLET_FULL, "outlet must stop work");
            var hatchAt = BiogasDigester.cell(master, BiogasDigester.HATCH).orElseThrow();
            var domeAt = BiogasDigester.cell(master, BiogasDigester.DOME).orElseThrow();
            var gas = DigesterFeed.Spec.of(BiogasDigester.ID).gas(2000).orElseThrow();
            for (int pass = 0; pass < 2; pass++) {
                var saved = master.saveWithFullMetadata(level.registryAccess());
                var replacement = BlockEntity.loadStatic(controller, level.getBlockState(controller), saved, level.registryAccess());
                h.assertTrue(replacement instanceof FormedMasterBlockEntity && replacement != master, "deserialization failed");
                level.removeBlockEntity(controller);
                level.setBlockEntity(replacement);
                master = (FormedMasterBlockEntity) replacement;
                h.assertTrue(level.getBlockEntity(controller) == master && master.controllerPos().equals(controller)
                        && master.definition().equals(BiogasDigester.ID), "owner identity changed");
                h.assertTrue(KeptStores.claimed(level, hatchAt) && KeptStores.claimed(level, domeAt)
                        && KeptStores.access(master, Capabilities.ItemHandler.BLOCK, hatchAt) != null
                        && KeptStores.access(master, Capabilities.FluidHandler.BLOCK, domeAt) != null, "owner lost kept stores");
                dome = BiogasDigester.dome(master, level);
                h.assertTrue(BiogasDigester.load(master) == 1 && master.data().getFloat(BiogasDigester.SLUDGE) == 8
                        && dome != null && dome.getFluidInTank(0).getAmount() == 2000
                        && FluidStack.isSameFluidSameComponents(dome.getFluidInTank(0), gas), "work changed on reload " + pass);
                h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.OUTLET_FULL
                        && BiogasDigester.load(master) == 1 && master.data().getFloat(BiogasDigester.SLUDGE) == 8
                        && dome.getFluidInTank(0).getAmount() == 2000, "blocked work replayed " + pass);
            }
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }
}
