package com.cybersicilian.exile_frontier.galerider;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Gale-rider's dive (#2702), headless: its own goals are stilled and {@link GaleDive} is driven tick by tick against
 * a survival mock player in the open. In the open, it stalls through its whole tell, then stoops on the marked spot
 * and strikes; under a roof, the same tell ends in a pull-up and nobody is struck.
 *
 * <p>The player is Exile Core's ({@link MockPlayers#join}), not vanilla's mock: that one reads as creative whatever
 * its game mode and, as an unmade character, takes no harm at all, so the stoop "struck nobody". The player stands at
 * (1, 2, 1), a corner of the barrier cage the runner puts round the 1-block template (walls and a roof, two high): the
 * floor replaces its lower course and its upper one is opened, or the rider stoops into a barrier.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GaleRiderGameTest {
    private GaleRiderGameTest() {
    }

    /** The rung's least tell for a mob's heavy blow, in ticks. */
    private static final int LEAST_TELL = 15;
    /** A newly placed player can't be hurt for 60 ticks (ServerPlayer's spawn grace). */
    private static final int SPAWN_GRACE = 61;
    private static final int RADIUS = 8, HIGH = 10;

    @GameTest(template = "empty", timeoutTicks = 300, batch = "gale_rider_open")
    public static void riderTellsThenStoops(GameTestHelper helper) {
        Run run = Run.lay(helper, false);
        float health = run.prey.getHealth();
        int[] told = {0};
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> run.dive.markTell(run.prey))
                .thenWaitUntil(drive(helper, () -> {
                    if (run.dive.phase() == GaleDive.Phase.MARK) told[0]++;
                    run.dive.tick();
                    return run.dive.phase() == GaleDive.Phase.CLIMB || run.dive.phase() == GaleDive.Phase.FLOUNDER;
                }, "it never finished its stoop"))
                .thenExecute(() -> {
                    helper.assertTrue(told[0] >= LEAST_TELL, "its tell lasted " + told[0] + " ticks");
                    helper.assertTrue(run.dive.mark() != null, "it stooped at no mark");
                    helper.assertTrue(run.prey.getHealth() < health, "its stoop struck nobody standing still in the open");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "gale_rider_roof")
    public static void roofTurnsTheDive(GameTestHelper helper) {
        Run run = Run.lay(helper, true);
        float health = run.prey.getHealth();
        helper.startSequence()
                .thenIdle(SPAWN_GRACE)
                .thenExecute(() -> run.dive.markTell(run.prey))
                .thenWaitUntil(drive(helper, () -> {
                    run.dive.tick();
                    return run.dive.phase() != GaleDive.Phase.MARK;
                }, "its tell never ended"))
                .thenExecute(() -> {
                    helper.assertTrue(run.dive.phase() == GaleDive.Phase.CLIMB, "it went on to " + run.dive.phase());
                    helper.assertTrue(run.dive.mark() == null, "it marked someone under a roof");
                    helper.assertTrue(run.prey.getHealth() == health, "someone under a roof was struck");
                })
                .thenSucceed();
    }

    private static Runnable drive(GameTestHelper helper, BooleanSupplier step, String never) {
        return () -> helper.assertTrue(step.getAsBoolean(), never);
    }

    /** Stone ground round the centre (a stone roof over it with {@code roofed}), a rider high over a player on it. */
    private record Run(GaleRiderEntity rider, GaleDive dive, ServerPlayer prey) {
        static Run lay(GameTestHelper helper, boolean roofed) {
            ServerLevel level = helper.getLevel();
            BlockPos centre = helper.absolutePos(new BlockPos(1, 2, 1));
            ChunkHold hold = ChunkHold.around(level, new ChunkPos(centre), 1);
            fill(level, centre, -1, Blocks.STONE);
            Arena.open(helper, new BlockPos(-1, 2, -1), new BlockPos(1, 2, 1));
            if (roofed) fill(level, centre, 3, Blocks.STONE);
            Vec3 at = Vec3.atBottomCenterOf(centre);
            GaleRiderEntity rider = GaleRiders.GALE_RIDER.get().create(level);
            helper.assertTrue(rider != null, "no gale rider made");
            rider.moveTo(at.x + 3.0, at.y + HIGH, at.z, 0.0F, 0.0F);
            level.addFreshEntity(rider);
            rider.quietForTest();
            ServerPlayer prey = MockPlayers.join(helper, roofed ? "gale_rider_roofed" : "gale_rider_open");
            prey.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            rider.setTarget(prey);
            AABB around = new AABB(at, at).inflate(32.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(GaleRiderEntity.class, around).forEach(Entity::discard);
                MockPlayers.leave(prey);
                fill(level, centre, -1, Blocks.AIR);
                fill(level, centre, 3, Blocks.AIR);
                hold.release();
            });
            return new Run(rider, rider.dive(), prey);
        }

        private static void fill(ServerLevel level, BlockPos centre, int dy, Block block) {
            for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, dy, -RADIUS), centre.offset(RADIUS, dy, RADIUS))) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
