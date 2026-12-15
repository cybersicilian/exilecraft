package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Arc Tyrant's rules, headless and without the Tyrant (docs/bosses/18-arc-tyrant.md § GameTests; #3146): no
 * breaker stand lies under a Sag's chord, on a spoke, in a Landfall's ring or in the recoil's pulse; the live spokes are
 * always an opposite pair and every spoke takes its turn; the wedges read round the wheel; the leader shortens by
 * phase; a forked stroke earths only with both spires grounded and else lands on the live one; the crown's rings light
 * one every 40 ticks and only six grounded breakers earth it.
 *
 * <p>The leftovers (#3453): the pools keep every spoke, causeway, stand and island dry; wire pairs stands and never
 * three; Dissonant's forks, Trips and Ground Fault; Hollow's hunted lineman.
 *
 * <p>Left for a live fight: throwing a switch and its spring, Backfeed, the spokes' sting, Live Water, the Trips, the
 * Grand Earthing and the Discharge, the Spire Forest's pools holding their water, a wire's burning through, the black sky, the
 * sealed parapet and the Ground Fault's runs.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArcTyrantGameTest {
    private ArcTyrantGameTest() {
    }

    private static Vec3 foot(Vec3 centre, int i) {
        double a = TyrantWheel.bearing(i);
        return new Vec3(centre.x + Math.cos(a) * ArcTyrantEntity.SPIRE_RING, centre.y, centre.z + Math.sin(a) * ArcTyrantEntity.SPIRE_RING);
    }

    /** How far {@code p} is from the segment {@code a} to {@code b}, level. */
    private static double offSegment(Vec3 p, Vec3 a, Vec3 b) {
        double dx = b.x - a.x, dz = b.z - a.z, len = dx * dx + dz * dz;
        double t = Math.max(0.0, Math.min(1.0, ((p.x - a.x) * dx + (p.z - a.z) * dz) / len));
        return Math.hypot(p.x - (a.x + dx * t), p.z - (a.z + dz * t));
    }

    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void noStandIsUnderALineOfCurrent(GameTestHelper helper) {
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        for (int i = 0; i < TyrantWheel.SPIRES; i++) {
            Vec3 stand = TyrantWheel.stand(centre, i);
            for (int a = 0; a < TyrantWheel.SPIRES; a++) {
                // every line a Sag can run (a chord between neighbours, a spoke), the stand's edge to the lane's edge
                int next = (a + 1) % TyrantWheel.SPIRES;
                helper.assertTrue(TyrantAttacks.adjacent(a, next) && !TyrantAttacks.adjacent(a, (a + 2) % TyrantWheel.SPIRES)
                        && !TyrantAttacks.adjacent(a, (a + 3) % TyrantWheel.SPIRES), "the ring's neighbours are misread at " + a);
                double chord = offSegment(stand, foot(centre, a), foot(centre, next));
                helper.assertTrue(chord >= 1.0 + TyrantAttacks.SAG_HALF + 1.0, "stand " + i + " is under the chord " + a + "-" + next + ": " + chord);
                double spoke = offSegment(stand, centre, foot(centre, a));
                helper.assertTrue(spoke >= 1.0 + TyrantAttacks.SAG_HALF, "stand " + i + " is on spoke " + a + ": " + spoke);
                double fromFoot = Math.hypot(stand.x - foot(centre, a).x, stand.z - foot(centre, a).z);
                helper.assertTrue(fromFoot > TyrantAttacks.RECOIL_RADIUS + 1.0, "stand " + i + " is in spire " + a + "'s ring: " + fromFoot);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void liveSpokesAreAnOppositePairAndWedgesReadRound(GameTestHelper helper) {
        boolean[] seen = new boolean[TyrantWheel.SPIRES];
        for (int pair = 0; pair < 3; pair++) {
            int live = 0;
            for (int i = 0; i < TyrantWheel.SPIRES; i++) {
                if (!TyrantWheel.inPair(pair, i)) continue;
                live++;
                seen[i] = true;
                helper.assertTrue(TyrantWheel.inPair(pair, (i + 3) % TyrantWheel.SPIRES), "spoke " + i + "'s opposite is not live with it");
            }
            helper.assertTrue(live == 2, "pair " + pair + " lights " + live + " spokes");
        }
        for (boolean s : seen) helper.assertTrue(s, "a spoke never takes its turn");
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        for (int w = 0; w < TyrantWheel.SPIRES; w++) {
            double a = TyrantWheel.bearing(w) + Math.PI / TyrantWheel.SPIRES; // the wedge's middle
            Vec3 at = centre.add(Math.cos(a) * 8.0, 0.0, Math.sin(a) * 8.0);
            helper.assertTrue(TyrantWheel.wedgeOf(centre, at) == w, "wedge " + w + " read as " + TyrantWheel.wedgeOf(centre, at));
        }
        helper.assertTrue(TyrantWheel.spokeEvery(2) == 200 && TyrantWheel.spokeEvery(3) == 160, "the spokes move every 200 then 160");
        helper.assertTrue(TyrantWheel.waterEvery(1) == 300 && TyrantWheel.waterEvery(2) == 260 && TyrantWheel.waterEvery(3) == 240,
                "Live Water comes every 300, 260, 240");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "arc_tyrant_blows")
    public static void aForkedStrokeEarthsOnlyWithBothGrounded(GameTestHelper helper) {
        helper.assertTrue(TyrantAttacks.leaderTicks(1) == 40 && TyrantAttacks.leaderTicks(2) == 35 && TyrantAttacks.leaderTicks(3) == 30,
                "the leader is 40, 35, 30 ticks by phase");
        helper.assertTrue(TyrantAttacks.landsOn(2, true, -1, false) == TyrantAttacks.EARTHED, "a grounded spire did not earth a single stroke");
        helper.assertTrue(TyrantAttacks.landsOn(2, false, -1, false) == 2, "a live spire did not take a single stroke");
        helper.assertTrue(TyrantAttacks.landsOn(2, true, 4, true) == TyrantAttacks.EARTHED, "two grounded spires did not earth a forked stroke");
        helper.assertTrue(TyrantAttacks.landsOn(2, true, 4, false) == 4, "a forked stroke did not land on the live spire");
        helper.assertTrue(TyrantAttacks.landsOn(2, false, 4, true) == 2, "a forked stroke did not land on the live spire");
        helper.assertTrue(TyrantAttacks.landsOn(2, false, 4, false) == 2, "a forked stroke with both live did not land on the nearer");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "arc_tyrant_blows")
    public static void theCrownLightsTenRingsAndOnlySixBreakersEarthIt(GameTestHelper helper) {
        helper.assertTrue(TyrantCrown.rings(0) == 0 && TyrantCrown.rings(39) == 0 && TyrantCrown.rings(40) == 1
                && TyrantCrown.rings(TyrantCrown.LENGTH) == 10 && TyrantCrown.rings(9999) == 10, "the rings light one every 40 ticks, ten in all");
        helper.assertTrue(TyrantCrown.LENGTH == 400, "the charge runs 400 ticks");
        for (int trip : TyrantCrown.TRIPS) {
            helper.assertTrue(trip + TyrantCrown.TRIP_TELL < 360, "a trip lands after tick 360: " + trip);
        }
        helper.assertTrue(TyrantCrown.earths(6) && !TyrantCrown.earths(5) && !TyrantCrown.earths(0), "only all six grounded earths the charge");
        helper.succeed();
    }

    // ---- the leftovers (#3453) ----

    /** The pools lie in the band between the spokes; every spoke, causeway, stand and island is dry, and so are the plate and the walk. */
    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void thePoolsLeaveADryWayToEveryStand(GameTestHelper helper) {
        int wet = 0;
        for (int dx = -16; dx <= 16; dx++) {
            for (int dz = -16; dz <= 16; dz++) {
                double r = Math.hypot(dx, dz);
                boolean pool = TyrantWheel.pool(dx, dz);
                if (pool) wet++;
                if (pool && (r < TyrantWheel.POOL_FROM || r > TyrantWheel.POOL_TO)) helper.fail("a pool cell lies off the band at " + dx + ", " + dz);
                if (pool && TyrantWheel.parapet(dx, dz)) helper.fail("the parapet stands in a pool");
            }
        }
        if (wet < 60) helper.fail("the wedges hold only " + wet + " cells of water");
        for (int i = 0; i < TyrantWheel.SPIRES; i++) {
            Vec3 stand = TyrantWheel.stand(Vec3.ZERO, i);
            // walk the causeway from the centre plate to the stand: every step of it is dry
            for (double t = 0.0; t <= 1.0; t += 0.02) {
                if (TyrantWheel.pool(stand.x * t, stand.z * t)) helper.fail("stand " + i + "'s causeway is under water at " + t);
            }
            if (TyrantWheel.pool(Math.round(stand.x), Math.round(stand.z))) helper.fail("stand " + i + " stands in a pool");
            // the spoke's busbar
            double a = TyrantWheel.bearing(i);
            for (double r = TyrantWheel.SPOKE_FROM; r <= ArcTyrantEntity.SPIRE_RING - 1.0; r += 0.5) {
                if (TyrantWheel.pool(Math.cos(a) * r, Math.sin(a) * r)) helper.fail("spoke " + i + " runs under water at " + r);
            }
            for (int n = 0; n < TyrantWheel.ISLANDS; n++) {
                Vec3 isle = TyrantWheel.island(i, n);
                if (TyrantWheel.pool(isle.x, isle.z)) helper.fail("island " + n + " of wedge " + i + " is under water");
                if (TyrantWheel.wedgeOf(Vec3.ZERO, isle) != i) helper.fail("island " + n + " of wedge " + i + " lies in another wedge");
                double r = Math.hypot(isle.x, isle.z);
                if (r < TyrantWheel.POOL_FROM + 1.0 || r > TyrantWheel.POOL_TO - 1.0) helper.fail("island " + n + " of wedge " + i + " is not in the water");
            }
        }
        if (TyrantWheel.PARAPET <= ArcTyrantEntity.SPIRE_RING + 2.0) helper.fail("the parapet crowds the spires");
        helper.succeed();
    }

    /** The Spire Forest's pools are the wheel's own cells, but the Lineman's alcove north of the plinth stays dry (#3485). */
    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void theSpireForestKeepsTheAlcoveDry(GameTestHelper helper) {
        int wet = 0;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                boolean alcove = Math.abs(dx) <= SpireForestPools.ALCOVE_HALF && dz <= SpireForestPools.ALCOVE_FROM;
                if (alcove && SpireForestPools.wet(dx, dz)) helper.fail("the alcove is under water at " + dx + ", " + dz);
                if (!alcove && SpireForestPools.wet(dx, dz) != TyrantWheel.pool(dx, dz)) helper.fail("the hall's pools are not the wheel's at " + dx + ", " + dz);
                if (SpireForestPools.wet(dx, dz)) wet++;
                if (SpireForestPools.wet(dx, dz) && Math.max(Math.abs(dx), Math.abs(dz)) >= 12) helper.fail("a pool reaches the hall's rim at " + dx + ", " + dz);
            }
        }
        if (wet < 60) helper.fail("the hall holds only " + wet + " cells of water");
        if (SpireForestPools.wet(0, -10)) helper.fail("the Lineman's seat is under water");
        helper.succeed();
    }

    /** A stand has one terminal: wire pairs stands, never three, and a pair is mutual. */
    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void wiredStandsLinkInPairsAtMost(GameTestHelper helper) {
        boolean[][] joined = new boolean[TyrantWheel.SPIRES][TyrantWheel.SPIRES];
        joined[0][1] = true; // one run joins 0, 1 and 2; another joins 4 and 5
        joined[0][2] = true;
        joined[1][2] = true;
        joined[5][4] = true;
        int[] with = TyrantWheel.pairs(joined);
        if (with[0] != 1 || with[1] != 0) helper.fail("stands 0 and 1 did not pair");
        if (with[2] != -1) helper.fail("stand 2 took a second terminal: it paired with " + with[2]);
        if (with[3] != -1) helper.fail("an unwired stand paired");
        if (with[4] != 5 || with[5] != 4) helper.fail("stands 4 and 5 did not pair");
        for (int i = 0; i < with.length; i++) {
            if (with[i] >= 0 && with[with[i]] != i) helper.fail("stand " + i + "'s pair is not mutual");
        }
        helper.succeed();
    }

    /** Dissonant: three forks in phase three, four Trips, and the Ground Fault ends on its third earthing. Hollow hunts the lineman. */
    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void theModesForkTripAndHunt(GameTestHelper helper) {
        if (TyrantAttacks.forks(2, true) != 1 || TyrantAttacks.forks(3, false) != 2 || TyrantAttacks.forks(3, true) != 3
                || TyrantAttacks.forks(4, true) != 3) {
            helper.fail("the leader forks to the wrong number of spires");
        }
        if (TyrantAttacks.landsOn(new int[]{1, 2, 3}, new boolean[]{true, true, true}) != TyrantAttacks.EARTHED) {
            helper.fail("a three-fork stroke was not earthed with all three grounded");
        }
        if (TyrantAttacks.landsOn(new int[]{1, 2, 3}, new boolean[]{true, true, false}) != 3) {
            helper.fail("a three-fork stroke did not land on its one live spire");
        }
        if (TyrantCrown.trips(false).length != 3 || TyrantCrown.trips(true).length != 4 || TyrantCrown.trips(true)[3] != 320) {
            helper.fail("the Crown Charge trips at the wrong ticks");
        }
        for (int when : TyrantCrown.trips(true)) {
            if (when + TyrantCrown.TRIP_TELL >= TyrantCrown.LENGTH) helper.fail("a Trip at " + when + " lands after the tenth ring");
        }
        if (TyrantFault.finishes(2) || !TyrantFault.finishes(3)) helper.fail("the Ground Fault ends on the wrong earthing");
        if (TyrantFault.runTicks() != 24) helper.fail("a run to a spire takes " + TyrantFault.runTicks() + " ticks, not 24");
        if (TyrantFault.TELL < 20) helper.fail("the next spoke glows too briefly to reach a breaker");
        if (TyrantFault.next(new int[]{2, 3, 1, 4, 0, 5}, 2) != 3) helper.fail("it ran the same spoke twice running");
        if (TyrantFault.next(new int[]{2, 3, 1, 4, 0, 5}, -1) != 2) helper.fail("its first run was not to the nearest spire");
        java.util.UUID lineman = java.util.UUID.randomUUID();
        if (!ArcTyrantEntity.huntsLineman(true, lineman)) helper.fail("Hollow did not hunt the lineman");
        if (ArcTyrantEntity.huntsLineman(false, lineman)) helper.fail("it hunted the lineman outside Hollow");
        if (ArcTyrantEntity.huntsLineman(true, null)) helper.fail("it hunted nobody");
        helper.succeed();
    }

    /** The placed-block rule holds inside the parapet and pops at 60 ticks; the Master Switch's back is to the throne (#3459). */
    @GameTest(template = "empty", batch = "arc_tyrant_wheel")
    public static void placedBlocksPopAndTheSwitchFacesOut(GameTestHelper helper) {
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        if (!TyrantPlaced.inside(centre, new BlockPos(0, 64, 14))) helper.fail("a block inside the parapet is not under the rule");
        if (TyrantPlaced.inside(centre, new BlockPos(0, 64, 16))) helper.fail("a block outside the parapet is under the rule");
        if (TyrantPlaced.inside(centre, new BlockPos(0, 64 + 31, 0))) helper.fail("the rule reaches over 30 blocks up");
        if (TyrantPlaced.pops(100L, 159L) || !TyrantPlaced.pops(100L, 160L)) helper.fail("a placed block does not pop at 60 ticks");
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockState thrown = TyrantRegistry.MASTER_SWITCH.get().defaultBlockState()
                .setValue(MasterSwitchBlock.FACING, Direction.SOUTH);
        if (!MasterSwitchBlock.throne(at, thrown).equals(at.north())) helper.fail("the throne's foot is not behind the switch");
        if (thrown.getValue(MasterSwitchBlock.CLOSED)) helper.fail("a new switch stands closed");
        if (FusePlateItem.thrown(FusePlateItem.CLOSE) != 0.0 || FusePlateItem.thrown(0) != 1.0) helper.fail("the blade's throw does not run 0 to 1");
        helper.succeed();
    }
}
