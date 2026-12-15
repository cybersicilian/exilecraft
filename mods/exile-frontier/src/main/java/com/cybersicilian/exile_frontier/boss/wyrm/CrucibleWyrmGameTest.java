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

    /** #3453: the catwalks ring the decks outside the Wyrm's lap, reach the Strand at both ends, and hang from their decks. */
    @GameTest(template = "empty", batch = "crucible_wyrm_catwalks")
    public static void catwalksRingTheDecksOutsideTheLap(GameTestHelper helper) {
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        for (int span = 0; span < WyrmBasin.SPANS; span++) {
            java.util.List<net.minecraft.core.BlockPos> cells = WyrmBasin.catwalk(centre, span);
            helper.assertTrue(cells.size() >= 4, "catwalk " + span + " is only " + cells.size() + " planks long");
            for (net.minecraft.core.BlockPos cell : cells) {
                Vec3 at = Vec3.atBottomCenterOf(cell);
                double r = Math.hypot(at.x - centre.x, at.z - centre.z);
                helper.assertTrue(r > CrucibleWyrmEntity.LAP + 3.0, "catwalk " + span + " crosses the Wyrm's lap at " + cell);
                helper.assertTrue(cell.getY() == 64, "catwalk " + span + " is not at the decks' floor");
                for (int deck = 0; deck < WyrmBasin.DECKS; deck++) {
                    helper.assertTrue(WyrmBasin.ringOf(centre, deck, at) < 0, "catwalk " + span + " lays planks on a deck");
                }
            }
        }
        java.util.List<net.minecraft.core.BlockPos> toShore = WyrmBasin.catwalk(centre, 0);
        Vec3 shoreEnd = Vec3.atBottomCenterOf(toShore.get(0));
        helper.assertTrue(WyrmBasin.onStrand(centre, shoreEnd), "the west catwalk does not reach the Strand: " + shoreEnd);
        helper.assertTrue(WyrmBasin.hangsFrom(0, WyrmBasin.WEST) && WyrmBasin.hangsFrom(1, WyrmBasin.WEST)
                && !WyrmBasin.hangsFrom(2, WyrmBasin.WEST), "the west deck's catwalks are not the Strand's and the north-west's");
        helper.assertTrue(WyrmBasin.hangsFrom(4, WyrmBasin.EAST) && WyrmBasin.hangsFrom(3, WyrmBasin.EAST),
                "the east deck's catwalks are not the Strand's and the north-east's");
        helper.succeed();
    }

    /** #3453: the last ride runs from the Strand's edge to the sea gate, a shelf two wide on each side of its path. */
    @GameTest(template = "empty", batch = "crucible_wyrm_last_ride")
    public static void theLastRideRunsShelvedToTheGate(GameTestHelper helper) {
        Vec3 centre = new Vec3(0.5, 64.0, 0.5);
        Vec3 head = WyrmLastRide.beachHead(centre), gate = WyrmLastRide.gate(centre);
        helper.assertTrue(head.z > centre.z + CrucibleWyrmEntity.LAP && gate.z < centre.z - CrucibleWyrmEntity.LAP,
                "the beach is not south of the lap and the gate north of it");
        helper.assertTrue(WyrmBasin.onStrand(centre, centre.add(0.0, 0.0, WyrmLastRide.BEACH_Z + 2.0)),
                "it does not beach along the Strand's seaward edge");
        int ticks = WyrmLastRide.rideTicks(centre);
        helper.assertTrue(ticks >= 200 && ticks <= 240, "the last ride lasts " + ticks + " ticks, not the plan's 200 or so");
        Vec3 way = gate.subtract(head).normalize();
        java.util.Set<Long> shelf = new java.util.HashSet<>();
        for (int t = 0; t <= ticks; t++) {
            Vec3 at = head.add(way.scale(Math.min(t * CrucibleWyrmEntity.SWIM, head.distanceTo(gate))));
            for (Vec3 cell : WyrmLastRide.shelfBeside(at, way)) {
                helper.assertTrue(Math.abs((cell.x - at.x) * way.z - (cell.z - at.z) * way.x) >= 1.9,
                        "a shelf cell lies under the body");
                shelf.add(net.minecraft.core.BlockPos.asLong((int) Math.floor(cell.x), 64, (int) Math.floor(cell.z)));
            }
        }
        // unbroken: every block of the path has shelf beside it on each side
        Vec3 side = new Vec3(-way.z, 0.0, way.x);
        for (double d = 0.0; d <= head.distanceTo(gate); d += 1.0) {
            for (int s = -1; s <= 1; s += 2) {
                Vec3 on = head.add(way.scale(d)).add(side.scale(2.5 * s));
                boolean near = false;
                for (int dx = -1; dx <= 1 && !near; dx++) {
                    for (int dz = -1; dz <= 1 && !near; dz++) {
                        near = shelf.contains(net.minecraft.core.BlockPos.asLong((int) Math.floor(on.x) + dx, 64, (int) Math.floor(on.z) + dz));
                    }
                }
                helper.assertTrue(near, "the shelf is broken " + d + " blocks along the run");
            }
        }
        helper.assertTrue(WyrmRide.rollEvery(true) == 50 && WyrmRide.rollEvery(false) == WyrmRide.ROLL_EVERY,
                "the last ride does not roll every 50 ticks");
        helper.succeed();
    }

    /** #3453: Dissonant's tide, Hollow's watch of the Strand, and a Twin Breach's lanes timed to the body's runs. */
    @GameTest(template = "empty", batch = "crucible_wyrm_modes")
    public static void theTideTheWatchAndTheTwinLanes(GameTestHelper helper) {
        helper.assertTrue(WyrmModes.tideRuns(true, 3, 0.25F) && !WyrmModes.tideRuns(true, 3, 0.26F)
                && !WyrmModes.tideRuns(false, 3, 0.1F) && !WyrmModes.tideRuns(true, 2, 0.1F),
                "the tide does not run in Dissonant's phase three from a quarter health");
        WyrmBasin basin = WyrmBasin.standing(null);
        Vec3 centre = new Vec3(0.5, 64.0, 0.5), edge = centre.add(0.0, 0.0, WyrmBasin.STRAND_FROM + 0.5);
        helper.assertTrue(!basin.inShallows(centre, edge) && basin.onDryStrand(centre, edge), "the Strand's edge is shallows before the tide");
        int rows = 0;
        while (basin.tideIn()) rows++;
        helper.assertTrue(rows == WyrmBasin.TIDE_MOST && basin.tide() == 6, "the tide took " + rows + " rows, not 6");
        helper.assertTrue(basin.inShallows(centre, edge) && !basin.onDryStrand(centre, edge), "the tide left the edge dry");
        Vec3 caught = basin.footing(centre, edge, 0L);
        helper.assertTrue(!basin.inShallows(centre, caught), "the catch set a rider down in the shallows: " + caught);
        int[] on = new int[WyrmModes.WATCH], all = new int[WyrmModes.WATCH];
        java.util.Arrays.fill(all, 4);
        java.util.Arrays.fill(on, 2);
        helper.assertTrue(!WyrmModes.strandBound(on, all), "half the group's time on the Strand already beaches it");
        on[0] = 3;
        helper.assertTrue(WyrmModes.strandBound(on, all), "more than half the group's time on the Strand does not beach it");
        helper.assertTrue(!WyrmModes.strandBound(new int[WyrmModes.WATCH], new int[WyrmModes.WATCH]), "an empty basin beaches it");
        helper.assertTrue(WyrmAttacks.twinTell(1) - WyrmRig.BREACH_TELL == WyrmRig.BREACH_RUN
                && WyrmAttacks.twinTell(2) - WyrmAttacks.twinTell(1) == WyrmRig.BREACH_RUN,
                "a twin lane's tell does not end as the body's run before it does");
        helper.succeed();
    }

    /** A lure cast from the Casting Stone lands the basin's centre where the stone stands on the Strand's edge (#3459). */
    @GameTest(template = "empty", batch = "crucible_wyrm_ride")
    public static void theCastingStoneStandsOnTheStrand(GameTestHelper helper) {
        net.minecraft.core.BlockPos stone = new net.minecraft.core.BlockPos(0, 64, 0);
        net.minecraft.world.level.block.state.BlockState facing = WyrmRegistry.CASTING_STONE.get().defaultBlockState()
                .setValue(CastingStoneBlock.FACING, net.minecraft.core.Direction.NORTH);
        net.minecraft.core.BlockPos lands = CastingStoneBlock.lands(stone, facing);
        helper.assertTrue(lands.equals(stone.north(CastingStoneBlock.CAST)), "a north-facing stone casts to " + lands);
        Vec3 centre = Vec3.atBottomCenterOf(lands), at = Vec3.atBottomCenterOf(stone);
        helper.assertTrue(WyrmBasin.onStrand(centre, at), "the stone is not on the Strand of the basin it casts");
        helper.assertTrue(at.distanceTo(centre) > CrucibleWyrmEntity.LAP + 2.0, "the stone stands inside the Wyrm's lap");
        helper.assertTrue(at.distanceTo(centre) < CrucibleWyrmEntity.PRESENT, "whoever casts is not in the fight");
        helper.succeed();
    }
}
