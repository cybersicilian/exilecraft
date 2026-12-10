package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.skills.Servants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The forms' level unlocks: the werewolf's (#1107: the moon's hold by level, Keen Nose's quarry, Pack Howl) and the
 * lich's (#1109: Grave Sight's dead, the phylactery's landing, Command Undead, the Archlich's guard keeping its post).
 * Each test sets things up itself and calls the unlock's own step, so none waits on the moon, the clock, a death or
 * Goety's lichdom.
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

    @GameTest(template = "empty")
    public static void graveSightSeesTheDead(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        zombie.setNoAi(true);
        cow.setNoAi(true);
        check(LichUnlocks.spirit(zombie) && !LichUnlocks.spirit(cow), "Grave Sight sees the living, or misses the dead");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void phylacteryLandsYouOnIt(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, Blocks.AMETHYST_BLOCK);
        ServerPlayer p = MockPlayers.join(helper, "unlock_phylactery");
        try {
            check(LichUnlocks.landing(p).isEmpty(), "an unbound lich rises somewhere");
            FormState s = Forms.state(p);
            s.phylacteryDim = helper.getLevel().dimension().location().toString();
            s.phylactery = helper.absolutePos(rel).asLong();
            var at = LichUnlocks.landing(p).orElse(null);
            check(at != null && at.newLevel() == helper.getLevel()
                    && BlockPos.containing(at.pos()).equals(helper.absolutePos(rel).above()), "the lich doesn't rise on its phylactery");
            helper.setBlock(rel, Blocks.AIR);
            check(LichUnlocks.landing(p).isEmpty(), "the lich rises on a phylactery that's gone");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void commandUndeadTurnsTheWildDead(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ServerPlayer p = MockPlayers.join(helper, "unlock_command");
        p.moveTo(helper.absolutePos(new BlockPos(1, 2, 1)).getCenter());
        try {
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
            Cow foe = helper.spawn(EntityType.COW, new BlockPos(2, 2, 1));
            zombie.setNoAi(true);
            foe.setNoAi(true);
            check(LichUnlocks.command(p, foe) == 1 && Servants.servantOf(zombie, p), "the wild zombie didn't join the battle");
            check(!Servants.isServant(foe), "the foe was turned too");
            check(LichUnlocks.command(p, foe) == 0, "Command Undead worked twice in one battle");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void archlichGuardKeepsItsPost(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ServerPlayer p = MockPlayers.join(helper, "unlock_guard");
        try {
            Skeleton guard = helper.spawn(EntityType.SKELETON, new BlockPos(1, 2, 1));
            BlockPos post = helper.absolutePos(new BlockPos(1, 2, 1));
            check(Servants.guard(guard, p, post), "the guard wasn't bound");
            check(Servants.servantOf(guard, p) && Servants.GUARD.equals(Servants.kind(guard)), "the guard serves nobody");
            check(Servants.post(guard).filter(post::equals).isPresent(), "the guard has no post");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
