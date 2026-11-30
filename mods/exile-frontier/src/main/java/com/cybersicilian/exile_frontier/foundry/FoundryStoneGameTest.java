package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Foundry stone's mining rule (#65): about an hour a block with a good pickaxe, obsidian's pace with a breaker.
 * Exile Tinkers registers the real breaker test (head material in {@code #exile_tinkers:foundry_breakers}); here a
 * stand-in test accepts a marked pickaxe. Run with {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FoundryStoneGameTest {
    private static final String MARK = "exile_frontier_test_breaker";
    private static boolean registered;

    private FoundryStoneGameTest() {
    }

    @GameTest(template = "empty")
    public static void onlyABreakerCutsFoundryStone(GameTestHelper helper) {
        if (!registered) {
            FoundryStone.registerBreaker(stack -> stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                    .contains(MARK));
            registered = true;
        }
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, FrontierRegistries.FOUNDRY_BRICKS.get());
        BlockState foundry = helper.getBlockState(at);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setOnGround(true); // mining in the air is five times slower

        ItemStack plain = new ItemStack(Items.NETHERITE_PICKAXE);
        double plainMinutes = minutes(helper, player, plain, foundry, at);
        helper.assertTrue(plainMinutes > 30 && plainMinutes < 120,
                "a netherite pickaxe takes " + plainMinutes + " minutes, not about an hour");

        ItemStack breaker = new ItemStack(Items.NETHERITE_PICKAXE);
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(MARK, true);
        breaker.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        double breakerMinutes = minutes(helper, player, breaker, foundry, at);
        helper.setBlock(at, Blocks.OBSIDIAN);
        double obsidianMinutes = minutes(helper, player, plain, helper.getBlockState(at), at);
        helper.assertTrue(Math.abs(breakerMinutes - obsidianMinutes) < 0.01,
                "a breaker takes " + breakerMinutes + " minutes; obsidian takes " + obsidianMinutes);
        helper.succeed();
    }

    /** Minutes to break the block in place, from the per-tick progress the game itself uses. */
    private static double minutes(GameTestHelper helper, Player player, ItemStack tool, BlockState state, BlockPos at) {
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        float perTick = state.getDestroyProgress(player, helper.getLevel(), helper.absolutePos(at));
        return 1.0 / perTick / 20.0 / 60.0;
    }
}
