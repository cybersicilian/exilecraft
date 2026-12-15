package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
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
 * free Thanok's hearth opens for nothing. The other end (#3460): one who has heard the plan can sell it to an
 * overseer, which pays, chains the gangs for good and opens the hearths to the seller; a known rebel cannot.
 * Written, not run.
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

    @GameTest(template = "empty")
    public static void theRisingCanBeSoldByOneWhoHeardIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ThanokState state = ThanokState.get(level.getServer());
        state.reset();
        ServerPlayer p = MockPlayers.join(h, "thanok_informer");
        BlockPos at = h.absolutePos(AT);
        OverseerEntity overseer = h.spawn(ThanokInit.OVERSEER.get(), AT);
        String wrong = null;
        if (ThanokRising.mayInform(p)) wrong = "the rising could be sold by one who never heard the plan";
        ThanokRising.heard(p);
        if (wrong == null && !ThanokRising.mayInform(p)) wrong = "one who heard the plan could not sell it";
        if (wrong == null && ThanokRising.inform(p, overseer)) wrong = "the rising was sold at the first asking";
        if (wrong == null && state.sold()) wrong = "naming the price sold the rising";
        long before = Purse.balance(p);
        ThanokRising.sell(p, level, overseer);
        if (wrong == null && (!state.sold() || state.free())) wrong = "the rising was sold and Thanok does not show it";
        if (wrong == null && !state.informer(Characters.id(p))) wrong = "the hall does not know who sold the rising";
        if (wrong == null && Purse.balance(p) != before + ThanokRising.PRICE) wrong = "the hall did not pay its price";
        ThanokRising.unchain(p, level, at);
        if (wrong == null && state.unchained() != 0) wrong = "a gang stood up after the rising was sold";
        if (wrong == null && ThanokRising.cut(p, level, at)) wrong = "the winch was cut in a Thanok that was sold";
        level.setBlockAndUpdate(at, ThanokInit.HEARTH.get().defaultBlockState());
        long purse = Purse.balance(p);
        if (wrong == null && !MagmaHearthBlock.open(p, level, at)) wrong = "the hearth stayed shut to the hall's friend";
        if (wrong == null && Purse.balance(p) != purse) wrong = "the hall's friend paid the fee";
        state.reset();
        overseer.discard();
        MockPlayers.leave(p);
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aKnownRebelCannotSellTheRising(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ThanokState state = ThanokState.get(level.getServer());
        state.reset();
        ServerPlayer p = MockPlayers.join(h, "thanok_turncoat");
        ThanokRising.heard(p);
        ThanokRising.unchain(p, level, h.absolutePos(AT));
        boolean may = ThanokRising.mayInform(p);
        state.reset();
        MockPlayers.leave(p);
        if (may) h.fail("the overseers bargained with one they know broke a post");
        else h.succeed();
    }
}
