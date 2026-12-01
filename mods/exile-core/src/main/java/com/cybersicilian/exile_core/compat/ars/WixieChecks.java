package com.cybersicilian.exile_core.compat.ars;

import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Wixie cauldron bodies of {@code WixieGameTest} (#1155); only loaded when Ars Nouveau is. */
public final class WixieChecks {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private WixieChecks() {}

    private static WixieCauldronTile cauldron(GameTestHelper helper) {
        helper.setBlock(AT, BlockRegistry.WIXIE_CAULDRON.get());
        if (helper.getBlockEntity(AT) instanceof WixieCauldronTile tile) return tile;
        throw new GameTestAssertException("No wixie cauldron at the test spot");
    }

    /** A brewable vanilla potion gives the cauldron nothing to make; a shaped crafting result still does. */
    public static void craftsButNeverBrews(GameTestHelper helper) {
        WixieCauldronTile tile = cauldron(helper);
        if (!tile.getRecipesForStack(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)).isEmpty())
            throw new GameTestAssertException("The wixie cauldron offered to brew a potion");
        ItemStack crafted = helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .map(h -> h.value()).filter(r -> r instanceof ShapedRecipe)
                .map(r -> r.getResultItem(helper.getLevel().registryAccess())).filter(s -> !s.isEmpty())
                .findFirst().orElseThrow(() -> new GameTestAssertException("No shaped recipe loaded"));
        if (tile.getRecipesForStack(crafted).isEmpty())
            throw new GameTestAssertException("The wixie cauldron found no recipe for " + crafted);
        helper.succeed();
    }
}
