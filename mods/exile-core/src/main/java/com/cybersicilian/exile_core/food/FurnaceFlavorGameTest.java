package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mixin.AbstractFurnaceAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import com.cybersicilian.exile_core.smelting.ThermalRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Flavor reaches the furnace (#3032): savoury potatoes bake into a dish that grades higher than bland ones
 * ({@link FurnaceFlavor}, tallied by {@code FurnaceLoadMixin}), and an emptied output slot starts a new tally. The vanilla
 * furnace is retired and never ticks, so each smelt runs through {@code burn} directly, as in {@code StationLoadsGameTest}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FurnaceFlavorGameTest {
    private static final int GRADE = 1;

    private FurnaceFlavorGameTest() {}

    @GameTest(template = "empty")
    public static void aSavouryPotatoBakesAFinerDish(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        RecipeHolder<?> recipe = level.getRecipeManager()
                .getRecipeFor(ThermalRecipe.FIRING.get(), new SingleRecipeInput(new ItemStack(Items.POTATO)), level).orElse(null);
        if (recipe == null) {
            ExileCore.LOGGER.info("FurnaceFlavorGameTest: no potato smelting recipe; skipped");
            h.succeed();
            return;
        }
        AbstractFurnaceBlockEntity savoury = furnace(h, new BlockPos(1, 2, 1));
        AbstractFurnaceBlockEntity bland = furnace(h, new BlockPos(3, 2, 1));
        bake(h, savoury, recipe, true, 2);
        bake(h, bland, recipe, false, 2);
        int good = FurnaceFlavor.grade(savoury, GRADE);
        int plain = FurnaceFlavor.grade(bland, GRADE);
        h.assertTrue(good > plain, "the savoury bake should grade higher, got " + good + " against " + plain);
        ((AbstractFurnaceAccess) savoury).exile$items().set(2, ItemStack.EMPTY);   // the cook took the batch
        bake(h, savoury, recipe, false, 1);
        h.assertTrue(FurnaceFlavor.grade(savoury, GRADE) == plain, "a bland bake into an emptied slot should grade plain");
        h.succeed();
    }

    private static AbstractFurnaceBlockEntity furnace(GameTestHelper h, BlockPos at) {
        h.setBlock(at, Blocks.FURNACE);
        if (!(h.<BlockEntity>getBlockEntity(at) instanceof AbstractFurnaceBlockEntity furnace)) {
            throw new IllegalStateException("no furnace block entity at " + at);
        }
        return furnace;
    }

    private static void bake(GameTestHelper h, AbstractFurnaceBlockEntity furnace, RecipeHolder<?> recipe, boolean savoury, int n) {
        NonNullList<ItemStack> items = ((AbstractFurnaceAccess) furnace).exile$items();
        for (int i = 0; i < n; i++) {
            ItemStack potato = new ItemStack(Items.POTATO);
            if (savoury) potato.set(ExileFood.SAVOURY.get(), Unit.INSTANCE);
            items.set(0, potato);
            h.assertTrue(AbstractFurnaceAccess.exile$burn(h.getLevel().registryAccess(), recipe, items, furnace.getMaxStackSize(), furnace),
                    "smelt " + (i + 1) + " ran");
        }
    }
}
