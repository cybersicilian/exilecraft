package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1589: asked for an item, the listening shelf answers from the chest that holds it and not from the barrel that
 * doesn't; asked for something nobody holds, nothing answers.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ListeningShelfGameTest {
    private ListeningShelfGameTest() {}

    private static final BlockPos SHELF = new BlockPos(2, 2, 2);
    private static final BlockPos CHEST = new BlockPos(0, 2, 0);
    private static final BlockPos BARREL = new BlockPos(4, 2, 0);

    @GameTest(template = "empty")
    public static void theStoreHoldingTheItemAnswers(GameTestHelper h) {
        h.setBlock(SHELF, StorageRegistry.LISTENING_SHELF.get());
        h.setBlock(CHEST, Blocks.CHEST);
        h.setBlock(BARREL, Blocks.BARREL);
        put(h, CHEST, new ItemStack(Items.DIAMOND, 3));
        put(h, BARREL, new ItemStack(Items.DIRT, 16));

        List<BlockPos> found = ListeningShelfBlock.ask(h.getLevel(), h.absolutePos(SHELF), new ItemStack(Items.DIAMOND));
        h.assertTrue(found.contains(h.absolutePos(CHEST)), "the chest holding diamonds should answer: " + found);
        h.assertFalse(found.contains(h.absolutePos(BARREL)), "the barrel holds no diamonds");
        h.assertTrue(ListeningShelfBlock.ask(h.getLevel(), h.absolutePos(SHELF), new ItemStack(Items.EMERALD)).isEmpty(),
                "nobody holds an emerald");
        h.succeed();
    }

    private static void put(GameTestHelper h, BlockPos at, ItemStack stack) {
        if (!(h.getBlockEntity(at) instanceof BaseContainerBlockEntity box)) throw new IllegalStateException("no container at " + at);
        box.setItem(0, stack);
    }
}
