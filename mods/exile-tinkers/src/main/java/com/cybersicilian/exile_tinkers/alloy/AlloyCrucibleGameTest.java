package com.cybersicilian.exile_tinkers.alloy;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.tconstruct.library.recipe.alloying.IMutableAlloyTank;
import slimeknights.tconstruct.smeltery.block.entity.module.alloying.MultiAlloyingModule;
import slimeknights.tconstruct.smeltery.block.entity.module.alloying.SingleAlloyingModule;

/**
 * Alloying needs the Keeper's Crucible (#930): molten cobalt and debris (Tinkers' manyullyn recipe, 1200 °C) in an
 * alloyer's or a smeltery's alloy step make nothing until the crucible is set beside the block, then make manyullyn.
 * The smeltery's shell scan finds a crucible in or against the walls and ignores one inside.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class AlloyCrucibleGameTest {
    private static final ResourceLocation CRUCIBLE = ResourceLocation.fromNamespaceAndPath("exile_frontier", "keepers_crucible");
    private static final ResourceLocation ALLOYER = ResourceLocation.fromNamespaceAndPath("tconstruct", "scorched_alloyer");

    private AlloyCrucibleGameTest() {
    }

    @GameTest(template = "empty")
    public static void alloyingWaitsForTheCrucible(GameTestHelper helper) {
        Block crucible = BuiltInRegistries.BLOCK.get(CRUCIBLE);
        helper.assertTrue(crucible != Blocks.AIR, "the Keeper's Crucible is a block");
        ItemStack held = new ItemStack(crucible);
        helper.assertTrue(held.getItem().getCraftingRemainingItem(held).is(held.getItem()),
                "a crafting grid hands the crucible back, so kindling it never costs alloying");
        BlockPos at = new BlockPos(1, 1, 1);
        Block alloyerBlock = BuiltInRegistries.BLOCK.get(ALLOYER);
        helper.assertTrue(alloyerBlock != Blocks.AIR, "Tinkers' alloyer is registered as " + ALLOYER);
        helper.setBlock(at, alloyerBlock);
        MantleBlockEntity owner = (MantleBlockEntity) helper.getBlockEntity(at);
        TestTank single = TestTank.manyullynInputs();
        TestTank multi = TestTank.manyullynInputs();
        SingleAlloyingModule alloyer = new SingleAlloyingModule(owner, single);
        MultiAlloyingModule smelteryStep = new MultiAlloyingModule(owner, multi);
        helper.assertFalse(alloyer.canAlloy(), "no crucible: the alloyer won't alloy");
        alloyer.doAlloy();
        smelteryStep.doAlloy();
        helper.assertTrue(single.manyullyn() == 0 && multi.manyullyn() == 0, "no crucible: no manyullyn");
        helper.setBlock(at.east(), crucible);
        helper.assertTrue(alloyer.canAlloy(), "with the crucible beside it, it alloys");
        alloyer.doAlloy();
        smelteryStep.doAlloy();
        helper.assertTrue(single.manyullyn() > 0, "the alloyer made manyullyn");
        helper.assertTrue(multi.manyullyn() > 0, "the smeltery's alloy step made manyullyn");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void smelteryShellFindsTheCrucible(GameTestHelper helper) {
        Block crucible = BuiltInRegistries.BLOCK.get(CRUCIBLE);
        BlockPos min = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos max = helper.absolutePos(new BlockPos(4, 3, 4));
        BlockPos minInside = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos maxInside = helper.absolutePos(new BlockPos(3, 3, 3));
        helper.setBlock(new BlockPos(2, 2, 2), crucible);
        helper.assertFalse(AlloyCrucible.inShell(helper.getLevel(), min, max, minInside, maxInside), "one dropped inside doesn't count");
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
        helper.setBlock(new BlockPos(0, 2, 2), crucible);
        helper.assertTrue(AlloyCrucible.inShell(helper.getLevel(), min, max, minInside, maxInside), "one built into the wall counts");
        helper.setBlock(new BlockPos(0, 2, 2), Blocks.AIR);
        helper.setBlock(new BlockPos(5, 2, 2), crucible);
        helper.assertTrue(AlloyCrucible.inShell(helper.getLevel(), min, max, minInside, maxInside), "one set against the wall counts");
        helper.succeed();
    }

    /** An alloy tank in memory: one fluid per tank, always hot enough, always room. */
    private static final class TestTank implements IMutableAlloyTank {
        private final List<FluidStack> fluids = new ArrayList<>();

        static TestTank manyullynInputs() {
            TestTank tank = new TestTank();
            tank.fluids.add(fluid("molten_cobalt", 270));
            tank.fluids.add(fluid("molten_debris", 90));
            return tank;
        }

        private static FluidStack fluid(String name, int amount) {
            return new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("tconstruct", name)), amount);
        }

        int manyullyn() {
            return fluids.stream().filter(f -> BuiltInRegistries.FLUID.getKey(f.getFluid()).getPath().equals("molten_manyullyn"))
                    .mapToInt(FluidStack::getAmount).sum();
        }

        @Override
        public int getTemperature() {
            return 1500;
        }

        @Override
        public int getTanks() {
            return fluids.size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank < fluids.size() ? fluids.get(tank) : FluidStack.EMPTY;
        }

        @Override
        public boolean canFit(FluidStack fluid, int removed) {
            return true;
        }

        @Override
        public FluidStack drain(int tank, FluidStack fluid) {
            FluidStack held = fluids.get(tank);
            int taken = Math.min(held.getAmount(), fluid.getAmount());
            held.shrink(taken);
            return held.copyWithAmount(taken);
        }

        @Override
        public int fill(FluidStack fluid) {
            fluids.add(fluid.copy());
            return fluid.getAmount();
        }
    }
}
