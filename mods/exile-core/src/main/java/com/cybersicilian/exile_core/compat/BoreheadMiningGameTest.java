package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A borehead's break pays its driver Mining (#2608), through {@link BoreheadMining} as Offroad's mixin calls it: the
 * world's ore pays the driver near it, the same ore set down by a player pays nothing, and with nobody in reach nothing
 * is paid. Runs without Offroad; the mixin's hook point is checked against its jar, not here.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BoreheadMiningGameTest {
    private BoreheadMiningGameTest() {}

    @GameTest(template = "empty")
    public static void boreheadPaysItsDriverMining(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos natural = h.absolutePos(new BlockPos(1, 2, 1)), placed = h.absolutePos(new BlockPos(3, 2, 1));
        BlockState ore = Blocks.IRON_ORE.defaultBlockState();
        level.setBlockAndUpdate(natural, ore);
        level.setBlockAndUpdate(placed, ore);
        PlacedBlocks.placed(level, placed, ore);
        ServerPlayer driver = MockPlayers.join(h, "borehead_driver");
        try {
            BlockPos seat = h.absolutePos(new BlockPos(2, 2, 4));
            driver.teleportTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5);
            long start = ExileXp.of(driver).xp(Skill.MINING);
            BoreheadMining.broke(level, placed, ore);
            long afterPlaced = ExileXp.of(driver).xp(Skill.MINING);
            BoreheadMining.broke(level, natural, ore);
            long afterNatural = ExileXp.of(driver).xp(Skill.MINING);
            h.assertTrue(afterPlaced == start, "placed ore paid the driver Mining (" + start + " -> " + afterPlaced + ")");
            h.assertTrue(afterNatural > afterPlaced, "the world's ore paid the driver no Mining");

            driver.teleportTo(seat.getX() + 0.5, seat.getY() + 40, seat.getZ() + 0.5);
            h.assertTrue(BoreheadMining.broke(level, natural, ore) == 0, "a player out of reach was paid");
        } finally {
            MockPlayers.leave(driver);
        }
        h.succeed();
    }
}
