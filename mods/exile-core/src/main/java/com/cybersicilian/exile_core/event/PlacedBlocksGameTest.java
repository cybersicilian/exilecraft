package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A block a player placed pays no work XP when broken again; the same block left by the world still pays (#81). An ore,
 * not stone: stone's 1 XP floors to nothing at a fresh player's meal multiplier.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PlacedBlocksGameTest {
    private PlacedBlocksGameTest() {}

    @GameTest(template = "empty")
    public static void placedOrePaysNoMiningXp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = MockPlayers.join(helper, "placed_ore");
        BlockPos placed = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos natural = helper.absolutePos(new BlockPos(3, 2, 1));
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, placed);
        level.setBlockAndUpdate(placed, Blocks.IRON_ORE.defaultBlockState());
        EventHooks.onBlockPlace(p, before, Direction.UP);
        level.setBlockAndUpdate(natural, Blocks.IRON_ORE.defaultBlockState());
        try {
            long start = ExileXp.of(p).xp(Skill.MINING);
            p.gameMode.destroyBlock(placed);
            long afterPlaced = ExileXp.of(p).xp(Skill.MINING);
            p.gameMode.destroyBlock(natural);
            long afterNatural = ExileXp.of(p).xp(Skill.MINING);
            helper.assertTrue(afterPlaced == start, "placed ore paid Mining XP (" + start + " -> " + afterPlaced + ")");
            helper.assertTrue(afterNatural > afterPlaced, "the world's ore paid no Mining XP");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
