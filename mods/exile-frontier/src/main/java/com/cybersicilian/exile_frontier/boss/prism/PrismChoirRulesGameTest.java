package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.reach.LongNoonHall;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Prism Choir's rules that #3199 left untested (#3454; docs/bosses/19-prism-choir.md § GameTests): both branches
 * of the Octave (every beam home stuns the bare heart; a partial return leaves bells that sing on), the skyward Solo
 * (three blocks up for 20 ticks draws the next Solo, and a pane facing the centre sends it home), the Keynote's reel,
 * Hollow's far-mirror rule, and Adrenaline's burst roll passing through a beam. As in {@link PrismChoirGameTest},
 * every test that calls a Choir ends its fight whatever it finds, since the mirrors rise past the test's own box.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PrismChoirRulesGameTest {
    private PrismChoirRulesGameTest() {
    }

    private static PrismChoirEntity choir(GameTestHelper helper) {
        return helper.spawn(FrontierRegistries.PRISM_CHOIR.get(), new BlockPos(1, 6, 1));
    }

    private static void end(GameTestHelper helper, PrismChoirEntity choir) {
        choir.endFight(helper.getLevel());
        choir.discard();
    }

    /** Every beam of the Octave came home: every bell bursts, the hoop breaks and the heart falls stunned. */
    @GameTest(template = "empty", batch = "prism_choir_rules", timeoutTicks = 200)
    public static void anOctaveWhollyReturnedStunsTheHeart(GameTestHelper helper) {
        PrismChoirEntity choir = choir(helper);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(10, () -> {
            choir.song().octave().start(level);
            choir.song().octave().settleForTest(level, PrismChoirRig.BELL_COUNT);
        });
        helper.runAfterDelay(10 + PrismChoirRig.BELL_COUNT * PrismChoirOctave.CASCADE_STEP + 10, () -> {
            boolean done = choir.song().octave().done(), free = choir.heartFree();
            int reel = choir.reelLeft(), left = choir.song().octave().survivors().size();
            int gone = 0;
            for (int bell = 0; bell < PrismChoirRig.BELL_COUNT; bell++) if (choir.bellGone(bell)) gone++;
            end(helper, choir);
            helper.assertTrue(done && free, "the cascade ran and the hoop broke: done " + done + ", heart free " + free);
            helper.assertTrue(gone == PrismChoirRig.BELL_COUNT, "all eight bells burst, " + gone + " did");
            helper.assertTrue(left == 0, "no bell is left to sing");
            helper.assertTrue(reel > 0 && reel <= PrismChoirOctave.STUN, "the heart lies stunned, reeling " + reel);
            helper.succeed();
        });
    }

    /** Five of eight came home: those five burst, the hoop breaks all the same, no stun, and three bells sing on. */
    @GameTest(template = "empty", batch = "prism_choir_rules", timeoutTicks = 200)
    public static void anOctavePartlyReturnedLeavesBellsThatSolo(GameTestHelper helper) {
        PrismChoirEntity choir = choir(helper);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(10, () -> {
            choir.song().octave().start(level);
            choir.song().octave().settleForTest(level, 5);
        });
        helper.runAfterDelay(10 + 5 * PrismChoirOctave.CASCADE_STEP + 10, () -> {
            boolean free = choir.heartFree();
            int reel = choir.reelLeft();
            List<Integer> left = new ArrayList<>(choir.song().octave().survivors());
            int gone = 0;
            for (int bell = 0; bell < PrismChoirRig.BELL_COUNT; bell++) if (choir.bellGone(bell)) gone++;
            end(helper, choir);
            helper.assertTrue(free, "the hoop breaks even when beams were missed");
            helper.assertTrue(gone == 5, "the five bells whose beams came home burst, " + gone + " did");
            helper.assertTrue(left.equals(List.of(5, 6, 7)), "the other three survive to sing Solos in phase 3: " + left);
            helper.assertTrue(reel == 0, "a partial Octave stuns nothing, reeling " + reel);
            helper.succeed();
        });
    }

    /** A player more than 3 blocks over the floor for 20 ticks draws the next Solo, in phase 1 too. */
    @GameTest(template = "empty", batch = "prism_choir_rules", timeoutTicks = 120)
    public static void threeBlocksUpForTwentyTicksDrawsASolo(GameTestHelper helper) {
        PrismChoirEntity choir = choir(helper);
        TestPlayer flier = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 8, 1))), "choir_flier");
        helper.runAfterDelay(PrismChoirSong.FLY_TICKS - 8, () -> {
            if (choir.beams().all().stream().anyMatch(b -> b.kind == ChoirBeams.Kind.SOLO)) {
                end(helper, choir);
                helper.fail("a Solo was told before the flier had been up 20 ticks");
            }
        });
        helper.runAfterDelay(PrismChoirSong.FLY_TICKS + 10, () -> {
            List<ChoirBeams.Beam> solos = choir.beams().all().stream().filter(b -> b.kind == ChoirBeams.Kind.SOLO).toList();
            boolean aimed = solos.size() == 1 && solos.get(0).target == flier;
            float share = solos.isEmpty() ? -1.0F : solos.get(0).share;
            int phase = choir.phase();
            end(helper, choir);
            helper.assertTrue(phase == 1, "it is still phase 1, was " + phase);
            helper.assertTrue(aimed, "one Solo is told, at the flier: " + solos.size());
            helper.assertTrue(share == PrismChoirSong.SOLO_FIRST, "the first skyward Solo of a fight is the 5% lesson, was " + share);
            helper.succeed();
        });
    }

    /** Before the Heart, a Solo walked behind a pane that faces the centre goes home: the notch is the guide. */
    @GameTest(template = "empty", batch = "prism_choir_rules")
    public static void aPaneFacingTheCentreReturnsASolo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        // The short inbound leg starts north of this template. Clear the test barrier from its path.
        Arena.open(helper, new BlockPos(1, 2, -2), new BlockPos(1, 2, 0));
        // The pane stands six blocks south of the Choir's centre and faces north, at it: home.
        level.setBlock(at, PrismRegistry.CHOIR_MIRROR.get().defaultBlockState().setValue(ChoirMirrorBlock.BEARING, 8), 3);
        Vec3 pane = Vec3.atBottomCenterOf(at).add(0.0, LightBeam.PANE_UP, 0.0);
        Vec3 centre = pane.add(0.0, 0.0, -6.0);
        Vec3 bell = centre.add(0.0, 0.0, 3.6); // the hoop turns the singing bell onto the player's line
        Vec3 behind = pane.add(0.0, 0.0, 2.0);  // where the player stands
        LightBeam.End home = LightBeam.trace(level, bell, behind, centre, at.getY()).end();
        level.setBlock(at, PrismRegistry.CHOIR_MIRROR.get().defaultBlockState().setValue(ChoirMirrorBlock.BEARING, 6), 3);
        LightBeam.End turned = LightBeam.trace(level, bell, behind, centre, at.getY()).end();
        level.removeBlock(at, false);
        helper.assertTrue(home == LightBeam.End.RETURNED, "a pane facing the centre sends a Solo home: " + home);
        helper.assertTrue(turned != LightBeam.End.RETURNED, "a pane a step off home does not");
        helper.succeed();
    }

    /** A returned Keynote reels the heart 40 ticks; one that was not returned does nothing to it. */
    @GameTest(template = "empty", batch = "prism_choir_rules", timeoutTicks = 60)
    public static void aReturnedKeynoteReelsTheHeart(GameTestHelper helper) {
        PrismChoirEntity choir = choir(helper);
        helper.runAfterDelay(5, () -> {
            ChoirBeams.Beam missed = keynote(choir), returned = keynote(choir);
            returned.returned = true;
            choir.heart().ended(missed);
            int before = choir.reelLeft();
            choir.heart().ended(returned);
            int after = choir.reelLeft();
            end(helper, choir);
            helper.assertTrue(before == 0, "a Keynote that ran its path leaves the heart as it was, reeling " + before);
            helper.assertTrue(after == PrismChoirHeart.KEYNOTE_REEL, "a returned Keynote reels it 40 ticks, was " + after);
            helper.succeed();
        });
    }

    private static ChoirBeams.Beam keynote(PrismChoirEntity choir) {
        return new ChoirBeams.Beam(ChoirBeams.Kind.KEYNOTE, -1, PrismBelfry.WHITE, null, null, PrismChoirHeart.KEYNOTE,
                PrismChoirHeart.KEYNOTE_TELL, PrismChoirSong.HOLD, 0, choir.position());
    }

    /** Hollow: three camped returns and it sings to the mirror nobody is near; ties go clockwise. */
    @GameTest(template = "empty", batch = "prism_choir_rules")
    public static void hollowSingsToTheMirrorNobodyIsNear(GameTestHelper helper) {
        List<Vec3> mirrors = new ArrayList<>();
        for (int i = 0; i < 8; i++) mirrors.add(ChoirMirrorBlock.facing(i * 2).scale(PrismBelfry.INNER));
        helper.assertTrue(!PrismChoirSong.learned(PrismChoirSong.CAMPED_RETURNS - 1) && PrismChoirSong.learned(PrismChoirSong.CAMPED_RETURNS),
                "it learns at the third camped return, not before");
        helper.assertTrue(PrismChoirSong.farthest(mirrors, List.of(mirrors.get(0))) == 4,
                "with one player waiting at a mirror it sings at the one across the floor");
        helper.assertTrue(PrismChoirSong.farthest(mirrors, List.of(mirrors.get(0), mirrors.get(4))) == 2,
                "with two players opposite, the first of the two quarter mirrors, going clockwise");
        helper.assertTrue(PrismChoirSong.farthest(mirrors, List.of(Vec3.ZERO)) == 0, "all equal: the first, going clockwise");
        helper.assertTrue(PrismChoirSong.farthest(mirrors, List.of(mirrors.get(0), mirrors.get(2), mirrors.get(4), mirrors.get(6))) == 1,
                "four players, one a quarter: every mirror between two of them is as far, and the first is sung at");
        int[] steps = PrismChoirSong.octaveSteps(mirrors, List.of(mirrors.get(0)));
        int threes = 0, twos = 0, ones = 0;
        for (int s : steps) {
            if (s == 3) threes++;
            else if (s == 2) twos++;
            else if (s == 1) ones++;
        }
        helper.assertTrue(steps[4] == 3 && steps[0] == 1, "the Octave knocks the far mirror three steps and the camped one a single step");
        helper.assertTrue(threes == 3 && twos == 3 && ones == 2, "three far, three middling, two near: " + threes + ", " + twos + ", " + ones);
        helper.assertTrue(PrismBelfry.FLOOR == LongNoonHall.FLOOR && PrismBelfry.RIM < LongNoonHall.COLUMNS,
                "the Long Noon's hall is the Belfry's size, its columns behind the rim mirrors");
        helper.succeed();
    }

    /** Adrenaline's burst roll passes through a beam: the light does not stop at the roller, nor strike them. */
    @GameTest(template = "empty", batch = "prism_choir_rules")
    public static void aBurstRollPassesThroughABeam(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // The beam runs through the runner's barrier cage (relative (0, 2, 1) and (1, 2, 1) are its roof), which
        // stopped it before it reached the player; the cage is opened.
        Arena.open(helper, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        Vec3 source = Vec3.atBottomCenterOf(floor).add(-1.0, 1.0, 0.0), toward = source.add(3.0, 0.0, 0.0);
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(floor).add(0.5, 0.0, 0.0), "choir_roller");
        LightBeam.Trace standing = LightBeam.trace(level, source, toward, source, floor.getY() - 8);
        boolean was = level.getGameRules().getBoolean(Adrenaline.RULE);
        level.getGameRules().getRule(Adrenaline.RULE).set(true, level.getServer());
        Adrenaline.fill(player);
        boolean burst = Adrenaline.spendBurst(player);
        LightBeam.Trace rolling = LightBeam.trace(level, source, toward, source, floor.getY() - 8);
        level.getGameRules().getRule(Adrenaline.RULE).set(was, level.getServer());
        TestPlayers.remove(player);
        helper.assertTrue(standing.end() == LightBeam.End.PLAYER && standing.player() == player,
                "a beam stops at a player standing in it: " + standing.end());
        helper.assertTrue(burst, "a full meter is spent on the burst");
        helper.assertTrue(rolling.end() != LightBeam.End.PLAYER, "and passes through them in the burst: " + rolling.end());
        helper.assertTrue(!TintedLensItem.shaded(player), "a bare head has no tinted lens over its eyes");
        helper.succeed();
    }
}
