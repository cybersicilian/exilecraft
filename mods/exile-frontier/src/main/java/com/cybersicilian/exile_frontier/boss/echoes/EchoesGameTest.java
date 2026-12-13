package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Echoes' rules of place (docs/bosses/21-echoes.md § GameTests; #3111): the shapes the three shards take, the bands
 * the Fall's craters light, the way-out check, the Chord's counts and the Voice's wedge and line. Each is a rule with
 * no world in it, so the tests ask the rule and spawn nothing: an Echo's shard is 53 blocks across and would lie over
 * the tests beside it.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EchoesGameTest {
    private EchoesGameTest() {
    }

    /** The Fall Remembered breaks the disc into a centre and six wedges, and a fissure is a gap. */
    @GameTest(template = "empty", batch = "echoes")
    public static void fallShardBreaksIntoSeven(GameTestHelper helper) {
        Set<Integer> whole = new HashSet<>(), broken = new HashSet<>();
        for (int x = -28; x <= 28; x++) {
            for (int z = -28; z <= 28; z++) {
                whole.add(EchoShard.fallPiece(x, z, 1, 0.0));
                broken.add(EchoShard.fallPiece(x, z, 2, 0.0));
            }
        }
        helper.assertTrue(whole.equals(Set.of(-1, 0)), "before the break the disc is one piece: " + whole);
        helper.assertTrue(broken.equals(Set.of(-1, 0, 1, 2, 3, 4, 5, 6)), "after it, a centre and six wedges: " + broken);
        helper.assertTrue(!EchoShard.fallSolid(15.0, 0.0, 2, 0.0), "a fissure is a gap");
        helper.assertTrue(EchoShard.fallSolid(15.0, 0.0, 2, 30.0), "the fissures turn: the same spot is stone half a wedge on");
        helper.assertTrue(EchoShard.fallSolid(3.0, 0.0, 2, 0.0) && !EchoShard.fallSolid(6.5, 0.0, 2, 30.0),
                "the centre disc stands, with a ring gap round it");
        helper.assertTrue(!EchoShard.fallSolid(27.5, 0.0, 1, 0.0), "nothing past radius 26");
        helper.succeed();
    }

    /** The slab splits along a cross with 3-block gaps, and a Hum Break widens one arm to 6. */
    @GameTest(template = "empty", batch = "echoes")
    public static void chordSlabSplitsAndHums(GameTestHelper helper) {
        helper.assertTrue(EchoShard.chordSolid(0.0, 10.0, 1, 0.0, 0), "whole before Hold the Chord");
        helper.assertTrue(!EchoShard.chordSolid(1.0, 10.0, 2, 0.0, 0), "the cross is a gap");
        helper.assertTrue(EchoShard.chordSolid(2.0, 10.0, 2, 0.0, 0), "an island starts 1.5 from the arm's middle");
        helper.assertTrue(!EchoShard.chordSolid(2.0, 10.0, 2, 0.0, 1 << 1), "a humming arm is 6 wide");
        helper.assertTrue(EchoShard.chordSolid(2.0, -10.0, 2, 0.0, 1 << 1), "and only that arm");
        helper.assertTrue(!EchoShard.chordSolid(23.0, 10.0, 2, 0.0, 0), "nothing past the slab's edge");
        helper.assertTrue(EchoShard.chordIsland(10.0, 10.0, 0.0) == 0 && EchoShard.chordIsland(-10.0, 10.0, 0.0) == 1
                && EchoShard.chordIsland(-10.0, -10.0, 0.0) == 2 && EchoShard.chordIsland(10.0, -10.0, 0.0) == 3,
                "four islands round the well");
        helper.assertTrue(EchoShard.chordIsland(10.0, 10.0, 90.0) == 3, "the islands turn with the slab");
        helper.succeed();
    }

    /** A sounding board stops a Sung Line; a fallen one does not. */
    @GameTest(template = "empty", batch = "echoes")
    public static void soundingBoardStopsALine(GameTestHelper helper) {
        double stopped = EchoShard.boardStop(0.0, 0.0, 1.0, 0.0, 30.0, 0xFF);
        helper.assertTrue(Math.abs(stopped - EchoShard.BOARD_R) < 1.0E-6, "the board at radius 20 stops it: " + stopped);
        helper.assertTrue(EchoShard.boardStop(0.0, 0.0, 1.0, 0.0, 30.0, 0xFE) == 30.0, "with that board fallen it runs its length");
        double between = Math.toRadians(22.5);
        helper.assertTrue(EchoShard.boardStop(0.0, 0.0, Math.cos(between), Math.sin(between), 30.0, 0xFF) == 30.0,
                "a line between two boards is not stopped");
        helper.succeed();
    }

    /** The craters' lit rings and unlit bands, and Hollow's extra band. */
    @GameTest(template = "empty", batch = "echoes")
    public static void cratersLightTheirRings(GameTestHelper helper) {
        helper.assertTrue(FallMarks.craterLit(2.0, 0) && FallMarks.craterLit(7.5, 0), "a Crater Echo lights 0-3 and 6-9");
        helper.assertTrue(!FallMarks.craterLit(4.5, 0) && !FallMarks.craterLit(10.0, 0), "and leaves 3-6 and beyond 9");
        helper.assertTrue(FallMarks.craterLit(4.5, FallMarks.LIT_INNER) && !FallMarks.craterLit(10.0, FallMarks.LIT_INNER),
                "Hollow lights the inner band and leaves the outer");
        helper.assertTrue(FallMarks.craterLit(10.0, FallMarks.LIT_OUTER) && !FallMarks.craterLit(13.0, FallMarks.LIT_OUTER),
                "or lights 9-12 and leaves the ground past it");
        double a = Math.toRadians(30.0); // midway between two fissures
        for (double[] band : new double[][]{{3.0, 1}, {7.0, 0}, {11.0, 1}, {15.0, 0}, {19.0, 1}, {23.0, 0}}) {
            boolean lit = FallMarks.greatLit(Math.cos(a) * band[0], Math.sin(a) * band[0]);
            helper.assertTrue(lit == (band[1] == 1), "the great fall at radius " + band[0] + " lit=" + lit);
        }
        helper.assertTrue(FallMarks.greatLit(7.0, 0.0) && FallMarks.greatLit(15.0, 0.5), "a fissure is lit through the unlit bands");
        helper.succeed();
    }

    /** SafeCell: a clear cell in walking reach, on ground, or the ghost waits. */
    @GameTest(template = "empty", batch = "echoes")
    public static void safeCellAsksForAWayOut(GameTestHelper helper) {
        SafeCell.Ground floor = (x, z) -> true;
        List<SafeCell.Hazard> ring = List.of(SafeCell.disc(0.0, 0.0, 4.0));
        helper.assertTrue(SafeCell.reachable(0.0, 0.0, 60, ring, floor), "sixty ticks is time to leave a radius-4 ring");
        helper.assertTrue(!SafeCell.reachable(0.0, 0.0, 10, ring, floor), "ten ticks is not");
        helper.assertTrue(SafeCell.reachable(8.0, 0.0, 10, ring, floor), "someone already clear needs no time");
        helper.assertTrue(!SafeCell.reachable(0.0, 0.0, 60, ring, (x, z) -> false), "a way out needs ground under it");
        List<SafeCell.Hazard> crater = List.of((x, z) -> FallMarks.craterLit(Math.hypot(x, z), 0),
                SafeCell.disc(4.5, 0.0, 4.0), SafeCell.disc(-4.5, 0.0, 4.0));
        helper.assertTrue(SafeCell.reachable(0.0, 0.0, 60, crater, floor), "with two rings over the inner band, a clear cell is still in reach");
        SafeCell.Hazard sweep = SafeCell.sweep(0.0, 0.0, 8.0, Math.PI, 45.0);
        helper.assertTrue(!sweep.covers(-5.0, 0.0) && sweep.covers(5.0, 0.0) && !sweep.covers(9.0, 0.0),
                "a Tail Sweep leaves its wedge and the ground past radius 8");
        helper.succeed();
    }

    /** The Chord's count is never more than those who can answer, and Hold the Chord is shorter alone. */
    @GameTest(template = "empty", batch = "echoes")
    public static void chordCountsAlwaysWork(GameTestHelper helper) {
        helper.assertTrue(ChordFight.pips(1, 4) == 2 && ChordFight.pips(2, 4) == 3 && ChordFight.pips(3, 4) == 3, "2, then 3 with four");
        helper.assertTrue(ChordFight.pips(1, 1) == 1 && ChordFight.pips(3, 1) == 1, "alone, N is 1");
        helper.assertTrue(ChordFight.pips(2, 3) == 2 && ChordFight.pips(2, 2) == 2, "never more than the players");
        helper.assertTrue(ChordFight.pips(3, 8) == 5 && ChordFight.pips(3, 6) == 4, "it runs to 5 with eight");
        for (int stage = 1; stage <= 3; stage++) {
            for (int players = 1; players <= 8; players++) {
                helper.assertTrue(ChordFight.pips(stage, players) <= players, "N over the players at " + stage + "/" + players);
            }
        }
        helper.assertTrue(HoldTheChord.NEED == 160 && HoldTheChord.NEED_SOLO == 100 && HoldTheChord.LENGTH == 300,
                "Hold the Chord: 160 of 300 ticks, 100 alone");
        helper.succeed();
    }

    /** The Voice's wedge and line, and the Afterlight's reach. */
    @GameTest(template = "empty", batch = "echoes")
    public static void voiceShapesAndTheArenasReach(GameTestHelper helper) {
        Vec3 from = new Vec3(0.0, 0.0, 0.0), east = new Vec3(1.0, 0.0, 0.0);
        helper.assertTrue(VoiceFight.inWedge(new Vec3(8.0, 0.0, 3.0), from, east), "inside the 60° wedge");
        helper.assertTrue(!VoiceFight.inWedge(new Vec3(5.0, 0.0, 5.0), from, east), "45° off is outside it");
        helper.assertTrue(!VoiceFight.inWedge(new Vec3(11.0, 0.0, 0.0), from, east), "and so is past 10");
        helper.assertTrue(VoiceFight.onLine(new Vec3(12.0, 0.0, 0.5), from, east, 30.0), "on the line");
        helper.assertTrue(!VoiceFight.onLine(new Vec3(12.0, 0.0, 3.0), from, east, 30.0), "3 blocks clears it");
        helper.assertTrue(!VoiceFight.onLine(new Vec3(25.0, 0.0, 0.0), from, east, 20.0), "a board's shadow is safe");
        Vec3 well = new Vec3(100.0, 64.0, 100.0);
        helper.assertTrue(EchoArena.holds(well, new Vec3(140.0, 70.0, 100.0)), "40 out is in the fight");
        helper.assertTrue(!EchoArena.holds(well, new Vec3(150.0, 64.0, 100.0)), "50 out is not");
        helper.assertTrue(!EchoArena.holds(well, new Vec3(100.0, 20.0, 100.0)), "nor 44 below");
        Vec3 pulled = EchoArena.leashed(well, new Vec3(140.0, 70.0, 100.0));
        helper.assertTrue(Math.abs(pulled.x - 124.0) < 1.0E-6 && pulled.y == 70.0, "the leash holds it 24 from its well");
        helper.assertTrue(EchoEntity.health(EchoesRig.Echo.VOICE) < EchoEntity.health(EchoesRig.Echo.CHORD)
                && EchoEntity.health(EchoesRig.Echo.CHORD) < EchoEntity.health(EchoesRig.Echo.FALL), "each Echo has its own health");
        helper.succeed();
    }
}
