package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.HeightQuarry;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Iron Harrier's lever, headless (docs/bosses/15-iron-harrier.md § GameTests, #3001): a quarry above the red row
 * draws a climb and one below does not; while the lamps blink amber nothing does; a firework rocket above the line is
 * a quarry with no player up there; tearing a wing's four panels lowers the line a row (4 blocks in open sky); floored
 * lasts 100 / 80 / 60 by phase and 140 alone; the eye takes blows only floored and the bay only open; Hollow's spent
 * perch; and its parts fit the 32 zones a parted mob may have.
 *
 * <p>The Eyrie's slice: the Eyrie read off its falconer's post whichever way it is turned (sixty-four lamps in the
 * wall, the beacon over the mast, the shaft and the rim as the fight's ground), the beacon as the open-sky line, the
 * Mast Rake's band, and the merlins' cap. The iris opening, the nets and their restore want the template placed
 * round the post: a play check.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HarrierGameTest {
    private HarrierGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "harrier_lever")
    public static void aQuarryAboveTheLineDrawsAClimb(GameTestHelper helper) {
        HarrierFlight flight = new HarrierFlight();
        flight.deck(new Vec3(0.5, 64.0, 0.5));
        double line = flight.line(1, 0);
        helper.assertTrue(Math.abs(line - 94.0) < 1.0E-6, "the top row stood at " + line);
        helper.assertTrue(flight.drawsClimb(line + 1.0, line, 0L, 2), "a quarry above the line drew no climb");
        helper.assertFalse(flight.drawsClimb(line - 1.0, line, 0L, 2), "a quarry under the line drew a climb");
        helper.assertTrue(HarrierFlight.stalls(line, line) && !HarrierFlight.stalls(line - 0.1, line), "the stall test is off");
        flight.airBack(HarrierFlight.AIR_BACK);
        helper.assertFalse(flight.drawsClimb(line + 10.0, line, 0L, 2), "it climbed while the lamps blinked amber");
        for (int i = 0; i < HarrierFlight.AIR_BACK; i++) flight.tick();
        helper.assertTrue(flight.drawsClimb(line + 1.0, line, 0L, 2), "it never got its air back");
        flight.stalled(1000L, new Vec3(3.0, 95.0, 3.0));
        helper.assertFalse(flight.drawsClimb(line + 1.0, line, 1100L, 8), "eight drew a stall within its gap");
        helper.assertTrue(flight.drawsClimb(line + 1.0, line, 1000L + HarrierFlight.CROWD_STALL_GAP, 8), "eight never drew one");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "harrier_rows")
    public static void tornWingsLowerTheLine(GameTestHelper helper) {
        helper.assertTrue(HarrierFlight.lineAbove(1, 0) == 30.0 && HarrierFlight.lineAbove(1, 1) == 24.0
                && HarrierFlight.lineAbove(1, 3) == 12.0 && HarrierFlight.lineAbove(1, 4) == 12.0, "the shaft's rows are off");
        helper.assertTrue(HarrierFlight.lineAbove(2, 0) - HarrierFlight.lineAbove(2, 1) == HarrierFlight.OPEN_STEP,
                "a torn wing in open sky lowered the line other than one step");
        helper.assertTrue(HarrierFlight.lineAbove(3, 0) == 30.0 + HarrierFlight.BURN_RISE, "the burn did not raise the line");
        Set<String> broken = new HashSet<>();
        for (int i = 0; i < HarrierRig.PANELS - 1; i++) broken.add(HarrierRig.sail("fl", i));
        helper.assertTrue(HarrierRig.tornWings(broken::contains) == 0, "three panels tore a wing");
        broken.add(HarrierRig.sail("fl", HarrierRig.PANELS - 1));
        helper.assertTrue(HarrierRig.tornWings(broken::contains) == 1, "four panels did not tear a wing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "harrier_parts")
    public static void flooredBaresItsHullAndEye(GameTestHelper helper) {
        helper.assertTrue(HarrierRig.PARTS.zones().size() <= BossParts.MAX_ZONES,
                "its parts have " + HarrierRig.PARTS.zones().size() + " zones");
        helper.assertTrue(HarrierRig.flooredTicks(1, 3) == 100 && HarrierRig.flooredTicks(2, 3) == 80
                && HarrierRig.flooredTicks(3, 3) == 60 && HarrierRig.flooredTicks(1, 1) == HarrierRig.FLOORED_SOLO,
                "floored ticks are off");
        helper.assertTrue(HarrierRig.scale(HarrierRig.EYE, false, false) == 0.0F, "the eye took a blow in flight");
        helper.assertTrue(HarrierRig.scale(HarrierRig.EYE, true, false) > 0.0F, "the eye refused a blow floored");
        helper.assertTrue(HarrierRig.scale(HarrierRig.HULL, true, false) > HarrierRig.scale(HarrierRig.HULL, false, false),
                "the hull is no softer floored");
        helper.assertTrue(HarrierRig.scale(HarrierRig.BAY, false, false) == 0.0F
                && HarrierRig.scale(HarrierRig.BAY, false, true) > 0.0F, "the bay is open shut or shut open");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "harrier_hollow")
    public static void hollowSpendsAPerch(GameTestHelper helper) {
        HarrierFlight flight = new HarrierFlight();
        Vec3 nest = new Vec3(10.5, 90.0, 10.5);
        flight.stalled(0L, nest);
        helper.assertFalse(flight.perchSpent(nest), "one stall spent the perch");
        flight.stalled(10L, nest.add(0.5, 0.0, 0.5));
        helper.assertTrue(flight.perchSpent(nest), "two stalls from one perch did not spend it");
        helper.assertFalse(flight.perchSpent(nest.add(12.0, 0.0, 0.0)), "another perch was spent");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "harrier_lure")
    public static void aRocketAboveTheLineIsAQuarry(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            FireworkRocketEntity rocket = helper.spawn(EntityType.FIREWORK_ROCKET, new BlockPos(1, 5, 1));
            Vec3 centre = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            HeightQuarry.Pick pick = HeightQuarry.highest(helper.getLevel(), centre, 8.0, 2.0, 16.0);
            helper.assertTrue(pick != null && pick.entity() == rocket && pick.lure(), "the rocket was not its quarry");
            HarrierFlight flight = new HarrierFlight();
            flight.deck(centre);
            double line = centre.y + 3.0;
            helper.assertTrue(pick != null && flight.drawsClimb(pick.at().y, line, 0L, 1),
                    "a rocket above the line drew no climb with no player up there");
            rocket.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "harrier_eyrie")
    public static void theEyrieIsReadOffItsPost(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
            helper.assertTrue(HarrierEyrie.at(helper.getLevel(), at) == null, "bare air read as an Eyrie");
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                helper.getLevel().setBlockAndUpdate(at, HarrierRegistry.FALCONERS_POST.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
                HarrierEyrie eyrie = HarrierEyrie.at(helper.getLevel(), at);
                helper.assertTrue(eyrie != null, "no Eyrie at a post facing " + facing);
                Set<BlockPos> lamps = new HashSet<>();
                for (int row = 0; row < HarrierEyrie.ROWS.length; row++) {
                    for (int k = 0; k < HarrierEyrie.LAMPS; k++) {
                        BlockPos lamp = eyrie.lamp(row, k);
                        lamps.add(lamp);
                        helper.assertTrue(lamp.getY() - at.getY() == HarrierEyrie.ROWS[row], "a lamp stood off its row");
                    }
                }
                helper.assertTrue(lamps.size() == HarrierEyrie.ROWS.length * HarrierEyrie.LAMPS, "two lamps shared a cell");
                BlockPos beacon = eyrie.beacon();
                helper.assertTrue(beacon.equals(at.relative(facing, HarrierEyrie.MAST_X).above((int) HarrierEyrie.BEACON)),
                        "the beacon is not over the mast, toward the post's facing");
                Vec3 deck = eyrie.deck();
                helper.assertTrue(eyrie.inFight(deck.add(HarrierEyrie.R - 1.0, 12.0, 0.0), 1), "a gallery is out of the fight");
                Vec3 rim = deck.add(HarrierEyrie.RIM - 2.0, HarrierEyrie.DEEP + 1.0, 0.0);
                helper.assertFalse(eyrie.inFight(rim, 1), "the rim was in the fight before the iris broke");
                helper.assertTrue(eyrie.inFight(rim, 2), "the rim is out of the fight in open sky");
                Vec3 nest = eyrie.mastFoot().add(0.0, HarrierEyrie.NEST, 0.0);
                helper.assertTrue(eyrie.onMast(nest) && !eyrie.onMast(deck), "the mast is not where its ladder is");
            }
            helper.getLevel().removeBlock(at, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "harrier_eyrie")
    public static void theBeaconIsTheOpenSkyLine(GameTestHelper helper) {
        double open = HarrierEyrie.BEACON;
        helper.assertTrue(HarrierFlight.lineAbove(2, 0, open) == open, "the open-sky line is not the beacon");
        helper.assertTrue(HarrierFlight.lineAbove(2, 1, open) == open - HarrierFlight.OPEN_STEP,
                "a torn wing lowered the beacon's line other than one step");
        helper.assertTrue(HarrierFlight.lineAbove(1, 0, open) == 30.0, "the beacon moved the shaft's rows");
        helper.assertTrue(HarrierFlight.lineAbove(3, 0, open) == open + HarrierFlight.BURN_RISE, "the burn did not raise it");
        helper.assertTrue(HarrierEyrie.rowAt(30.0) == 0 && HarrierEyrie.rowAt(12.0) == 3 && HarrierEyrie.rowAt(open) == -1,
                "the lamp rows are off");
        helper.assertTrue(HarrierEyrie.inBand(20.0, 22.5) && !HarrierEyrie.inBand(20.0, 24.0),
                "the Mast Rake's band is off: a climber out of it was raked, or one in it was not");
        helper.assertTrue(MerlinEntity.cap(1) == 2 && MerlinEntity.cap(7) == 2 && MerlinEntity.cap(8) == 3,
                "the merlins' cap is off");
        helper.succeed();
    }
}
