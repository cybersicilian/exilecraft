package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The charcoal pit's steps (process registry: charcoal_pit, #2571): a pile of placed logs sealed in stone but for its
 * top log lights through that log, smoulders its half day and leaves charcoal piles that break into charcoal; a pile
 * with an open face won't light.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CharcoalPitGameTest {
    /** The pile: two logs one above the other, at (2,2,2) and (2,3,2); the firepit goes on top at (2,4,2). */
    private static final BlockPos LOW = new BlockPos(2, 2, 2), TOP = LOW.above(), FIRE = TOP.above();

    private CharcoalPitGameTest() {}

    /** 1-2: the logs stacked and sealed in stone, every face but the top log's upper one. */
    private static void pile(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++)
            for (int y = 1; y <= 3; y++)
                for (int z = 1; z <= 3; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        helper.setBlock(LOW, Blocks.OAK_LOG);
        helper.setBlock(TOP, Blocks.OAK_LOG);
        helper.setBlock(FIRE, Blocks.AIR);
    }

    @GameTest(template = "empty")
    public static void aSealedPileCharsIntoCharcoal(GameTestHelper helper) {
        pile(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer p = MockPlayers.join(helper, "collier");
        try {
            // 3: light the top log; the firepit stands on it and smoulders
            if (!CharcoalPitBlockEntity.tryLight(level, helper.absolutePos(TOP), p)) {
                helper.fail("a sealed pile of two logs wouldn't light");
                return;
            }
            helper.assertBlockPresent(PotteryRegistry.CHARCOAL_PIT.get(), FIRE);
            BlockPos fire = helper.absolutePos(FIRE);
            for (int i = 0; i <= CharcoalPitBlockEntity.TICKS && level.getBlockEntity(fire) instanceof CharcoalPitBlockEntity pit; i++) {
                CharcoalPitBlockEntity.serverTick(level, fire, level.getBlockState(fire), pit);
            }
            // 4: it has gone out, and the logs are charcoal piles that break into charcoal
            helper.assertBlockNotPresent(PotteryRegistry.CHARCOAL_PIT.get(), FIRE);
            helper.assertBlockPresent(PotteryRegistry.CHARCOAL_PILE.get(), LOW);
            helper.assertBlockPresent(PotteryRegistry.CHARCOAL_PILE.get(), TOP);
            level.destroyBlock(helper.absolutePos(TOP), true);   // helper.destroyBlock drops nothing (#2917)
            helper.assertItemEntityPresent(Items.CHARCOAL, TOP, 2.0);
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty")
    public static void aPileWithAnOpenFaceWontLight(GameTestHelper helper) {
        pile(helper);
        helper.setBlock(LOW.east(), Blocks.AIR);   // air gets in at the side of the low log
        ServerPlayer p = MockPlayers.join(helper, "careless_collier");
        try {
            if (CharcoalPitBlockEntity.tryLight(helper.getLevel(), helper.absolutePos(TOP), p)) {
                helper.fail("a pile open at one side lit");
                return;
            }
            helper.assertBlockNotPresent(PotteryRegistry.CHARCOAL_PIT.get(), FIRE);
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
