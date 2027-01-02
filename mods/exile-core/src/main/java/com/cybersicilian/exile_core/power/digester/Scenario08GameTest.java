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

/** Source-only proposal: exercise earned residue with a genuinely full outlet. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario08GameTest {
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "biogas_digester", timeoutTicks = 100)
    public static void blockedOutletRetainsEarnedResidueOnUnform(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(BiogasDigester.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing digester parts");
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElseThrow();
        var b = pattern.bounds(0);
        var controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        var area = new AABB(controller).inflate(3);
        var existingItems = new java.util.HashSet<>(level.getEntitiesOfClass(ItemEntity.class, area));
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
            h.assertTrue(outlet.getSlots() > 0, "outlet must have slots");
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
            h.assertTrue(BiogasDigester.fitting(8, 64, 62.75f, .5f) == 2, "fractional fit");
            var domeAt = BiogasDigester.cell(master, BiogasDigester.DOME).orElseThrow();
            level.destroyBlock(shell, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "still formed");
            var standing = level.getCapability(Capabilities.FluidHandler.BLOCK, domeAt, null);
            h.assertTrue(standing != null && standing.getFluidInTank(0).getAmount() == 2000 &&
                    net.neoforged.neoforge.fluids.FluidStack.isSameFluidSameComponents(standing.getFluidInTank(0), gas), "gas lost on unform");
            var drops = level.getEntitiesOfClass(ItemEntity.class, area, e -> !existingItems.contains(e));
            int rot = drops.stream().filter(e -> e.getItem().is(ExileFood.ROT.get())).mapToInt(e -> e.getItem().getCount()).sum();
            int meal = drops.stream().filter(e -> e.getItem().is(Items.BONE_MEAL)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(rot == 1 && meal == 2, "unformed charge must return one rot and two whole sludge");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            for (var item : level.getEntitiesOfClass(ItemEntity.class, area, e -> !existingItems.contains(e))) item.discard();
        }
    }
}
