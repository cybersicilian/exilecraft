package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The forms' level unlocks: the werewolf's (#1107: the moon's hold by level, Keen Nose's quarry, Pack Howl) and the
 * lich's (#1109: Grave Sight's dead, the phylactery's landing, Command Undead, the Archlich's guard keeping its post)
 * and the vampire's (#1108: Dark Sight and Daywalker by level, Coffin Rest's dark bed, Bat Form's flight and landing).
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

    private static ServerPlayer vampire(GameTestHelper helper, String name, int level) {
        ServerPlayer p = MockPlayers.join(helper, name);
        Forms.afflict(p, Vampire.FORM);
        return MockPlayers.trained(p, helper.absolutePos(new BlockPos(1, 2, 1)), Skill.require(Vampire.FORM), level);
    }

    @GameTest(template = "empty")
    public static void darkSightAndDaywalkerComeByLevel(GameTestHelper helper) {
        ServerPlayer young = vampire(helper, "unlock_fledgling", 1);
        ServerPlayer old = vampire(helper, "unlock_daywalker", VampireUnlocks.DAYWALKER);
        try {
            check(VampireUnlocks.level(old) >= VampireUnlocks.DAYWALKER, "the level didn't take");
            check(!VampireUnlocks.darkSight(young), "Dark Sight works below 20");
            check(VampireUnlocks.darkSight(old) == !Vampire.underSun(old), "Dark Sight doesn't follow the sun at 99");
            check(!VampireUnlocks.daywalker(young) && VampireUnlocks.daywalker(old), "Daywalker isn't the 99 unlock");
            check(!Vampire.shrouded(young), "a fledgling is shrouded with no Shroud");
            check(Vampire.shrouded(old) && !Vampire.inSun(old), "the sun still burns a bare-headed Daywalker");
        } finally {
            MockPlayers.leave(young);
            MockPlayers.leave(old);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coffinRestWantsADarkBedByDay(GameTestHelper helper) {
        BlockPos bed = helper.absolutePos(new BlockPos(1, 2, 1));
        long was = helper.getLevel().getDayTime();
        ServerPlayer young = vampire(helper, "unlock_no_coffin", VampireUnlocks.COFFIN_REST - 1);
        ServerPlayer p = vampire(helper, "unlock_coffin", VampireUnlocks.COFFIN_REST);
        Runnable clean = () -> {
            helper.getLevel().setDayTime(was);
            MockPlayers.leave(young);
            MockPlayers.leave(p);
        };
        boolean day;
        try {
            helper.getLevel().setDayTime(6000);
            day = com.cybersicilian.exile_core.sky.LocalSky.dayAt(helper.getLevel(), bed);
            check(!VampireUnlocks.mayRest(p, bed), "a bed under the open sky is a coffin");
            // Roof, walls and a floor: the bed's cell is a corner of the runner's barrier roof with the cage's barrier
            // wall under it, and a barrier lets sky light through, so without a floor the light came in from the open
            // ground beside the plot, under the walls, and the bed never read darker than 12.
            for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) {
                helper.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
            for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) {
                if (x != 1 || z != 1) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        } catch (RuntimeException | AssertionError e) {
            clean.run();
            throw e;
        }
        final boolean wasDay = day;
        // The dark is sky light, which the threaded light engine works out a tick or more after the walls go up.
        helper.startSequence()
                .thenWaitUntil(() -> {
                    int sky = helper.getLevel().getBrightness(LightLayer.SKY, bed);
                    helper.assertTrue(sky == 0, "the roof's shadow reaches the bed (sky light there is still " + sky + ")");
                })
                .thenExecute(() -> {
                    try {
                        check(VampireUnlocks.darkBedByDay(helper.getLevel(), bed) == wasDay, "a walled, roofed bed by day isn't dark");
                        check(VampireUnlocks.mayRest(p, bed) == wasDay, "Coffin Rest refuses its dark bed by day");
                        check(!VampireUnlocks.mayRest(young, bed), "Coffin Rest works below 45");
                        helper.getLevel().setDayTime(18000);
                        check(!VampireUnlocks.darkBedByDay(helper.getLevel(), bed)
                                        || com.cybersicilian.exile_core.sky.LocalSky.dayAt(helper.getLevel(), bed),
                                "a dark bed at night counts as a day rest");
                    } finally {
                        clean.run();
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void batFormFliesAtNightAndLands(GameTestHelper helper) {
        long was = helper.getLevel().getDayTime();
        ServerPlayer young = vampire(helper, "unlock_no_bats", VampireUnlocks.BAT_FORM - 1);
        ServerPlayer p = vampire(helper, "unlock_bats", VampireUnlocks.BAT_FORM);
        try {
            helper.getLevel().setDayTime(18000);
            boolean night = com.cybersicilian.exile_core.sky.LocalSky.isNightAt(helper.getLevel(), p.blockPosition());
            check(!VampireUnlocks.takeWing(young), "Bat Form works below 70");
            check(VampireUnlocks.takeWing(p) == night, "a crouched jump at night didn't break the vampire into bats");
            if (night) {
                check(VampireUnlocks.flying(p), "the flight didn't begin");
                check(!VampireUnlocks.takeWing(p), "a second flight began inside the first");
                VampireUnlocks.land(p);
                check(!VampireUnlocks.flying(p), "the flight didn't end");
                check(!VampireUnlocks.takeWing(p), "Bat Form came again inside thirty seconds");
            }
        } finally {
            VampireUnlocks.land(p);
            helper.getLevel().setDayTime(was);
            MockPlayers.leave(young);
            MockPlayers.leave(p);
        }
        helper.succeed();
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
            check(Forms.state(p).calledNight == Werewolf.nightOf(p), "the call wasn't kept for tonight");
            check(Werewolf.beast(p) == Werewolf.night(p), "a called werewolf isn't the beast at night");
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

    /**
     * Command Undead turns every wild undead within {@link LichUnlocks#COMMAND_REACH} of the lich, and the GameTest
     * server lays the tests 6 blocks apart and clears only a few blocks round each ({@link Arena}), so on shared ground
     * the count takes in other tests' zombies and skeletons (the first full run, 2026-12-14, failed here). The test has
     * a batch of its own, clears the reach of what earlier batches left, and waits until its chunks tick entities, so
     * the one zombie it spawns is the one wild dead in reach.
     */
    @GameTest(template = "empty", batch = "exile_command_undead")
    public static void commandUndeadTurnsTheWildDead(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        BlockPos stand = new BlockPos(1, 2, 1);
        Arena.whenLoaded(helper, new BlockPos(0, 1, 0), new BlockPos(3, 3, 2), () -> {
            Arena.clear(helper, stand, (int) LichUnlocks.COMMAND_REACH + 2);
            ServerPlayer p = MockPlayers.join(helper, "unlock_command");
            p.moveTo(helper.absolutePos(stand).getCenter());
            try {
                Zombie zombie = helper.spawn(EntityType.ZOMBIE, stand);
                Cow foe = helper.spawn(EntityType.COW, new BlockPos(2, 2, 1));
                zombie.setNoAi(true);
                foe.setNoAi(true);
                int turned = LichUnlocks.command(p, foe);
                check(turned == 1, "Command Undead turned " + turned + " wild dead, not the one zombie beside the lich");
                check(Servants.servantOf(zombie, p), "the wild zombie didn't join the battle");
                check(!Servants.isServant(foe), "the foe was turned too");
                check(LichUnlocks.command(p, foe) == 0, "Command Undead worked twice in one battle");
            } finally {
                MockPlayers.leave(p);
            }
            helper.succeed();
        });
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
