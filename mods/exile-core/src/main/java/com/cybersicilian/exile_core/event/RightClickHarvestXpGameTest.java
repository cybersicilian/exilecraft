package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.progress.ProgressTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Right-click harvest pays Farming XP the way breaking does (#101). The harvests here post RightClickHarvest 4.7.2's
 * own events in its order (break event, place event on the ripe crop, replant at age 0), so the test needs no
 * RightClickHarvest jar. Every repeat harvest pays (its place event must not mark the crop as player-placed), and a
 * harvest whose place check is refused pays nothing (the crop never changed).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RightClickHarvestXpGameTest {
    private static final CropBlock WHEAT = (CropBlock) Blocks.WHEAT;

    private RightClickHarvestXpGameTest() {}

    @GameTest(template = "empty")
    public static void everyRepeatHarvestPaysFarmingXp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = MockPlayers.join(helper, "rch_repeat");
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
        long[] xp = {ExileXp.of(p).xp(Skill.FARMING)};
        int[] replanted = {0};
        Runnable harvestPays = () -> {
            long now = ExileXp.of(p).xp(Skill.FARMING);
            if (now <= xp[0]) MockPlayers.leave(p);
            helper.assertTrue(now > xp[0], "a right-click harvest paid no Farming XP (" + xp[0] + " -> " + now + ")");
            xp[0] = now;
            assertCrops(helper, p, ++replanted[0]);
        };
        helper.startSequence()
                .thenExecute(() -> harvest(level, pos, p, true)).thenIdle(2).thenExecute(harvestPays)
                .thenExecute(() -> harvest(level, pos, p, true)).thenIdle(2).thenExecute(harvestPays)
                .thenExecute(() -> harvest(level, pos, p, true)).thenIdle(2).thenExecute(harvestPays)
                .thenExecute(() -> MockPlayers.leave(p))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void refusedHarvestPaysNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = MockPlayers.join(helper, "rch_refused");
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
        long start = ExileXp.of(p).xp(Skill.FARMING);
        helper.startSequence()
                .thenExecute(() -> harvest(level, pos, p, false)).thenIdle(2)
                .thenExecute(() -> {
                    long now = ExileXp.of(p).xp(Skill.FARMING);
                    assertCrops(helper, p, 0);
                    MockPlayers.leave(p);
                    helper.assertTrue(now == start, "a refused harvest paid Farming XP (" + start + " -> " + now + ")");
                })
                .thenSucceed();
    }

    private static void assertCrops(GameTestHelper helper, ServerPlayer p, int expected) {
        var tallies = p.getData(ProgressTriggers.TALLIES);
        int replanted = tallies.get("hint|exile_core:replant|minecraft:wheat");
        int placed = tallies.get("hint|place|#minecraft:crops");
        if (replanted != expected || placed != 0) MockPlayers.leave(p);
        helper.assertTrue(replanted == expected, "expected " + expected + " replants, got " + replanted);
        helper.assertTrue(placed == 0, "a harvest permission check counted as planting a crop");
    }

    /** A ripe wheat harvested as RightClickHarvest does it; {@code allowed} false stands for a refused place check. */
    private static void harvest(ServerLevel level, BlockPos pos, ServerPlayer p, boolean allowed) {
        BlockState ripe = WHEAT.getStateForAge(WHEAT.getMaxAge());
        level.setBlockAndUpdate(pos, ripe);
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, ripe, p)).isCanceled()) return;
        BlockSnapshot standing = BlockSnapshot.create(level.dimension(), level, pos);
        boolean refused = NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(standing, level.getBlockState(pos.below()), p)).isCanceled();
        if (allowed && !refused) level.setBlockAndUpdate(pos, WHEAT.getStateForAge(0));
    }
}
