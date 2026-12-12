package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1082: a recipe card in a Create basin over a blaze burner, with a bucket of water, the card's makings and a glass
 * bottle a dose, fills the doses into the basin's output and takes what it used; the same basin cold brews nothing.
 * Passes without running when Create isn't loaded (Core-only runs).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BasinBrewsGameTest {
    private BasinBrewsGameTest() {}

    private static final BlockPos HOT = new BlockPos(1, 2, 1);
    private static final BlockPos COLD = new BlockPos(3, 2, 1);

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCardInAHeatedBasinBrewsAndACold(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) {
            h.succeed();
            return;
        }
        WithCreate.run(h);
    }

    /** Every Create-typed signature lives here, so NeoForge's scan of this holder never resolves them without Create (#2491). */
    private static final class WithCreate {
        private WithCreate() {}

        static void run(GameTestHelper h) {
            Arena.forceLoad(h, BlockPos.ZERO, COLD);
            RememberedBrewsGameTest.Found found = RememberedBrewsGameTest.find();
            int doses = AlchemyEffects.CFG.vialsPerBrew();
            h.setBlock(HOT.below(), block("create:blaze_burner").setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
            BasinBlockEntity hot = basin(h, HOT, found, doses);
            BasinBlockEntity cold = basin(h, COLD, found, doses);
            h.succeedWhen(() -> {
                int filled = 0;
                for (int i = 0; i < hot.getOutputInventory().getSlots(); i++) {
                    ItemStack s = hot.getOutputInventory().getStackInSlot(i);
                    if (s.get(AlchemyRegistry.BREW.get()) != null) filled += s.getCount();
                }
                h.assertTrue(filled == doses, "the heated basin filled " + filled + " of " + doses + " doses");
                h.assertTrue(count(hot, Items.GLASS_BOTTLE) == 0, "the bottles were not used up");
                h.assertTrue(count(hot, found.item()) == 0, "the makings were not used up");
                h.assertTrue(count(hot, AlchemyRegistry.RECIPE_CARD.get()) == 1, "the card should stay in the basin");
                h.assertTrue(water(hot) == 0, "the water was not drained");
                h.assertTrue(count(cold, Items.GLASS_BOTTLE) == doses && water(cold) == BasinBrews.BASE_MB,
                        "a cold basin must not brew");
            });
        }

        private static BasinBlockEntity basin(GameTestHelper h, BlockPos at, RememberedBrewsGameTest.Found found, int doses) {
            h.setBlock(at, block("create:basin"));
            if (!(h.getBlockEntity(at) instanceof BasinBlockEntity basin)) throw new IllegalStateException("no basin at " + at);
            basin.inputTank.getCapability().fill(new FluidStack(Fluids.WATER, BasinBrews.BASE_MB), IFluidHandler.FluidAction.EXECUTE);
            var in = basin.getInputInventory();
            in.insertItem(0, RecipeCardItem.stack(found.card()), false);
            in.insertItem(1, new ItemStack(found.item(), found.n()), false);
            in.insertItem(2, new ItemStack(Items.GLASS_BOTTLE, doses), false);
            return basin;
        }

        private static int count(BasinBlockEntity basin, net.minecraft.world.item.Item item) {
            int n = 0;
            var in = basin.getInputInventory();
            for (int i = 0; i < in.getSlots(); i++) if (in.getStackInSlot(i).is(item)) n += in.getStackInSlot(i).getCount();
            return n;
        }

        private static int water(BasinBlockEntity basin) {
            return basin.inputTank.getCapability().drain(new FluidStack(Fluids.WATER, BasinBrews.BASE_MB),
                    IFluidHandler.FluidAction.SIMULATE).getAmount();
        }
    }

    private static net.minecraft.world.level.block.state.BlockState block(String id) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        return b.defaultBlockState();
    }
}
