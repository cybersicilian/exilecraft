package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
 * Its players, the Ring, its bells and its chunk hold ({@link ChunkHold}) are cleared when it ends, passed or failed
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

    /**
     * #2165: the crown drop strikes everyone inside its circle, airborne or not (jumping is no counter), and nobody
     * standing outside it.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "tolling_ring_drop")
    public static void dropStrikesOnlyItsCircle(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "drop");
        TestPlayer outside = TestPlayers.spawn(helper,
                arena.grounded.position().add(0, 0, TollingRingDrop.RADIUS + 2.5), "drop_outside");
        outside.setOnGround(true);
        int[] before = new int[3];
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> arena.summon(arena.grounded))
                // Its own toll or move may hold the floor first: open the drop on the grounded player once it is free.
                .thenWaitUntil(() -> {
                    before[0] = crown(arena.grounded);
                    before[1] = crown(arena.jumping);
                    before[2] = crown(outside);
                    helper.assertTrue(arena.ring().combos().open(arena.grounded, TollingRingCombos.Move.DROP),
                            "the Ring would not open a drop");
                })
                .thenWaitUntil(() -> {
                    arena.heal();
                    helper.assertTrue(crown(arena.grounded) > before[0], "the drop never struck the player it marked");
                })
                .thenExecute(() -> {
                    helper.assertTrue(crown(arena.jumping) > before[1], "the drop missed the airborne player in its circle");
                    helper.assertTrue(crown(outside) == before[2], "the drop struck a player outside its circle");
                })
                .thenSucceed();
    }

    /** #2165: the swoop strikes the player it marked, on its lane, and nobody standing off the lane's edge. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "tolling_ring_swoop")
    public static void swoopStrikesOnlyItsLane(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "swoop");
        arena.jumping.discard(); // only the marked player and one off the lane
        TestPlayer marked = TestPlayers.spawn(helper,
                arena.grounded.position().add(TollingRingSwoop.MIN_RANGE + 2.0, 0, 0), "swoop_marked");
        marked.setOnGround(true);
        int[] before = new int[2];
        TestPlayer[] aside = new TestPlayer[1];
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> {
                    arena.summon(arena.grounded);
                    aside[0] = TestPlayers.spawn(helper, marked.position(), "swoop_aside");
                    aside[0].setOnGround(true);
                })
                .thenWaitUntil(() -> {
                    // The lane runs from the Ring's side through the marked player: stand the other one off its edge.
                    TollingRingEntity ring = arena.ring();
                    Vec3 run = new Vec3(marked.getX() - ring.getX(), 0, marked.getZ() - ring.getZ());
                    Vec3 side = run.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : new Vec3(-run.z, 0, run.x).normalize();
                    Vec3 off = marked.position().add(side.scale(TollingRingSwoop.HALF + 2.5));
                    aside[0].moveTo(off.x, off.y, off.z);
                    before[0] = crown(marked);
                    before[1] = crown(aside[0]);
                    helper.assertTrue(ring.combos().open(marked, TollingRingCombos.Move.SWOOP),
                            "the Ring would not open a swoop");
                })
                .thenWaitUntil(() -> {
                    arena.heal();
                    marked.setHealth(marked.getMaxHealth());
                    aside[0].setHealth(aside[0].getMaxHealth());
                    helper.assertTrue(crown(marked) > before[0], "the swoop never struck the player it marked");
                })
                .thenExecute(() -> helper.assertTrue(crown(aside[0]) == before[1],
                        "the swoop struck a player standing off its lane"))
                .thenSucceed();
    }

    /**
     * #2165: when the Ring dies, every loose bell starts its fall at once and is broken within its stagger and fall
     * ({@link TollingBellEntity#FALL_STAGGER} + {@link TollingBellEntity#FALL_MOST} ticks at most). Its health is set
     * to nothing rather than dealt a blow, so the test leaves no kill flag and no starfall crater behind.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "tolling_ring_bells_fall")
    public static void looseBellsBreakWhenItDies(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "fall");
        long[] diedAt = {0L};
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> {
                    TollingRingEntity ring = arena.summon(arena.grounded);
                    ring.setHealth(ring.getMaxHealth() / 2.0F - 1.0F);
                })
                .thenWaitUntil(() -> helper.assertTrue(arena.loose().size() == 4,
                        "expected four loose bells at half health, found " + arena.loose().size()))
                .thenExecute(() -> {
                    arena.heal();
                    arena.ring().setHealth(0.0F);
                    diedAt[0] = arena.level.getGameTime();
                })
                .thenExecuteAfter(2, () -> helper.assertTrue(arena.loose().isEmpty(),
                        "a loose bell still hunts after its Ring died"))
                // A bell shivers up to FALL_STAGGER ticks, then falls up to FALL_MOST more (it has no physics, so it
                // breaks on that clock, not on landing); a few ticks spare for the tick it notices.
                .thenExecuteAfter(TollingBellEntity.FALL_STAGGER + TollingBellEntity.FALL_MOST + 4, () -> {
                    long since = arena.level.getGameTime() - diedAt[0];
                    int left = arena.level.getEntitiesOfClass(TollingBellEntity.class, arena.around).size();
                    helper.assertTrue(left == 0, left + " bells still whole " + since + " ticks after the Ring died");
                })
                .thenSucceed();
    }

    /**
     * #3097, plan 01's test 7: four loose bells at half health, and when the last of them falls the Ring falters for
     * {@link TollingRingResonance#FALTER_TICKS}, its shield down, then rises and goes on.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "tolling_ring_falter")
    public static void lastLooseBellFallingStartsTheFalter(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "falter");
        // The cause was not found by reading (the Falter should start two Ring ticks after the bells are killed), so the
        // failure says what the Ring and each killed bell were on every tick from the kill (2026-12-15).
        List<TollingBellEntity> killed = new ArrayList<>();
        StringBuilder trace = new StringBuilder();
        int[] since = {0};
        helper.onEachTick(() -> {
            if (killed.isEmpty() || since[0] >= 4) return;
            List<TollingRingEntity> rings = arena.level.getEntitiesOfClass(TollingRingEntity.class, arena.around);
            trace.append(" | tick ").append(since[0]++).append(": ");
            if (rings.isEmpty()) {
                trace.append("no Ring");
            } else {
                TollingRingEntity r = rings.get(0);
                trace.append("Ring ticked ").append(r.tickCount).append(", phase ").append(r.phase()).append(", hour ")
                        .append(r.hourState()).append(", stopped ").append(r.stopped()).append(", revealing ")
                        .append(r.revealing()).append(", winding up ").append(r.windingUp()).append(", faltering ")
                        .append(r.faltering()).append(", night ")
                        .append(com.cybersicilian.exile_core.sky.LocalSky.nightAt(arena.level, r.blockPosition()))
                        .append(", target ").append(r.getTarget() == null ? "none" : r.getTarget().getScoreboardName())
                        .append(", ringing bells ").append(arena.loose().size()).append(", killed:");
                for (TollingBellEntity b : killed) {
                    trace.append(' ').append(b.isRemoved() ? "removed" : b.isAlive() ? "alive" : "dying").append('/')
                            .append(b.getHealth()).append(b.ringing() ? "/ringing" : "/still")
                            .append(b.ownedBy(r) ? "" : "/not its own");
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> {
                    TollingRingEntity ring = arena.summon(arena.grounded);
                    ring.setHealth(ring.getMaxHealth() / 2.0F - 1.0F);
                })
                .thenWaitUntil(() -> helper.assertTrue(arena.loose().size() == 4,
                        "expected four loose bells at half health, found " + arena.loose().size()))
                .thenExecute(() -> {
                    helper.assertFalse(arena.ring().faltering(), "it faltered while its bells still rang");
                    arena.heal();
                    List<TollingBellEntity> loose = arena.loose();
                    for (TollingBellEntity b : loose) b.kill();
                    killed.addAll(loose);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(arena.ring().faltering(), "the last loose bell fell and it did not falter" + trace);
                    float before = arena.ring().getHealth();
                    arena.ring().hurt(arena.level.damageSources().generic(), 10.0F);
                    helper.assertTrue(before - arena.ring().getHealth() > 3.0F, "its shield held through the Falter"); // shielded: a fifth
                })
                .thenExecuteAfter(TollingRingResonance.FALTER_TICKS + 2, () -> helper.assertFalse(arena.ring().faltering(),
                        "the Falter outlasted its " + TollingRingResonance.FALTER_TICKS + " ticks"))
                .thenSucceed();
    }

    /**
     * #2165: a loose bell keeps its Ring across a save and reload, even when its chunk loads before the Ring's. The bell
     * is read back first and waits; the Ring follows within the bell's grace ({@link TollingBellEntity#MISSING_TICKS});
     * past that grace the bell still hunts, the Ring's, and the Ring's shield still counts it.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "tolling_ring_bell_reload")
    public static void bellKeepsItsRingAcrossAReload(GameTestHelper helper) {
        Arena arena = Arena.open(helper, "reload");
        CompoundTag[] saved = new CompoundTag[2];
        TollingBellEntity[] bell = new TollingBellEntity[1];
        TollingRingEntity[] ring = new TollingRingEntity[1];
        int early = TollingBellEntity.MISSING_TICKS - 10;
        helper.startSequence()
                .thenWaitUntil(arena::night)
                .thenExecute(() -> {
                    TollingRingEntity first = arena.summon(arena.grounded);
                    first.setHealth(first.getMaxHealth() / 2.0F - 1.0F);
                })
                .thenWaitUntil(() -> helper.assertTrue(arena.loose().size() == 4, "the bells never broke loose"))
                .thenExecute(() -> {
                    arena.heal();
                    TollingRingEntity first = arena.ring();
                    TollingBellEntity one = arena.loose().get(0);
                    saved[0] = new CompoundTag();
                    saved[1] = new CompoundTag();
                    helper.assertTrue(first.save(saved[0]), "the Ring would not save");
                    helper.assertTrue(one.save(saved[1]), "a loose bell would not save");
                    first.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    one.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    // The bell's chunk loads first.
                    bell[0] = (TollingBellEntity) EntityType.create(saved[1], arena.level)
                            .orElseThrow(() -> new AssertionError("the bell would not load"));
                    helper.assertTrue(arena.level.addFreshEntity(bell[0]), "the reloaded bell would not join the level");
                })
                .thenExecuteAfter(early, () -> {
                    arena.heal();
                    helper.assertTrue(bell[0].isAlive() && bell[0].ringing(),
                            "the bell gave up its Ring " + early + " ticks into its grace");
                    ring[0] = (TollingRingEntity) EntityType.create(saved[0], arena.level)
                            .orElseThrow(() -> new AssertionError("the Ring would not load"));
                    helper.assertTrue(arena.level.addFreshEntity(ring[0]), "the reloaded Ring would not join the level");
                })
                .thenExecuteAfter(TollingBellEntity.MISSING_TICKS + 10, () -> {
                    arena.heal();
                    helper.assertTrue(ring[0].phase() == 2, "the reloaded Ring is in phase " + ring[0].phase());
                    helper.assertTrue(bell[0].isAlive() && bell[0].ringing(), "the reloaded bell dropped after its Ring came back");
                    helper.assertTrue(bell[0].ownedBy(ring[0]), "the reloaded bell is not its Ring's");
                    helper.assertTrue(ring[0].sorties().looseRinging(), "the reloaded Ring does not count its loose bells");
                })
                .thenSucceed();
    }

    /** Blows of the crown itself (a drop or a swoop): its own named blows (#1483), not a toll or a bell's strike. */
    private static int crown(TestPlayer player) {
        return (int) player.hits.stream()
                .filter(s -> s.is(BossDamage.key("tolling_ring_drop")) || s.is(BossDamage.key("tolling_ring_swoop"))).count();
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
            ChunkHold hold = ChunkHold.around(level, centre, 2); // its own ticket, never another test's forcing (#2643)
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(TollingBellEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(TollingRingEntity.class, around).forEach(Entity::discard);
                hold.release();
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

        /** Its loose bells, hunting. */
        List<TollingBellEntity> loose() {
            return level.getEntitiesOfClass(TollingBellEntity.class, around, TollingBellEntity::ringing);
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
    }
}
