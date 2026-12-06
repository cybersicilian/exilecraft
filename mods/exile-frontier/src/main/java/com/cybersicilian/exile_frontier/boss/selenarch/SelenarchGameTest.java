package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Heft;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Selenarch's lever, headless (docs/bosses/26-selenarch.md § Build plan, GameTests): braced, a push moves it a
 * fifth; in the skid's light window, all of it, through a bare impulse and through a blow's knockback alike ({@link Heft});
 * a fall of {@link SelenarchFall#DROP} blocks or more breaks exactly one plate; and the Return's landing is marked
 * {@link SelenarchFall#RETURN_TELL} ticks ahead.
 *
 * <p>Each test is a batch of its own and waits for what it needs (the ram on its feet, the fall landed). The ram and the
 * forced chunks are cleared when it ends ({@link TestEnd}). No player is near, so it starts no blow of its own.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SelenarchGameTest {
    private SelenarchGameTest() {
    }

    /** How near a measured push must come to its expected share. */
    private static final double EPSILON = 0.02;

    @GameTest(template = "empty", timeoutTicks = 200, batch = "selenarch_braced")
    public static void bracedPushMovesAFifth(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    SelenarchEntity ram = shelf.ram();
                    helper.assertFalse(ram.heft().light(), "standing still, it is light");
                    shelf.assertPush(Heft.BRACED, "braced");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "selenarch_skid")
    public static void skidPushMovesFully(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    SelenarchEntity ram = shelf.ram();
                    ram.heft().skid(false);
                    helper.assertTrue(ram.heft().light(), "in the skid's window, it is braced");
                    shelf.assertPush(Heft.LIGHT, "skidding");
                })
                .thenIdle(Heft.SKID + 2)
                .thenExecute(() -> helper.assertFalse(shelf.ram().heft().light() && shelf.ram().onGround(),
                        "the skid's window outlasted " + Heft.SKID + " ticks"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "selenarch_fall")
    public static void longFallBreaksOnePlate(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, SelenarchFall.DROP + 4.0);
        float[] before = new float[1];
        helper.startSequence()
                .thenExecute(() -> before[0] = shelf.ram().getHealth())
                .thenWaitUntil(() -> {
                    SelenarchEntity ram = shelf.ram();
                    helper.assertTrue(ram.onGround() && ram.platesBroken() > 0, "it has not come down broken yet");
                })
                .thenIdle(10) // nothing more breaks after the landing
                .thenExecute(() -> {
                    SelenarchEntity ram = shelf.ram();
                    helper.assertTrue(ram.platesBroken() == 1, "the fall broke " + ram.platesBroken() + " plates, not one");
                    helper.assertTrue(ram.getHealth() < before[0], "the fall cost it nothing");
                    helper.assertTrue(ram.fall().down(), "after its fall it is not down");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "selenarch_return")
    public static void returnIsMarkedSixtyTicksAhead(GameTestHelper helper) {
        Shelf shelf = Shelf.open(helper, 0.0);
        helper.startSequence()
                .thenWaitUntil(shelf::standing)
                .thenExecute(() -> {
                    SelenarchEntity ram = shelf.ram();
                    long now = shelf.level().getGameTime();
                    ram.fall().beginReturn(shelf.level(), true);
                    helper.assertTrue(ram.fall().returnMark() != null, "the Return's landing is not marked");
                    long ahead = ram.fall().returnLandsAt() - now;
                    helper.assertTrue(ahead == SelenarchFall.RETURN_TELL,
                            "the Return is marked " + ahead + " ticks ahead, not " + SelenarchFall.RETURN_TELL);
                })
                .thenSucceed();
    }

    private record Shelf(GameTestHelper helper, ServerLevel level, AABB around) {
        /** A ram {@code above} blocks over the test's floor, its Shelf's centre on the floor under it. */
        static Shelf open(GameTestHelper helper, double above) {
            ServerLevel level = helper.getLevel();
            BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
            Vec3 at = Vec3.atBottomCenterOf(floor);
            AABB around = new AABB(at, at).inflate(48.0);
            ChunkPos centre = new ChunkPos(floor);
            force(level, centre, true);
            SelenarchEntity ram = FrontierRegistries.SELENARCH.get().create(level);
            helper.assertTrue(ram != null, "no Selenarch made");
            ram.moveTo(at.x, at.y + above, at.z, 0.0F, 0.0F);
            ram.setCentre(floor);
            level.addFreshEntity(ram);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(SelenarchEntity.class, around).forEach(Entity::discard);
                force(level, centre, false);
            });
            return new Shelf(helper, level, around);
        }

        /** The one ram here; an assertion, so a wait retries it. */
        SelenarchEntity ram() {
            List<SelenarchEntity> all = level.getEntitiesOfClass(SelenarchEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Selenarch, found " + all.size());
            return all.get(0);
        }

        void standing() {
            helper.assertTrue(ram().onGround(), "the ram is not on its feet yet");
        }

        /** A bare impulse and a blow's knockback, each of 1, move it by {@code share}. */
        void assertPush(float share, String how) {
            SelenarchEntity ram = ram();
            ram.setDeltaMovement(Vec3.ZERO);
            ram.push(1.0, 0.0, 0.0);
            double impulse = ram.getDeltaMovement().x;
            helper.assertTrue(Math.abs(impulse - share) < EPSILON, how + ", a push of 1 moved it " + impulse + ", not " + share);
            ram.setDeltaMovement(Vec3.ZERO);
            ram.knockback(1.0, -1.0, 0.0); // knockback throws away from (x, z): toward +x
            double knocked = ram.getDeltaMovement().x;
            helper.assertTrue(Math.abs(knocked - share) < EPSILON,
                    how + ", a knockback of 1 moved it " + knocked + ", not " + share);
            ram.setDeltaMovement(Vec3.ZERO);
        }

        private static void force(ServerLevel level, ChunkPos centre, boolean forced) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) level.setChunkForced(centre.x + dx, centre.z + dz, forced);
            }
        }
    }
}
