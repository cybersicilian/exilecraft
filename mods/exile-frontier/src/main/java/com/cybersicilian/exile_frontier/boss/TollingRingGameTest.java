package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #9 playtest, headless: the Cracked Tuning Fork calls the Tolling Ring at night under open sky, with a boss bar;
 * its tolls hit a player on the ground and miss one in the air; at half health four bells break off. And its bells'
 * sorties (#2038): one goes out, rests where it lands, takes a blow for the Ring, comes home, and is grounded when
 * the hoop segment it hangs on is cut while it is out.
 *
 * <p>Each test is a batch of its own (#2006): a test that passes discards every entity within a block of its small
 * "empty" structure, and the Ring hovers and orbits far past its own. Each waits for what it needs (night, a toll, a
 * sortie, phase two) rather than counting ticks, since a test's chunks can start ticking entities a few ticks late.
 * Its players, the Ring, its bells and the forced chunks are cleared when it ends, passed or failed
 * ({@link TestEnd}), so a failure can't leave players behind for the next test's party scaling.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TollingRingGameTest {
    private TollingRingGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "tolling_ring")
    public static void forkSummonsRingThatTollsAndSplits(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "ring");
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> {
                    TollingRingEntity ring = arena.summon(arena.grounded);
                    ring.startSeenByPlayer(arena.grounded);
                    // bossBar() is package-private on FrontierBoss, which the Ring reaches through PartedBoss.
                    ServerBossEvent bar = ((FrontierBoss) ring).bossBar();
                    helper.assertTrue(bar.isVisible() && bar.getPlayers().contains(arena.grounded),
                            "the Ring's boss bar is not shown to a player who sees it");
                })
                // A phase-one toll comes every 70 ticks. A bell's sortie may strike too, so count the toll's own hits.
                .thenWaitUntil(() -> helper.assertTrue(tolled(arena.grounded), "a toll did not hit the grounded player"
                        + " (hits " + arena.grounded.hits.size() + ", " + arena.level.getDifficulty() + ", ring "
                        + arena.where() + ", player " + arena.grounded.position() + " ground "
                        + arena.grounded.onGround() + ")"))
                .thenExecute(() -> {
                    helper.assertFalse(tolled(arena.jumping), "a toll hit the airborne player");
                    TollingRingEntity ring = arena.ring();
                    ring.setHealth(ring.getMaxHealth() / 2.0F - 1.0F);
                })
                // The Ring turns to phase two and drops its bells in the same server step.
                .thenWaitUntil(() -> {
                    TollingRingEntity ring = arena.ring();
                    helper.assertTrue(ring.phase() == 2, "the Ring is still in phase " + ring.phase() + " at half health");
                })
                .thenExecute(() -> {
                    // A bell out on a sortie at the Breaking either hunts from where it is or is still the Ring's.
                    int bells = arena.level.getEntitiesOfClass(TollingBellEntity.class, arena.around,
                            TollingBellEntity::ringing).size();
                    helper.assertTrue(bells == 4, "expected four bells at half health, found " + bells);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "tolling_ring_sortie")
    public static void bellsSortieRestAndComeHome(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "sortie");
        arena.grounded.setOnGround(false); // the tolls miss everyone: this test watches the bells
        int[] bell = {-1};
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> arena.summon(arena.grounded))
                // The first sortie follows the first toll.
                .thenWaitUntil(() -> bell[0] = arena.awayBell())
                .thenExecute(() -> helper.assertFalse(hasHitbox(arena.ring(), bell[0]),
                        "a bell out on a sortie kept its hitbox on the hoop"))
                .thenWaitUntil(() -> helper.assertTrue(arena.sortie(bell[0]).resting(), "the bell never came to rest"))
                .thenExecute(() -> {
                    TollingRingEntity ring = arena.ring();
                    float before = ring.getHealth() / ring.getMaxHealth();
                    boolean hit = arena.sortie(bell[0]).hurt(arena.level.damageSources().playerAttack(arena.jumping), 12.0F);
                    helper.assertTrue(hit, "a blow on a resting bell was refused");
                    helper.assertTrue(ring.getHealth() / ring.getMaxHealth() < before,
                            "a blow on a resting bell did not reach the Ring");
                    helper.assertTrue(ring.parts().level(TollingRingEntity.bell(bell[0])) > 0, "its bell did not crack");
                })
                .thenWaitUntil(() -> {
                    TollingRingEntity ring = arena.ring();
                    helper.assertFalse(ring.bellAway(bell[0]), "the bell never came home");
                    helper.assertTrue(hasHitbox(ring, bell[0]), "a bell home has no hitbox on the hoop");
                })
                // The next sortie: cut the hoop segment it hangs from while it is out.
                .thenWaitUntil(() -> bell[0] = arena.awayBell())
                .thenExecute(() -> {
                    TollingRingEntity ring = arena.ring();
                    TollingBellEntity out = arena.sortie(bell[0]);
                    ring.parts().shatter(TollingRingEntity.hoop(bell[0]), false);
                    helper.assertTrue(out.grounded(), "a bell whose hoop segment broke still flies");
                    helper.assertTrue(ring.parts().broken(TollingRingEntity.bell(bell[0])),
                            "a grounded bell still counts as on the Ring");
                    helper.assertFalse(ring.bellAway(bell[0]), "a grounded bell is still out");
                })
                .thenSucceed();
    }

    /** #2592: a player in the fight but past the toll line is caught by the Peal, though in the air. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "tolling_ring_peal")
    public static void pealCatchesThePlayerPastTheLine(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "peal");
        TestPlayer past = TestPlayers.spawn(helper, arena.grounded.position().add(TollingRingLine.FULL + 4.0, 0, 0),
                "peal_past");
        past.setOnGround(false);
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> arena.summon(arena.grounded))
                .thenWaitUntil(() -> helper.assertTrue(tolled(arena.grounded), "no toll landed"))
                .thenExecute(() -> {
                    helper.assertTrue(arena.ring().line().outside(past), "the player 24 blocks out is inside the line");
                    helper.assertTrue(tolled(past), "the Peal missed the airborne player past the line");
                    helper.assertFalse(tolled(arena.jumping), "a toll hit the airborne player inside the line");
                })
                .thenSucceed();
    }

    /** #2592: at 15% the Ring strikes twelve once (ten tolls, two Hushes), then goes back to its bar. */
    @GameTest(template = "empty", timeoutTicks = 1000, batch = "tolling_ring_hour")
    public static void lastHourStrikesTwelveOnce(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "hour");
        int[] before = new int[2];
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> {
                    TollingRingEntity ring = arena.summon(arena.grounded);
                    ring.setHealth(ring.getMaxHealth() * 0.14F);
                })
                .thenWaitUntil(() -> helper.assertTrue(arena.ring().hourState() == TollingRingLastHour.STRIKING,
                        "the Last Hour did not start at 14%"))
                .thenExecute(() -> {
                    before[0] = tolls(arena.grounded);
                    before[1] = tolls(arena.jumping);
                })
                .thenWaitUntil(() -> {
                    arena.heal(); // the strokes would kill them, and the dead are not in the fight
                    helper.assertTrue(arena.ring().hourState() == TollingRingLastHour.STRUCK, "the twelve never ended");
                })
                .thenExecute(() -> {
                    helper.assertTrue(tolls(arena.grounded) - before[0] == 10,
                            "expected ten tolls on the grounded player, found " + (tolls(arena.grounded) - before[0]));
                    helper.assertTrue(tolls(arena.jumping) - before[1] == 2,
                            "expected two Hushes on the airborne player, found " + (tolls(arena.jumping) - before[1]));
                    before[0] = tolls(arena.grounded);
                })
                .thenWaitUntil(() -> {
                    arena.heal();
                    helper.assertTrue(tolls(arena.grounded) > before[0], "no toll after the Last Hour");
                })
                .thenExecute(() -> helper.assertTrue(arena.ring().hourState() == TollingRingLastHour.STRUCK,
                        "the Last Hour ran again"))
                .thenSucceed();
    }

    private static int tolls(TestPlayer player) {
        return (int) player.hits.stream().filter(s -> s.getDirectEntity() instanceof TollingRingEntity).count();
    }

    /** A hit from the Ring itself (its toll), not from one of its bells. */
    private static boolean tolled(TestPlayer player) {
        return player.hits.stream().anyMatch(s -> s.getDirectEntity() instanceof TollingRingEntity);
    }

    private static boolean hasHitbox(TollingRingEntity ring, int bell) {
        return ring.parts().hitboxes().stream().map(BossPartEntity::bone).anyMatch(TollingRingEntity.bell(bell)::equals);
    }

    /**
     * A night arena with two test players, one on the ground and one in the air, its chunks held: a real player keeps
     * the chunks around them ticking, the GameTest only its own, and the Ring orbits out of those.
     */
    private record Arena(GameTestHelper helper, ServerLevel level, TestPlayer grounded, TestPlayer jumping, AABB around) {
        static Arena open(GameTestHelper helper, String name) {
            ServerLevel level = helper.getLevel();
            level.setDayTime(18000L);
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
            TestPlayer grounded = TestPlayers.spawn(helper, at, name + "_grounded");
            TestPlayer jumping = TestPlayers.spawn(helper, at.add(2, 0, 0), name + "_jumping");
            grounded.setOnGround(true);
            jumping.setOnGround(false);
            AABB around = new AABB(at, at).inflate(64.0);
            ChunkPos centre = new ChunkPos(BlockPos.containing(at));
            forceArena(level, centre, true);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(TollingBellEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(TollingRingEntity.class, around).forEach(Entity::discard);
                forceArena(level, centre, false);
            });
            return new Arena(helper, level, grounded, jumping, around);
        }

        void heal() {
            grounded.setHealth(grounded.getMaxHealth());
            jumping.setHealth(jumping.getMaxHealth());
        }

        /** isNight() follows the sky darkness, which the level recomputes on its next tick. */
        void night() {
            helper.assertTrue(level.isNight(), "still day after setDayTime");
        }

        /** {@code by} rings the Cracked Tuning Fork, which calls the Ring over them. */
        TollingRingEntity summon(TestPlayer by) {
            ItemStack fork = new ItemStack(FrontierRegistries.CRACKED_TUNING_FORK.get());
            by.setItemInHand(InteractionHand.MAIN_HAND, fork);
            fork.use(level, by, InteractionHand.MAIN_HAND);
            helper.assertTrue(fork.isEmpty(), "the fork was not used up (night " + level.isNight()
                    + ", sky " + level.canSeeSky(by.blockPosition().above()) + ")");
            return ring();
        }

        /** The one Tolling Ring here; an assertion, so a wait retries it instead of failing on a missing Ring. */
        TollingRingEntity ring() {
            List<TollingRingEntity> rings = level.getEntitiesOfClass(TollingRingEntity.class, around);
            helper.assertTrue(rings.size() == 1, "expected one Tolling Ring, found " + rings.size());
            return rings.get(0);
        }

        String where() {
            List<TollingRingEntity> rings = level.getEntitiesOfClass(TollingRingEntity.class, around);
            return rings.isEmpty() ? "gone" : rings.get(0).position() + " target " + rings.get(0).getTarget();
        }

        /** A bell of the Ring's out on a sortie. */
        int awayBell() {
            TollingRingEntity ring = ring();
            for (int i = 0; i < TollingRingBells.COUNT; i++) {
                if (ring.bellAway(i)) return i;
            }
            helper.assertTrue(false, "no bell has gone out");
            return -1;
        }

        /** The bell out on a sortie from hook {@code bell}. */
        TollingBellEntity sortie(int bell) {
            List<TollingBellEntity> out = level.getEntitiesOfClass(TollingBellEntity.class, around, b -> b.hook() == bell);
            helper.assertTrue(out.size() == 1, "expected bell " + bell + " out once, found " + out.size());
            return out.get(0);
        }

        private static void forceArena(ServerLevel level, ChunkPos centre, boolean forced) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setChunkForced(centre.x + dx, centre.z + dz, forced);
                }
            }
        }
    }
}
