package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.cannon.CannonShot;
import com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo;
import com.cybersicilian.exile_frontier.boss.echoes.StarwatchChartItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The arrival's rules (#3454), asked as plain numbers: how long the rift stays open, what counts as the gun's mouth,
 * where arrivals stand, that the closed Star is solid underfoot, where the Echoes' wells lie and which sky stars a
 * world's flags light. Nothing is spawned in the Dark Realm.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HollowRiftGameTest {
    private HollowRiftGameTest() {
    }

    @GameTest(template = "empty")
    public static void theRiftStaysOpenOneNight(GameTestHelper helper) {
        helper.assertTrue(!HollowRift.open(Long.MIN_VALUE, 500L), "a gun that never fired has no rift");
        helper.assertTrue(HollowRift.open(1000L, 1000L) && HollowRift.open(1000L, 1000L + CannonShot.COOLING - 1), "open from the shot for a day");
        helper.assertTrue(!HollowRift.open(1000L, 1000L + CannonShot.COOLING), "and shut when the gun has cooled");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theGunsMouthIsTheRift(GameTestHelper helper) {
        BlockPos muzzle = new BlockPos(0, 119, 0);
        helper.assertTrue(HollowRift.inMouth(muzzle, new Vec3(0.5, 119.0, 0.5)), "the bore's middle is in the mouth");
        helper.assertTrue(HollowRift.inMouth(muzzle, new Vec3(10.5, 116.0, 0.5)), "so is someone falling in near its lip");
        helper.assertTrue(!HollowRift.inMouth(muzzle, new Vec3(17.5, 120.0, 0.5)), "the crown's walk, where the Vigil knelt, is not");
        helper.assertTrue(!HollowRift.inMouth(muzzle, new Vec3(0.5, 100.0, 0.5)), "nor is the bore far below");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void arrivalsStandOnTheLandingAndTheStarHangsSouth(GameTestHelper helper) {
        for (int i = 0; i < 8; i++) {
            Vec3 at = HollowRift.place(i, 8);
            helper.assertTrue(Math.abs(at.x - HollowRift.LANDING.x) <= 7.0 && Math.abs(at.z - HollowRift.LANDING.z) <= 7.0,
                    "arrival " + i + " stands on the 15 by 15 slab");
        }
        helper.assertTrue(HollowRift.place(0, 1).equals(HollowRift.LANDING), "one arrival stands at its middle");
        helper.assertTrue(Math.abs(HollowRift.STAR.z - HollowRift.LANDING.z - HollowStarEntity.LANDING) < 1.0E-6
                && HollowRift.STAR.x == HollowRift.LANDING.x, "the Star hangs 68 south of the Landing");
        helper.assertTrue((int) Math.floor(HollowRift.STAR.y) - 2 == (int) HollowRift.LANDING.y, "with its field at the Landing's height");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theClosedStarIsSolidUnderfoot(GameTestHelper helper) {
        HollowStarEntity star = helper.spawn(com.cybersicilian.exile_frontier.registry.FrontierRegistries.HOLLOW_STAR.get(), new BlockPos(1, 8, 1));
        star.arena().off();
        helper.assertTrue(star.walkable(), "closed, its plates can be stood on");
        star.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eachEchoHasItsWellAndItsStar(GameTestHelper helper) {
        for (Echo echo : Echo.values()) {
            Vec3 well = StarwatchChartItem.well(echo);
            double out = Math.hypot(well.x - HollowRift.LANDING.x, well.z - HollowRift.LANDING.z);
            helper.assertTrue(out >= 150.0 && out <= 250.0, echo + "'s well lies 150 to 250 from the Landing, was " + out);
            helper.assertTrue(well.z <= HollowRift.LANDING.z, echo + "'s shard is not where the Star hung");
        }
        helper.assertTrue(HollowNet.echoMask(f -> false) == 0, "no Echo set, no star");
        helper.assertTrue(HollowNet.echoMask("boss/echo_broken_chord"::equals) == 2, "the Chord's flag lights the second");
        helper.assertTrue(HollowNet.echoMask(f -> f.startsWith("boss/echo_")) == 7, "all three light all three");
        helper.succeed();
    }
}
