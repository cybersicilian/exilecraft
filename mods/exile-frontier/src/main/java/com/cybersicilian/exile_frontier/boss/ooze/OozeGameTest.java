package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.ooze.OozeInside.Face;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Ooze Regent, headless (docs/bosses/02-ooze-regent.md § GameTests): the Drink (at half health it goes under the
 * island, where nothing reaches it, and comes back up in phase two); a seated gel cork shuts its face; the film never
 * covers more than its cap; and a Spray's volley hits a player once, leaving film where it splats. Each test is a batch
 * of its own, its floor's chunks held while it runs ({@link ChunkHold}).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OozeGameTest {
    private OozeGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ooze_drink")
    public static void halfHealthDrinksItUnder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        Vec3 at = Vec3.atBottomCenterOf(floor);
        AABB around = new AABB(at, at).inflate(24.0);
        OozeRegentEntity made = FrontierRegistries.OOZE_REGENT.get().create(level);
        helper.assertTrue(made != null, "no Ooze Regent made");
        made.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        made.setCentre(floor);
        // It stands a block east and south of the template, whose chunk is the only one the runner keeps ticking: on a
        // plot at a chunk's last column or row it never ticked, and the Drink starts in its own AI step (failed in rerun
        // passes 3 and 5, passed in 4, as the grid moved). The chunks round it are held, as standUp holds its floor.
        ChunkHold.around(level, new ChunkPos(floor), 1).untilEnd(helper);
        level.addFreshEntity(made);
        TestEnd.then(helper, () -> level.getEntitiesOfClass(OozeRegentEntity.class, around).forEach(Entity::discard));
        java.util.function.Supplier<OozeRegentEntity> regent = () -> {
            List<OozeRegentEntity> all = level.getEntitiesOfClass(OozeRegentEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Ooze Regent, found " + all.size());
            return all.get(0);
        };
        helper.startSequence()
                .thenExecute(() -> {
                    regent.get().wakeForTest();
                    regent.get().setHealth(regent.get().getMaxHealth() * 0.49F);
                })
                .thenWaitUntil(() -> {
                    OozeRegentEntity r = regent.get();
                    helper.assertTrue(r.drinking(), "half health never started the Drink [it ticked " + r.tickCount
                            + " times, its chunk ticks entities " + level.isPositionEntityTicking(r.blockPosition()) + ", health "
                            + r.getHealth() + " of " + r.getMaxHealth() + ", phase " + r.phase() + ", revealing " + r.revealing()
                            + ", winding up " + r.windingUp() + ", stopped " + r.stopped() + ", beneath " + r.beneath()
                            + ", no AI " + r.isNoAi() + ", at " + r.position() + ", the test stands at "
                            + helper.absolutePos(BlockPos.ZERO) + "]");
                })
                .thenWaitUntil(() -> helper.assertTrue(regent.get().beneath(), "it never went under"))
                .thenExecute(() -> helper.assertTrue(regent.get().isInvulnerableTo(regent.get().damageSources().generic()),
                        "under the island, it can be hurt"))
                .thenWaitUntil(() -> helper.assertFalse(regent.get().drinking(), "it never came back up"))
                .thenExecute(() -> {
                    helper.assertFalse(regent.get().beneath(), "it came up still hidden");
                    helper.assertTrue(regent.get().phase() == 2, "it came up in phase " + regent.get().phase());
                })
                .thenSucceed();
    }

    /** A Regent woken for a test on a stone floor {@code half} blocks out, its arena that floor; cleared at the end. */
    static OozeRegentEntity standUp(GameTestHelper helper, int half) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        ChunkHold hold = ChunkHold.box(level, new ChunkPos(floor.offset(-half, 0, -half)), new ChunkPos(floor.offset(half, 0, half)));
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                level.setBlockAndUpdate(floor.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(floor.offset(x, 0, z), Blocks.AIR.defaultBlockState());
            }
        }
        Vec3 at = Vec3.atBottomCenterOf(floor);
        OozeRegentEntity regent = FrontierRegistries.OOZE_REGENT.get().create(level);
        helper.assertTrue(regent != null, "no Ooze Regent made");
        regent.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        regent.setCentre(floor);
        level.addFreshEntity(regent);
        regent.wakeForTest();
        regent.stillForTest(); // its cycle would spit and pop corks into the test
        AABB around = new AABB(at, at).inflate(half + 8.0);
        TestEnd.then(helper, () -> {
            regent.film().clear(level);
            regent.terrain().restore(level);
            regent.ground().end(level);
            level.getEntitiesOfClass(GelCorkEntity.class, around).forEach(Entity::discard);
            level.getEntitiesOfClass(GelGlobProjectile.class, around).forEach(Entity::discard);
            regent.discard();
            hold.release();
        });
        return regent;
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "ooze_cork")
    public static void aSeatedCorkShutsItsFace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = standUp(helper, 6);
        regent.inside().open(Face.FRONT);
        GelCorkEntity cork = OozeRegistry.GEL_CORK.get().create(level);
        helper.assertTrue(cork != null, "no gel cork made");
        Vec3 face = regent.inside().faceAt(Face.FRONT);
        cork.moveTo(face.x, face.y, face.z, 0.0F, 0.0F);
        cork.bind(regent);
        level.addFreshEntity(cork);
        cork.seatForTest(Face.FRONT);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(regent.corks().corked(Face.FRONT), "a seated cork left its face open");
                    helper.assertTrue(regent.corks().freeFace(face) == null, "another cork was sent to a corked face");
                    cork.kill();
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(regent.corks().corked(Face.FRONT), "a dead cork still shuts its face");
                    helper.assertTrue(regent.corks().freeFace(face) == Face.FRONT, "the freed face is not free");
                    regent.inside().closeAll();
                })
                .thenExecuteAfter(2, () -> helper.assertFalse(regent.corks().corked(Face.FRONT), "a shut face counts as corked"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "ooze_film")
    public static void filmNeverCoversMoreThanItsCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = standUp(helper, 14);
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        int cap = regent.film().cap();
        for (int x = -12; x <= 12; x += 3) {
            for (int z = -12; z <= 12; z += 3) regent.film().puddle(level, Vec3.atBottomCenterOf(floor.offset(x, 0, z)), 3);
        }
        int lying = 0;
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                if (level.getBlockState(floor.offset(x, 0, z)).is(OozeRegistry.GEL_FILM.get())) lying++;
            }
        }
        helper.assertTrue(regent.film().size() <= cap, "film held " + regent.film().size() + " blocks over its cap of " + cap);
        helper.assertTrue(lying == regent.film().size(), lying + " film blocks lie, but it holds " + regent.film().size());
        helper.assertTrue(lying > cap / 2, "the floor took only " + lying + " film blocks of " + cap);
        regent.film().clear(level);
        helper.assertTrue(regent.film().size() == 0, "film stayed after the fight's end");
        helper.assertFalse(level.getBlockState(floor).is(OozeRegistry.GEL_FILM.get()), "a puddle outlived the clear");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "ooze_spray")
    public static void aSprayHitsAPlayerOnceAndLeavesFilm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = standUp(helper, 10);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))).add(6.0, 0.0, 0.0);
        TestPlayer player = TestPlayers.spawn(helper, at, "ooze_spray_target");
        Set<UUID> volley = new HashSet<>();
        Vec3 mouth = regent.position().add(0.0, OozeInside.HIGH + 0.2, 0.0);
        for (int i = 0; i < OozeSpit.FAN; i++) { // every glob of the volley on the one spot: only one may hurt
            GelGlobProjectile.lob(level, regent, mouth, at, OozeSpit.flight(mouth, at), OozeSpit.SPRAY, volley);
        }
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(GelGlobProjectile.class,
                        regent.getBoundingBox().inflate(20.0)).isEmpty(), "globs still in the air"))
                .thenExecute(() -> {
                    long globs = player.hits.stream().filter(h -> h.getDirectEntity() instanceof GelGlobProjectile).count();
                    helper.assertTrue(globs == 1, "one volley struck the player " + globs + " times");
                    helper.assertTrue(level.getBlockState(BlockPos.containing(at)).is(OozeRegistry.GEL_FILM.get()),
                            "no film where the globs splatted");
                })
                .thenSucceed();
    }
}
