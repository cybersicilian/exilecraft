package com.cybersicilian.exile_ramps;

import com.cybersicilian.exile_ramps.ExileRamps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Corners: a ramp placed against the side of a crossing ramp lays a hip or a valley square ({@link RampUnit}), which
 * vehicles ride over and which breaks as one. In the {@code ramp_yard} template (11 x 4 x 11) everything stands on a
 * stone floor at y = 0.
 */
@GameTestHolder(ExileRamps.MODID)
@PrefixGameTestTemplate(false)
public final class RampCornerGameTest {
    private RampCornerGameTest() {}

    private static final int L = RampBlock.LENGTH;
    /** Player yaw for looking north and west. */
    private static final float NORTH = 180, WEST = 90;

    /**
     * A platform at x, z <= 2 with a ramp climbing west onto its east side (row z = 2). A ramp climbing north into that
     * ramp's side lays a hip over x, z in 3..6, falling away from the platform's corner.
     */
    @GameTest(template = "ramp_yard", timeoutTicks = 40)
    public static void aRampIntoACrossingRampsSideLaysAHip(GameTestHelper helper) {
        floor(helper);
        for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(WEST);
        RampGameTest.place(helper, player, Blocks.OAK_STAIRS, new BlockPos(3, 1, 2));
        player.setYRot(NORTH);
        RampGameTest.place(helper, player, Blocks.OAK_STAIRS, new BlockPos(4, 1, 3));

        String wrong = square(helper, 3, 3, Direction.WEST, true);
        if (wrong != null) {
            helper.fail(wrong);
            return;
        }
        // Up the hip's diagonal onto the platform's corner.
        double y = RampGameTest.drive(helper, new Vec3(6.6, 1, 6.6), new Vec3(-0.07, 0, -0.07), 70);
        if (Math.abs(y - 2) > 0.01) {
            helper.fail("A low-step cart should ride up the hip's diagonal onto the platform; it ended at y " + y);
            return;
        }
        breaksAsOne(helper, player, 3, 3);
    }

    /**
     * Walls along z = 0 and x = 0, and a ramp climbing west onto the x = 0 wall in row z = 5. A ramp climbing north
     * onto the z = 0 wall whose foot meets that ramp's side lays a valley over x, z in 1..4.
     */
    @GameTest(template = "ramp_yard", timeoutTicks = 40)
    public static void aRampWhoseFootMeetsACrossingRampLaysAValley(GameTestHelper helper) {
        floor(helper);
        for (int i = 0; i <= 10; i++) {
            helper.setBlock(new BlockPos(i, 1, 0), Blocks.STONE);
            helper.setBlock(new BlockPos(0, 1, i), Blocks.STONE);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(WEST);
        RampGameTest.place(helper, player, Blocks.OAK_STAIRS, new BlockPos(1, 1, 5));
        player.setYRot(NORTH);
        RampGameTest.place(helper, player, Blocks.OAK_STAIRS, new BlockPos(2, 1, 1));

        String wrong = square(helper, 1, 1, Direction.WEST, false);
        if (wrong != null) {
            helper.fail(wrong);
            return;
        }
        // North up the valley's east column, over the crossing ramp's foot, onto the wall.
        double y = RampGameTest.drive(helper, new Vec3(4.5, 1, 9.5), new Vec3(0, 0, -0.1), 90);
        if (Math.abs(y - 2) > 0.01) {
            helper.fail("A low-step cart should ride up the valley onto the wall; it ended at y " + y);
            return;
        }
        breaksAsOne(helper, player, 1, 1);
    }

    /**
     * Checks the corner square whose high corner cell is {@code (x0, z0)}: climbing north, with {@code across} the
     * other climb. Returns what is wrong, or null.
     */
    private static String square(GameTestHelper helper, int x0, int z0, Direction across, boolean outer) {
        for (int a = 0; a < L; a++) {
            for (int b = 0; b < L; b++) {
                BlockPos at = new BlockPos(x0 + b, 1, z0 + a);
                BlockState got = helper.getBlockState(at);
                int level = L - (outer ? Math.max(a, b) : Math.min(a, b));
                Direction facing = a == b || (outer ? a > b : a < b) ? Direction.NORTH : across;
                StairsShape shape = a != b ? StairsShape.STRAIGHT : outer ? StairsShape.OUTER_LEFT : StairsShape.INNER_LEFT;
                if (!got.is(RampRegistry.RAMP.get()) || got.getValue(RampBlock.PIECE) != level
                        || got.getValue(RampBlock.FACING) != facing || got.getValue(RampBlock.SHAPE) != shape) {
                    return "Corner cell " + at + " should be level " + level + ", " + facing + ", " + shape + "; got " + got;
                }
            }
        }
        return null;
    }

    /** Breaking one cell takes the whole square and drops one ramp. */
    private static void breaksAsOne(GameTestHelper helper, Player player, int x0, int z0) {
        RampGameTest.clearDrops(helper);
        RampGameTest.breakAs(helper, player, new BlockPos(x0 + 2, 1, z0 + 1));
        for (int a = 0; a < L; a++) {
            for (int b = 0; b < L; b++) {
                if (helper.getBlockState(new BlockPos(x0 + b, 1, z0 + a)).is(RampRegistry.RAMP.get())) {
                    helper.fail("Breaking one corner cell left " + new BlockPos(x0 + b, 1, z0 + a));
                    return;
                }
            }
        }
        int drops = RampGameTest.dropped(helper, Blocks.OAK_STAIRS);
        if (drops != 1) {
            helper.fail("Breaking a corner should drop one oak ramp, dropped " + drops);
            return;
        }
        helper.succeed();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 10; x++) for (int z = 0; z <= 10; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }
}
