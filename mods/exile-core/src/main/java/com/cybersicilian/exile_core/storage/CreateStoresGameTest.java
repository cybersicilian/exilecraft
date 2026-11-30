package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Create's item vault keeps the chest rule (#919): cobblestone offered to it comes back, an iron ingot goes in. Names
 * the vault by id only, so the test passes (skips) without Create (run with {@code -PwithMagic}, which loads Create).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CreateStoresGameTest {
    private static final ResourceLocation VAULT = ResourceLocation.fromNamespaceAndPath("create", "item_vault");

    private CreateStoresGameTest() {}

    @GameTest(template = "empty")
    public static void vaultRefusesCobblestone(GameTestHelper helper) {
        Block vault = BuiltInRegistries.BLOCK.get(VAULT);
        if (vault == Blocks.AIR) {
            helper.succeed();
            return;
        }
        BlockPos rel = new BlockPos(1, 2, 1);
        helper.setBlock(rel, vault);
        helper.runAfterDelay(2, () -> {
            IItemHandler store = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(rel), null);
            if (store == null) {
                helper.fail("The item vault exposes no item handler");
                return;
            }
            ItemStack cobble = new ItemStack(Items.COBBLESTONE, 16);
            ItemStack left = store.insertItem(0, cobble.copy(), false);
            helper.assertTrue(left.getCount() == 16, "The vault took " + (16 - left.getCount()) + " cobblestone");
            ItemStack iron = store.insertItem(0, new ItemStack(Items.IRON_INGOT, 4), false);
            helper.assertTrue(iron.isEmpty(), "The vault refused iron ingots too");
            helper.succeed();
        });
    }
}
