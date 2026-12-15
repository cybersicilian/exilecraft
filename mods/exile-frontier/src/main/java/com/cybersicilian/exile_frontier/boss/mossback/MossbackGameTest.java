package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Mossback Engine's verb, headless (docs/bosses/05-mossback-engine.md § GameTests): a burrow into a pier's footing
 * flips it for {@link MossbackBurrow#FLIP} ticks and nothing reaches it while it tunnels; into a wall it comes up dazed
 * and unflipped; a second strike on the same pier breaks it to rubble; its lane tears out the vines it crosses.
 *
 * <p>No player is near, so it starts nothing of its own: each test wakes it and runs one burrow straight ahead.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MossbackGameTest {
    private MossbackGameTest() {
    }

    /** Where the struck column stands ahead of it (+z, the way it faces). */
    private static final int AHEAD = 8;

    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_flip")
    public static void footingFlipsIt(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.STONE_BRICKS.defaultBlockState());
        helper.startSequence()
                .thenExecute(shrine::burrow)
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().buried(), "it never went under"))
                .thenExecute(() -> helper.assertTrue(shrine.engine().isInvulnerableTo(
                        shrine.engine().damageSources().generic()), "under the floor, it can be hurt"))
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().flipped(), "the footing never flipped it"))
                .thenIdle(MossbackBurrow.FLIP + 2)
                .thenExecute(() -> helper.assertFalse(shrine.engine().burrow().flipped(), "it stayed flipped past its time"))
                .thenSucceed();
    }

    /** Dissonant's toppled rolling plate stops the burrow once: it flips on the slab, which cracks (#3100). */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_plate")
    public static void toppledPlateFlipsIt(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.AIR.defaultBlockState());
        MossbackPlate[] plate = new MossbackPlate[1];
        helper.startSequence()
                .thenExecute(() -> plate[0] = MossbackPlate.laidForTest(helper.getLevel(), shrine.engine(),
                        Vec3.atBottomCenterOf(shrine.floor().offset(0, 0, AHEAD - 3))))
                .thenExecute(shrine::burrow)
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().flipped(), "the toppled plate never flipped it"))
                .thenExecute(() -> helper.assertTrue(plate[0].step() == MossbackPlate.Step.CRACKED, "the plate did not crack"))
                .thenExecute(() -> plate[0].discard())
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_wall")
    public static void wallDazesIt(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.DIRT.defaultBlockState());
        helper.startSequence()
                .thenExecute(shrine::burrow)
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().buried(), "it never went under"))
                .thenWaitUntil(() -> helper.assertFalse(shrine.engine().burrow().running(), "it never came up"))
                .thenExecute(() -> {
                    helper.assertFalse(shrine.engine().burrow().flipped(), "a wall flipped it");
                    helper.assertTrue(shrine.engine().windingUp(), "a wall did not daze it");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "mossback_rubble")
    public static void secondStrikeBreaksThePier(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.STONE_BRICKS.defaultBlockState());
        helper.startSequence()
                .thenExecute(shrine::burrow)
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().flipped(), "the first strike never flipped it"))
                .thenWaitUntil(() -> helper.assertFalse(shrine.engine().burrow().running() || shrine.engine().windingUp(),
                        "it is still down"))
                .thenExecute(() -> {
                    helper.assertTrue(shrine.pierStands(), "one strike broke the pier");
                    shrine.home();
                    shrine.burrow();
                })
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().flipped(), "the second strike never flipped it"))
                .thenExecute(() -> helper.assertFalse(shrine.pierStands(), "two strikes left the pier standing"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_plough")
    public static void laneTearsOutVines(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.STONE_BRICKS.defaultBlockState());
        helper.startSequence()
                .thenExecute(() -> {
                    shrine.layLane();
                    shrine.sowLane();
                    helper.assertTrue(shrine.vinesInLane() > 0, "no vine was sown in the lane");
                    shrine.burrow();
                })
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().flipped(), "it never reached the pier"))
                .thenExecute(() -> helper.assertTrue(shrine.vinesInLane() == 0,
                        shrine.vinesInLane() + " vines left in its lane"))
                .thenSucceed();
    }

    /** The test's arena: the Engine on the floor facing +z, a three-high column {@link #AHEAD} blocks in front. */
    /**
     * Its legs are limbs (#3096): two off and it still stands, slowed; the third puts it on its belly
     * ({@link MossbackRig#grounded}), slower still; a reset would grow them back ({@code Limbs.regrow}).
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "mossback_legs")
    public static void threeLegsGroundIt(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenExecute(() -> {
                    MossbackEngineEntity engine = shrine.engine();
                    engine.wakeForTest();
                    helper.assertTrue(MossbackRig.LIMBS.loss("leg_l2") != null, "its legs are not declared limbs");
                    engine.parts().shatter("leg_l2", true);
                    engine.parts().shatter("leg_l3", true);
                    helper.assertFalse(engine.grounded(), "two legs put it on its belly");
                    helper.assertTrue(Math.abs(MossbackRig.LIMBS.slow(engine.parts()) - 2 * MossbackRig.LEG_SLOW) < 1.0E-4F,
                            "two lost legs did not slow it by two shares");
                    engine.parts().shatter("leg_r4", true);
                    helper.assertTrue(engine.grounded(), "three legs gone and it still stands");
                    MossbackRig.LIMBS.regrow(engine, engine.parts());
                    helper.assertFalse(engine.grounded(), "its legs did not grow back");
                })
                .thenSucceed();
    }

    /** Rolled is listed, and it rolls nobody from under the floor (#3096). */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mossback_rolled")
    public static void noRollWhileItBurrows(GameTestHelper helper) {
        Shrine shrine = Shrine.open(helper, Blocks.AIR.defaultBlockState());
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(shrine.engine().finisher().spec() == MossbackFinisher.SPEC, "Rolled is not its finisher");
                    shrine.engine().wakeForTest();
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(shrine.engine().canFinish(), "standing awake, it may not roll"))
                .thenExecute(shrine::burrow)
                .thenWaitUntil(() -> helper.assertTrue(shrine.engine().burrow().buried(), "it never went under"))
                .thenExecute(() -> helper.assertFalse(shrine.engine().canFinish(), "it may roll someone from under the floor"))
                .thenSucceed();
    }

    private record Shrine(GameTestHelper helper, ServerLevel level, AABB around, BlockPos floor, BlockPos pier) {
        static Shrine open(GameTestHelper helper, BlockState column) {
            ServerLevel level = helper.getLevel();
            BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
            Vec3 at = Vec3.atBottomCenterOf(floor);
            AABB around = new AABB(at, at).inflate(32.0);
            ChunkPos centre = new ChunkPos(floor);
            ChunkHold hold = ChunkHold.around(level, centre, 2);
            BlockPos pier = floor.offset(0, 0, AHEAD);
            for (int dx = -1; dx <= 1; dx++) {
                for (int y = 0; y < 3; y++) level.setBlock(pier.offset(dx, y, 0), column, Block.UPDATE_ALL);
            }
            MossbackEngineEntity engine = FrontierRegistries.MOSSBACK_ENGINE.get().create(level);
            helper.assertTrue(engine != null, "no Mossback Engine made");
            engine.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            engine.setCentre(floor);
            level.addFreshEntity(engine);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(MossbackEngineEntity.class, around).forEach(Entity::discard);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int y = -1; y < 3; y++) level.setBlock(pier.offset(dx, y, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                hold.release();
            });
            return new Shrine(helper, level, around, floor, pier);
        }

        MossbackEngineEntity engine() {
            List<MossbackEngineEntity> all = level.getEntitiesOfClass(MossbackEngineEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Mossback Engine, found " + all.size());
            return all.get(0);
        }

        void burrow() {
            MossbackEngineEntity engine = engine();
            engine.wakeForTest();
            engine.burrow().startAhead(level, false);
        }

        /** Back to its start, facing the pier again. */
        void home() {
            Vec3 at = Vec3.atBottomCenterOf(floor);
            engine().moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        }

        boolean pierStands() {
            return level.getBlockState(pier.above()).is(MossbackBurrow.FOOTINGS);
        }

        /**
         * Stone under the lane, at the height the Engine stands. The GameTest world's own ground is a block lower (the
         * Engine itself stands on the test's structure block), so with nothing laid a vine took root a block under the
         * lane the test reads, and none was counted.
         */
        void layLane() {
            List<BlockPos> laid = new java.util.ArrayList<>();
            for (int dx = -2; dx <= 2; dx++) {
                for (int z = 3; z < AHEAD; z++) {
                    BlockPos at = floor.offset(dx, -1, z);
                    if (!level.getBlockState(at).isAir()) continue;
                    level.setBlock(at, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    laid.add(at.immutable());
                }
            }
            TestEnd.then(helper, () -> {
                for (BlockPos at : laid) {
                    level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            });
        }

        void sowLane() {
            for (int z = 4; z < AHEAD - 1; z++) engine().vines().sow(level, floor.offset(0, 0, z));
        }

        int vinesInLane() {
            int n = 0;
            for (int z = 4; z < AHEAD - 1; z++) {
                if (level.getBlockState(floor.offset(0, 0, z)).getBlock() instanceof CogvineBlock) n++;
            }
            return n;
        }

    }
}
