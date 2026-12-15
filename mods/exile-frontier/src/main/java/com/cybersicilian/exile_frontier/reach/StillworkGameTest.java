package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Stillwork Reach (#3302): rotation-only rule, Keeper Hall, Tensium Ore, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StillworkGameTest {
    private StillworkGameTest() {}

    @GameTest(template = "empty")
    public static void stillworkRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(StillworkRule.machineRate(level, false) == 1.0, "overworld runs off-rule machines at full rate");
        h.assertTrue(StillworkRule.machineRate(level, true) == 1.0, "kinetic machines run at full rate");
        h.assertTrue(StillworkRule.OFF_RULE_RATE == 0.25, "Stillwork soft gate is 1/4 rate");

        BlockPos center = h.absolutePos(new BlockPos(14, 2, 14));
        ReachHalls.buildStillworkHall(level, center);
        h.assertTrue(level.getBlockState(center).is(ReachRegistry.TENSIUM_ORE.get()),
                "central escapement dais sits on Tensium Ore");
        h.assertTrue(!(level.getBlockState(center.above()).getBlock()
                        instanceof com.cybersicilian.exile_frontier.boss.escapement.DialKeyholeBlock),
                "the first court still holds a keyhole: it is the Great Dial's alone (#3453)");
        h.assertTrue(!StillworkDial.arbor(level, center.above()), "a court with no dial reads as the Dial's arbor");

        h.assertTrue(ReachRegistry.TENSIUM_INGOT.get() != null, "Tensium Ingot registered");
        h.assertTrue(ReachFauna.BRASS_DRONE.get().create(level) != null, "Brass Drone spawns");
        h.assertTrue(ReachFauna.PENDULUM_STALKER.get().create(level) != null, "Pendulum Stalker spawns");
        h.assertTrue(ReachFauna.GEAR_RAIDER.get().create(level) != null, "Gear Raider spawns");
        h.succeed();
    }

    /** The Great Dial (#3459): the dais and keyhole at its centre, gold at twelve, the rings' radii the clock's own. */
    @GameTest(template = "empty")
    public static void theGreatDialIsTheClocksSize(GameTestHelper h) {
        h.assertTrue(StillworkDial.onFace(0, StillworkDial.FACE) && !StillworkDial.onFace(0, StillworkDial.FACE + 2),
                "the face does not end at radius " + StillworkDial.FACE);
        int[] twelve = StillworkDial.at(0.0, StillworkDial.MARK_TO), three = StillworkDial.at(0.25, StillworkDial.MARK_TO);
        h.assertTrue(twelve[0] == 0 && twelve[1] == -StillworkDial.MARK_TO, "twelve o'clock is not north");
        h.assertTrue(three[0] == StillworkDial.MARK_TO && three[1] == 0, "three o'clock is not east: the hours do not run clockwise");
        h.assertTrue(StillworkDial.plate(5.0) != StillworkDial.plate(13.0) && StillworkDial.plate(13.0) != StillworkDial.plate(23.5),
                "the rings do not read apart");
        for (int i = 0; i < StillworkDial.LAMPS; i++) {
            int[] lamp = StillworkDial.at((i + 0.5) / StillworkDial.LAMPS, StillworkDial.LAMP_AT);
            double r = Math.sqrt(lamp[0] * lamp[0] + lamp[1] * lamp[1]);
            h.assertTrue(r > StillworkDial.INNER + 1 && r < StillworkDial.MIDDLE - 1, "lamp " + i + " is not in the middle ring");
        }
        BlockPos center = new BlockPos(0, 64, 0), seat = StillworkDial.seat(center);
        h.assertTrue(!StillworkDial.onFace(seat.getX(), seat.getZ()), "the Horologist sits on the face");
        double ribGap = 2.0 * Math.PI * StillworkDial.FACE / StillworkDial.RIBS;
        h.assertTrue(ribGap >= 8.0 && ribGap < 9.0, "the ribs stand " + ribGap + " apart at the rim, not about 8");
        h.succeed();
    }
}
