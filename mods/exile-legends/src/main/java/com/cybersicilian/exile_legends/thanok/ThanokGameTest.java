package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rising of Thanok (#2267): the winch holds until gangs enough are unchained, then cutting it frees Thanok, and a
 * free Thanok's hearth opens for nothing. Written, not run.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThanokGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private ThanokGameTest() {}

    @GameTest(template = "empty")
    public static void theWinchHoldsUntilGangsEnoughAreUnchained(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ThanokState state = ThanokState.get(level.getServer());
        state.reset();
        ServerPlayer p = MockPlayers.join(h, "thanok_rebel");
        BlockPos at = h.absolutePos(AT);
        String wrong = null;
        if (ThanokRising.cut(p, level, at)) wrong = "the winch was cut with no gang unchained";
        for (int i = 0; wrong == null && i < ThanokRising.GANGS_TO_RISE; i++) ThanokRising.unchain(p, level, at);
        if (wrong == null && !ThanokRising.wanted(p)) wrong = "the overseers do not know who broke the posts";
        if (wrong == null && !ThanokRising.cut(p, level, at)) wrong = "the winch held with the gangs up";
        if (wrong == null && !state.free()) wrong = "the winch was cut and Thanok is not free";
        if (wrong == null && ThanokRising.wanted(p)) wrong = "a free Thanok still hunts its rebels";
        state.reset();
        MockPlayers.leave(p);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aFreeThanoksHearthOpensForNothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ThanokState state = ThanokState.get(level.getServer());
        state.reset();
        state.setFree();
        ServerPlayer p = MockPlayers.join(h, "thanok_smith");
        BlockPos at = h.absolutePos(AT);
        level.setBlockAndUpdate(at, ThanokInit.HEARTH.get().defaultBlockState());
        boolean opened = MagmaHearthBlock.open(p, level, at);
        boolean lit = level.getBlockState(at).getValue(MagmaHearthBlock.LIT);
        state.reset();
        MockPlayers.leave(p);
        if (!opened || !lit) h.fail("a free Thanok's hearth stayed shut");
        else h.succeed();
    }
}
