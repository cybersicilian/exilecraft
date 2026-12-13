package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Crucible Wyrm's rules, headless and without the serpent (docs/bosses/17-crucible-wyrm.md § GameTests; #3145): a
 * ride's length by phase and its crest's four stages; the catch never sets anyone down on a deck whose bell is
 * ringing, nor in a forge; the decks stand where the plan's table has them; the coil tightens from 6 to 3; a slop wets
 * a deck's outer two rings only; the Twin Breach's lanes and the crabs' cap by players; each bead's place down the
 * chain.
 *
 * <p>Left for a live fight: standing on its back and being carried, the Roll and the dive, the damage gate, the bells
 * and the sinking, the rafts, the crabs' crawl and clamp.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrucibleWyrmGameTest {
    private CrucibleWyrmGameTest() {
    }

    @GameTest(template = "empty", batch = "crucible_wyrm_ride")
    public static void rideLengthsAndTheCrest(GameTestHelper helper) {
        helper.assertTrue(WyrmRide.length(1, false) == 160 && WyrmRide.length(2, false) == 120
                && WyrmRide.length(3, false) == 100, "a ride is 160, 120 and 100 ticks by phase");
        helper.assertTrue(WyrmRide.length(1, true) == 200 && WyrmRide.length(3, true) == 200, "a coil's ride is 200 ticks");
        helper.assertTrue(WyrmRide.crest(160, 160) == 4 && WyrmRide.crest(0, 160) == 0, "the crest is full at the start, out at the end");
        int last = 4;
        for (int left = 160; left >= 0; left--) {
            int stage = WyrmRide.crest(left, 160);
            helper.assertTrue(stage == last || stage == last - 1, "the crest skipped a stage at " + left);
            last = stage;
        }
        helper.assertTrue(WyrmRide.crest(1, 160) == 1, "the crest's last stage holds to the last tick");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "crucible_wyrm_basin")
    public static void theCatchNeverLandsOnARingingDeckOrInAForge(GameTestHelper helper) {
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        Vec3 nw = WyrmBasin.deck(centre, WyrmBasin.NORTH_WEST);
        WyrmBasin quiet = WyrmBasin.standing(-1), ringing = WyrmBasin.standing(WyrmBasin.NORTH_WEST);
        Vec3 beside = nw.add(5.0, 0.0, 5.0); // in the glass off the deck's inner corner
        Vec3 onto = quiet.footing(centre, beside, 0L);
        helper.assertTrue(WyrmBasin.ringOf(centre, WyrmBasin.NORTH_WEST, onto) >= 0, "the nearest sound deck was not the footing: " + onto);
        helper.assertTrue(WyrmBasin.ringOf(centre, WyrmBasin.NORTH_WEST, onto) < WyrmBasin.HALF - 1, "the catch landed in the forge: " + onto);
        Vec3 away = ringing.footing(centre, beside, 0L);
        helper.assertTrue(WyrmBasin.ringOf(centre, WyrmBasin.NORTH_WEST, away) < 0, "the catch landed on a ringing deck: " + away);
        helper.assertTrue(ringing.nearRinging(centre, nw, 1.0) && !quiet.nearRinging(centre, nw, 1.0), "a ringing deck did not read as ringing");
        helper.assertTrue(ringing.nearestDeck(centre, nw) != WyrmBasin.NORTH_WEST, "a ringing deck was offered to coil on");
        for (int i = 0; i < WyrmBasin.DECKS; i++) { // with every deck ringing there is still the Strand
            WyrmBasin all = WyrmBasin.standing(-1);
            for (int d = 0; d < WyrmBasin.DECKS; d++) all.ring(d);
            Vec3 to = all.footing(centre, WyrmBasin.deck(centre, i), 0L);
            helper.assertTrue(WyrmBasin.onStrand(centre, to), "no footing but the Strand, and the catch missed it: " + to);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "crucible_wyrm_basin")
    public static void theDecksStandWhereThePlanHasThem(GameTestHelper helper) {
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        Vec3 w = WyrmBasin.deck(centre, WyrmBasin.WEST), e = WyrmBasin.deck(centre, WyrmBasin.EAST);
        Vec3 nw = WyrmBasin.deck(centre, WyrmBasin.NORTH_WEST), ne = WyrmBasin.deck(centre, WyrmBasin.NORTH_EAST);
        helper.assertTrue(w.x < centre.x - 19.0 && Math.abs(w.z - centre.z) < 0.01, "the west deck is not west: " + w);
        helper.assertTrue(e.x > centre.x + 19.0 && Math.abs(e.z - centre.z) < 0.01, "the east deck is not east: " + e);
        helper.assertTrue(nw.x < centre.x && nw.z < centre.z && ne.x > centre.x && ne.z < centre.z, "the north decks are not north");
        helper.assertTrue(!WyrmBasin.onStrand(centre, w) && !WyrmBasin.onStrand(centre, nw), "a deck stands on the Strand");
        helper.assertTrue(WyrmBasin.onStrand(centre, centre.add(0.0, 0.0, 26.0)), "the Strand is not south");
        helper.assertTrue(WyrmBasin.ringOf(centre, WyrmBasin.WEST, w) == WyrmBasin.HALF
                && WyrmBasin.ringOf(centre, WyrmBasin.WEST, w.add(4.0, 0.0, 0.0)) == 0
                && WyrmBasin.ringOf(centre, WyrmBasin.WEST, w.add(5.0, 0.0, 0.0)) < 0, "a deck is not nine across");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "crucible_wyrm_blows")
    public static void theCoilTheSlopTheLanesAndTheCrabs(GameTestHelper helper) {
        helper.assertTrue(WyrmCoil.radius(0) == 6.0 && WyrmCoil.radius(WyrmCoil.CLOSE) == 3.0
                && WyrmCoil.radius(WyrmCoil.CLOSE * 2) == 3.0, "the coil closes from 6 to 3 and no tighter");
        helper.assertTrue(WyrmCoil.radius(50) < 6.0 && WyrmCoil.radius(50) > 3.0, "the coil does not tighten steadily");
        helper.assertTrue(WyrmWake.wets(0) && WyrmWake.wets(1) && !WyrmWake.wets(2) && !WyrmWake.wets(4) && !WyrmWake.wets(-1),
                "a slop wets the outer two rings of a deck and nothing else");
        helper.assertTrue(WyrmAttacks.lanes(1) == 1 && WyrmAttacks.lanes(2) == 2 && WyrmAttacks.lanes(5) == 2
                && WyrmAttacks.lanes(6) == 3, "a twin breach is two lanes, three from six players");
        helper.assertTrue(WyrmCrabs.cap(1) == 1 && WyrmCrabs.cap(4) == 4 && WyrmCrabs.cap(12) == 8, "crabs cap at one a player, eight at most");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "crucible_wyrm_blows")
    public static void eachBeadRidesItsPlaceDownTheChain(GameTestHelper helper) {
        helper.assertTrue(WyrmRig.arcOf(WyrmRig.HEAD) < 0.0, "the head rides its clips, not the path");
        double last = 0.0;
        for (int i = 1; i <= WyrmRig.BEADS; i++) {
            double arc = WyrmRig.arcOf(WyrmRig.shell(i));
            helper.assertTrue(arc == WyrmRig.arcOfBead(i) && arc > last, "bead " + i + " is out of place: " + arc);
            last = arc;
        }
        double tail = WyrmRig.arcOf(WyrmRig.TAIL);
        helper.assertTrue(tail > last && tail <= CrucibleWyrmEntity.BODY, "the tail is not at the chain's end: " + tail);
        helper.succeed();
    }
}
