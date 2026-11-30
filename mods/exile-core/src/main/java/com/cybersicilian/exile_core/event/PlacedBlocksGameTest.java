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
 * A block a player placed pays no work XP when broken again; the same block left by the world still pays (#81). Ore pays
 * at once. Stone's 1 XP is half a point at a fresh player's 0.5x meal multiplier, so it pays on the second block: the
 * fraction carries to the next award (#1119).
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

    @GameTest(template = "empty")
    public static void placedStonePaysNoMiningXp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = MockPlayers.join(helper, "placed_stone");
        BlockPos[] placed = {helper.absolutePos(new BlockPos(1, 2, 1)), helper.absolutePos(new BlockPos(1, 2, 3))};
        BlockPos[] natural = {helper.absolutePos(new BlockPos(3, 2, 1)), helper.absolutePos(new BlockPos(3, 2, 3))};
        for (BlockPos at : placed) {
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, at);
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            EventHooks.onBlockPlace(p, before, Direction.UP);
        }
        for (BlockPos at : natural) level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        try {
            long start = ExileXp.of(p).xp(Skill.MINING);
            for (BlockPos at : placed) p.gameMode.destroyBlock(at);
            long afterPlaced = ExileXp.of(p).xp(Skill.MINING);
            for (BlockPos at : natural) p.gameMode.destroyBlock(at);
            long afterNatural = ExileXp.of(p).xp(Skill.MINING);
            helper.assertTrue(afterPlaced == start, "placed stone paid Mining XP (" + start + " -> " + afterPlaced + ")");
            helper.assertTrue(afterNatural > afterPlaced, "the world's stone paid no Mining XP (x"
                    + ExileXp.of(p).multiplier() + ", carrying " + ExileXp.of(p).xpCarry().carried(Skill.MINING) + ")");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
