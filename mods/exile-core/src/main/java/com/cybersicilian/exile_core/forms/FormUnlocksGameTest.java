package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The forms' level unlocks: the werewolf's (#1107: the moon's hold by level, Keen Nose's quarry, Pack Howl). Each test
 * sets the skill's level itself and calls the unlock's own step, so none waits on the moon or the clock.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FormUnlocksGameTest {
    private FormUnlocksGameTest() {}

    private static void check(boolean ok, String why) { if (!ok) throw new GameTestAssertException(why); }

    private static ServerPlayer werewolf(GameTestHelper helper, String name, int level) {
        ServerPlayer p = MockPlayers.join(helper, name);
        Forms.afflict(p, Werewolf.FORM);
        return MockPlayers.trained(p, helper.absolutePos(new BlockPos(1, 2, 1)), Skill.require(Werewolf.FORM), level);
    }

    @GameTest(template = "empty")
    public static void theMoonLetsGoByLevel(GameTestHelper helper) {
        check(Werewolf.turns(false, true, 1) && Werewolf.turns(false, true, 98), "the full moon didn't force the turn below 99");
        check(!Werewolf.turns(false, true, WerewolfUnlocks.MASTER_OF_THE_MOON), "Master of the Moon: the full moon still forced it");
        check(Werewolf.turns(true, false, 45) && Werewolf.turns(true, true, 99), "a called change didn't let the beast out");
        check(!Werewolf.turns(false, false, 99), "the beast came out uncalled on an ordinary night");
        ServerPlayer p = werewolf(helper, "unlock_call", WerewolfUnlocks.CALL_THE_CHANGE);
        try {
            check(WerewolfUnlocks.level(p) >= WerewolfUnlocks.CALL_THE_CHANGE, "the level didn't take");
            WerewolfUnlocks.callTheChange(p);
            check(Forms.state(p).calledNight == Werewolf.nightOf(p.level()), "the call wasn't kept for tonight");
            check(Werewolf.beast(p) == Werewolf.night(p.level()), "a called werewolf isn't the beast at night");
            check(!WerewolfUnlocks.howling(p), "standing up straight counts as the howl");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void keenNoseSmellsTheWounded(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        cow.setNoAi(true);
        check(!WerewolfUnlocks.wounded(cow), "a whole cow smells wounded");
        cow.setHealth(cow.getMaxHealth() - 2);
        check(WerewolfUnlocks.wounded(cow), "a hurt cow doesn't smell wounded");
        ServerPlayer p = werewolf(helper, "unlock_nose", 1);
        try {
            check(WerewolfUnlocks.scented(p).isEmpty(), "Keen Nose works below 20");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void packHowlStandsTheWolvesUp(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        ServerPlayer p = werewolf(helper, "unlock_pack", WerewolfUnlocks.PACK_HOWL);
        try {
            Wolf w = helper.spawn(EntityType.WOLF, new BlockPos(2, 2, 2));
            w.tame(p);
            w.setOrderedToSit(true);
            check(WerewolfUnlocks.packHowl(p) == 1, "the howl didn't reach the tamed wolf");
            check(!w.isOrderedToSit(), "the wolf stayed sitting");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
