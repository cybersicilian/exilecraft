package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
 * <p>Left for a live fight: throwing a switch and its spring, Backfeed, the spokes' sting, Live Water, the Trips, the
 * Grand Earthing and the Discharge.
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
}
