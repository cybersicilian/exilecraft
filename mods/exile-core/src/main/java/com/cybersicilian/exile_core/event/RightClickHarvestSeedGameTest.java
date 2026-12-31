package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * RightClickHarvest 4.7.2 replants a crop even when no seed dropped (#2944, from #101). It takes the replant from the
 * drops when the seed is there, so a crop whose ripe loot can yield its seed costs one seed per harvest; a crop whose
 * loot never yields it would replant for free. This test rolls every RightClickHarvest-covered crop's ripe loot
 * {@value #ROLLS} times (no tool) and fails on any whose seed (its pick-block item) never drops. Fix such a crop's
 * loot table. A fruit that regrows on the same plant must yield produce. For other exceptions, use {@code #rightclickharvest:blacklist} or {@code exile/right_click_harvest.json}'s
 * {@code exempt} with its reason. Crops Exile Core harvests itself ({@link HarvestEvents}) are not RightClickHarvest's.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RightClickHarvestSeedGameTest {
    private static final int ROLLS = 64;

    private RightClickHarvestSeedGameTest() {}

    @GameTest(template = "empty")
    public static void everyReplantedCropDropsItsSeed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        Set<String> exempt = RightClickHarvestGameTest.exempt(level.getServer().getResourceManager());
        List<String> free = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState ripe = ripe(block);
            if (ripe == null || RightClickHarvestGameTest.exempted(ripe, exempt)) continue;
            if (ripe.is(HarvestEvents.REGROWS)) {
                // This is a picking surface on a living plant. Test the actual produce, not its pick-block.
                boolean fruit = false;
                for (int i = 0; i < ROLLS && !fruit; i++) {
                    fruit = Block.getDrops(ripe, level, pos, null, null, ItemStack.EMPTY).stream()
                            .anyMatch(stack -> !stack.isEmpty() && !stack.is(Items.WHEAT_SEEDS));
                }
                if (!fruit) free.add(BuiltInRegistries.BLOCK.getKey(block) + " (no produce on the stem)");
                continue;
            }
            Item seed = seed(level, pos, ripe);
            if (seed == Items.AIR || !drops(level, pos, ripe, seed)) {
                free.add(BuiltInRegistries.BLOCK.getKey(block) + " (seed " + BuiltInRegistries.ITEM.getKey(seed) + ")");
            }
        }
        if (free.isEmpty()) helper.succeed();
        else helper.fail(free.size() + " crops missing planting stock or produce: " + String.join(", ", free));
    }

    /** The ripe state of a crop RightClickHarvest replants, or null for any other block. */
    private static BlockState ripe(Block block) {
        BlockState s = block.defaultBlockState();
        if (s.is(HarvestEvents.ON_USE) || s.is(HarvestEvents.LOWER_HALF)) return null;
        if (block instanceof CropBlock crop) return s.is(RightClickHarvestGameTest.RCH_BLACKLIST) ? null : crop.getStateForAge(crop.getMaxAge());
        if (block instanceof NetherWartBlock) return s.setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE);
        return null;
    }

    /** The item RightClickHarvest replants from: the crop's pick-block item (a crop's seed). */
    private static Item seed(ServerLevel level, BlockPos pos, BlockState ripe) {
        try {
            return ripe.getBlock().getCloneItemStack(level, pos, ripe).getItem();
        } catch (RuntimeException ex) {
            return Items.AIR;
        }
    }

    private static boolean drops(ServerLevel level, BlockPos pos, BlockState ripe, Item seed) {
        for (int i = 0; i < ROLLS; i++) {
            for (ItemStack stack : Block.getDrops(ripe, level, pos, null, null, ItemStack.EMPTY)) {
                if (stack.is(seed)) return true;
            }
        }
        return false;
    }
}
