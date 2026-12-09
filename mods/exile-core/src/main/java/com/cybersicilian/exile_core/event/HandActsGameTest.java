package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.wiring.BreakerBlock;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hand verbs pay the skill their file names (#2145, {@link HandActs}): a tripped breaker thrown back trains Engineering
 * and opening a closed one by hand doesn't; a verb repeated inside its ration pays once; a deal's Trade XP grows only
 * by its order of magnitude; a factory pays its first walk-in once; a watered field's harvest trains Hydrology.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HandActsGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private HandActsGameTest() {}

    private static long xp(ServerPlayer p, Skill s) { return ExileXp.of(p).xp(s); }

    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel) {
        BlockPos abs = h.absolutePos(rel);
        h.getLevel().getBlockState(abs).useWithoutItem(h.getLevel(), p,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
    }

    @GameTest(template = "empty", batch = "hand_acts")
    public static void throwingATrippedBreakerBackTrainsEngineering(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "breaker_hand");
        try {
            h.setBlock(AT, Wiring.BREAKER.get().defaultBlockState().setValue(BreakerBlock.TRIPPED, true));
            long before = xp(p, Skill.ENGINEERING);
            use(h, p, AT);
            h.assertBlockProperty(AT, BreakerBlock.TRIPPED, false);
            h.assertTrue(xp(p, Skill.ENGINEERING) > before, "resetting a tripped breaker paid no Engineering XP");
            long reset = xp(p, Skill.ENGINEERING);
            use(h, p, AT);   // a closed breaker thrown open by hand: no XP
            h.assertValueEqual(reset, xp(p, Skill.ENGINEERING), "opening a closed breaker by hand paid Engineering XP");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "hand_acts")
    public static void aRepeatedVerbInsideItsRationPaysOnce(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "wire_hand");
        try {
            long before = xp(p, Skill.ENGINEERING);
            HandActs.wireTurned(p);
            long once = xp(p, Skill.ENGINEERING);
            h.assertTrue(once > before, "turning a wire's side paid no Engineering XP");
            for (int i = 0; i < 10; i++) HandActs.wireTurned(p);
            h.assertValueEqual(once, xp(p, Skill.ENGINEERING), "a wrench spun in place kept paying");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "hand_acts")
    public static void tradeXpGrowsByTheDealsOrderOfMagnitude(GameTestHelper h) {
        h.assertValueEqual(1, HandActs.level(1), "level of a 1-garnet deal");
        h.assertValueEqual(1, HandActs.level(9), "level of a 9-garnet deal");
        h.assertValueEqual(2, HandActs.level(10), "level of a 10-garnet deal");
        h.assertValueEqual(5, HandActs.level(10_000), "level of a sapphire bead's deal");
        ServerPlayer small = MockPlayers.join(h, "trade_small"), large = MockPlayers.join(h, "trade_large");
        try {
            long s0 = xp(small, Skill.TRADE), l0 = xp(large, Skill.TRADE);
            HandActs.traded(small, 5);
            HandActs.traded(large, 50_000);
            long s = xp(small, Skill.TRADE) - s0, l = xp(large, Skill.TRADE) - l0;
            h.assertTrue(s > 0, "a small deal paid no Trade XP");
            h.assertTrue(l > s && l < s * 10_000, "Trade XP did not grow by the log of the deal (" + s + " vs " + l + ")");
            long after = xp(small, Skill.TRADE);
            HandActs.traded(small, 0);
            h.assertValueEqual(after, xp(small, Skill.TRADE), "a deal worth nothing paid Trade XP");
            h.succeed();
        } finally {
            MockPlayers.leave(small);
            MockPlayers.leave(large);
        }
    }

    @GameTest(template = "empty", batch = "hand_acts")
    public static void aFactoryPaysItsFirstWalkInOnce(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "factory_hand");
        try {
            BlockPos a = h.absolutePos(AT), b = a.east(20);
            long before = xp(p, Skill.ENGINEERING);
            HandActs.factoryEntered(p, a);
            long first = xp(p, Skill.ENGINEERING);
            h.assertTrue(first > before, "the first walk into a factory paid no Engineering XP");
            HandActs.factoryEntered(p, a);
            h.assertValueEqual(first, xp(p, Skill.ENGINEERING), "the same factory paid twice");
            HandActs.factoryEntered(p, b);
            h.assertTrue(xp(p, Skill.ENGINEERING) > first, "a second factory paid nothing");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "hand_acts")
    public static void aWateredFieldsHarvestTrainsHydrology(GameTestHelper h) {
        Skill hydrology = Skill.require("hydrology");
        ServerPlayer p = MockPlayers.join(h, "field_hand");
        try {
            long before = xp(p, hydrology);
            HandActs.fieldHarvested(p);
            h.assertTrue(xp(p, hydrology) > before, "a watered field's harvest paid no Hydrology XP");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
