package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.AttackDirector;
import com.cybersicilian.exile_frontier.boss.Hold;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity.Mode;
import com.cybersicilian.exile_frontier.boss.kaplan.SpanBays.Bay;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Kaplan's floor, headless (docs/bosses/23-kaplan.md, Build plan, GameTests): a Span of five oak bays is laid on the
 * test's flat ground and he kneels on its King's Bay, held still (no strides, no blows) so each rule is seen alone. A bay
 * falls {@link SpanBays#CREAK} ticks after its last key; one foot's bay brings him low and both feet's make a Fall;
 * weapons stop at his line; a Fall at the line ends the phase and one above it costs {@link KaplanEntity#FALL_COST} and
 * stops at the line; the Climb re-lays every gap but the one he fell through; and a fall that would leave fewer than
 * two bays re-lays the oldest gap. Slices 2 and 3 add the trespasser, the hoist, the Summons' three lenses and its
 * answer, the actors' tell and landing caps, the Bailey's hearts, the leash reset of the Span, cages and clamps, the
 * Last Fall, the char rule, the pegs, the shared Hold and the spouts' reach; and Dissonant's Kiln.
 *
 * <p>Each test is a batch of its own (a Span is 31 by 67 blocks) and waits for what it needs rather than counting
 * ticks where it can. He, his keys, the player, the laid timber and the held chunks ({@link ChunkHold}) are cleared when it ends.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KaplanGameTest {
    private KaplanGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "kaplan_creak")
    public static void aBayFallsAfterItsLastKey(GameTestHelper helper) {
        Span span = Span.open(helper, "creak");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertFalse(span.him.revealing(), "he is still revealing"))
                .thenWaitUntil(() -> helper.assertTrue(span.keys(0).size() == KaplanArena.KEYS,
                        "bay 0 has " + span.keys(0).size() + " keys"))
                .thenExecute(() -> {
                    List<SpanKey> keys = span.keys(0);
                    keys.get(0).hurt(span.blow(), keys.get(0).health(span.him) * 0.5F);
                    helper.assertTrue(keys.get(0).crack() > 0 && !keys.get(0).isRemoved(),
                            "half a key's health: crack " + keys.get(0).crack());
                    for (SpanKey k : keys) k.hurt(span.blow(), k.health(span.him));
                    helper.assertTrue(span.bays().state(0) == Bay.CREAKING, "bay 0 is " + span.bays().state(0));
                    helper.assertTrue(span.deck(0), "bay 0's deck went before its creak");
                })
                .thenIdle(SpanBays.CREAK + 2)
                .thenExecute(() -> {
                    helper.assertTrue(span.bays().state(0) == Bay.FALLEN, "bay 0 is " + span.bays().state(0));
                    helper.assertFalse(span.deck(0), "bay 0's deck is still there");
                    helper.assertTrue(span.him.mode() == Mode.STAND, "he stood off bay 0 but is " + span.him.mode());
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_low")
    public static void oneFootsBayBringsHimLow(GameTestHelper helper) {
        Span span = Span.open(helper, "low");
        float[] taken = new float[2];
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertFalse(span.him.revealing(), "he is still revealing"))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    him.stride().set(span.arena, 1, 2);
                    float before = him.getHealth();
                    span.bays().fall(span.level, 1);
                    helper.assertTrue(him.mode() == Mode.LOW, "one foot's bay fell and he is " + him.mode());
                    span.near(before - him.getHealth(), him.getMaxHealth() * KaplanEntity.LOW_COST, "brought low cost");
                    taken[0] = span.strike();
                })
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanStride stride = span.him.stride();
                    helper.assertTrue(stride.left() == 2 && stride.right() == 2,
                            "hauled out onto bay 2, but stands on " + stride.left() + " and " + stride.right());
                    taken[1] = span.strike();
                    span.near(taken[0] / Math.max(0.01F, taken[1]), KaplanEntity.LOW_TAKEN, "brought low, blows x");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 500, batch = "kaplan_fall")
    public static void bothFeetsBayIsAFall(GameTestHelper helper) {
        Span span = Span.open(helper, "fall");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertFalse(span.him.revealing(), "he is still revealing"))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    him.stride().set(span.arena, 2, 2);
                    float before = him.getHealth();
                    span.bays().fall(span.level, 2);
                    helper.assertTrue(him.mode() == Mode.FALLEN, "both feet's bay fell and he is " + him.mode());
                    span.near(before - him.getHealth(), him.getMaxHealth() * KaplanEntity.FALL_COST, "a Fall's cost");
                    helper.assertTrue(him.phase() == 1, "a Fall above the line ended phase 1");
                })
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanStride stride = span.him.stride();
                    helper.assertTrue(span.bays().state(2) == Bay.FALLEN, "the bay he fell through was re-laid");
                    helper.assertTrue(span.bays().standing(stride.left()) && span.bays().standing(stride.right()),
                            "he climbed back onto bays " + stride.left() + " and " + stride.right());
                    helper.assertTrue(span.him.phase() == 1, "he climbed into phase " + span.him.phase());
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "kaplan_line")
    public static void weaponsStopAtTheLine(GameTestHelper helper) {
        Span span = Span.open(helper, "line");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertFalse(span.him.revealing(), "he is still revealing"))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    span.hit(him.getMaxHealth());
                    span.near(him.getHealth(), him.line(), "a killing blow left him");
                    helper.assertTrue(him.unbowed(), "at his line he is not Unbowed");
                    float at = him.getHealth();
                    span.hit(100.0F);
                    helper.assertTrue(him.getHealth() == at, "an Unbowed hit took " + (at - him.getHealth()));
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 500, batch = "kaplan_phase")
    public static void aFallAtTheLineEndsThePhase(GameTestHelper helper) {
        Span span = Span.open(helper, "phase");
        float[] line = new float[1];
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertFalse(span.him.revealing(), "he is still revealing"))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    span.bays().fall(span.level, 0);
                    him.stride().set(span.arena, 3, 3);
                    span.hit(him.getMaxHealth());
                    line[0] = him.getHealth();
                    span.bays().fall(span.level, 3);
                    helper.assertTrue(him.phase() == 2, "a Fall at the line left him in phase " + him.phase());
                    helper.assertTrue(him.getHealth() == line[0], "a Fall at the line cost him health");
                    helper.assertFalse(him.unbowed(), "a new phase opened Unbowed");
                })
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    helper.assertTrue(span.bays().state(0) == Bay.STANDING, "the Climb left bay 0 " + span.bays().state(0));
                    helper.assertTrue(span.deck(0), "the Climb re-laid bay 0 but its deck isn't there");
                    helper.assertTrue(span.keys(0).size() == KaplanArena.KEYS, "re-laid bay 0 has "
                            + span.keys(0).size() + " keys");
                    helper.assertTrue(span.bays().state(3) == Bay.FALLEN, "the bay he fell through was re-laid");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "kaplan_stuck")
    public static void neverFewerThanTwoBays(GameTestHelper helper) {
        Span span = Span.open(helper, "stuck");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertFalse(span.him.revealing(), "he is still revealing"))
                .thenExecute(() -> {
                    for (int b = 0; b < 3; b++) span.bays().fall(span.level, b);
                    helper.assertTrue(span.bays().state(0) == Bay.FALLEN, "with two bays standing, bay 0 is "
                            + span.bays().state(0));
                    span.bays().fall(span.level, 3);
                    helper.assertTrue(span.bays().state(0) == Bay.RELAYING,
                            "one bay left, and the oldest gap is " + span.bays().state(0));
                    helper.assertTrue(span.bays().count() >= SpanBays.LEAST, "fewer than two bays to stand on");
                })
                .thenIdle(SpanBays.RELAY + 2)
                .thenExecute(() -> {
                    helper.assertTrue(span.bays().state(0) == Bay.STANDING, "bay 0 is " + span.bays().state(0));
                    helper.assertTrue(span.deck(0), "bay 0 was re-laid but its deck isn't there");
                })
                .thenSucceed();
    }

    /** A Span laid on the test's ground, him kneeling on its King's Bay, and a player beside it on the floor. */
    // ---- slice 2 (#1942): the trespasser, the hoist, the Summons, the Hand's shapes. Written unbuilt, never run. ----

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_trespasser")
    public static void aTrespasserOnTheDaisTurnsHim(GameTestHelper helper) {
        Span span = Span.open(helper, "trespasser");
        TestPlayer[] onDais = new TestPlayer[1];
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    helper.assertTrue(span.him.trespasser(span.level) == null, "nobody is on the dais yet");
                    Vec3 throne = span.arena.throne();
                    onDais[0] = TestPlayers.spawn(helper, new Vec3(throne.x, span.arena.walkY() + 1.0, throne.z + 6.0), "trespasser_dais");
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    helper.assertTrue(span.him.trespasser(span.level) == onDais[0], "the player on the dais is no trespasser");
                    helper.assertTrue(span.him.getTarget() == onDais[0], "he did not turn on the trespasser");
                    TestPlayers.remove(onDais[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 500, batch = "kaplan_hoist")
    public static void theHoistReturnsAFallenPlayer(GameTestHelper helper) {
        Span span = Span.open(helper, "hoist");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    span.player.hits.clear();
                    span.player.teleportTo(span.arena.x() + 20.0, span.arena.walkY() - AshHoist.HOOK_UNDER - 2.0, span.arena.bayZ(2));
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(span.him.hoist().hauling(span.player), "the hoist never hooked them"))
                .thenIdle(AshHoist.HAUL + 3)
                .thenExecute(() -> {
                    Vec3 landing = span.arena.landing();
                    helper.assertTrue(span.player.position().distanceTo(landing) < 3.0, "set down " + span.player.position() + ", not on the landing");
                    helper.assertFalse(span.him.hoist().hauling(span.player), "the hoist still has them");
                    helper.assertTrue(span.player.hits.size() == 1, "the haul cost " + span.player.hits.size() + " blows, not one");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_summons")
    public static void theSummonsBreaksOnATrespasserAndElseRelaysTheSpan(GameTestHelper helper) {
        Span span = Span.open(helper, "summons");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanSummons summons = span.him.summons();
                    helper.assertFalse(summons.tick(span.level, false, false), "he called before his last phase");
                    span.him.enterPhase(KaplanSummons.FROM_PHASE);
                    for (int t = 0; t < KaplanSummons.EVERY && !summons.calling(); t++) summons.tick(span.level, false, false);
                    helper.assertTrue(summons.calling(), "ninety seconds on, he never called");
                    for (int t = 0; t < KaplanSummons.KNEEL / 2; t++) summons.tick(span.level, false, false);
                    helper.assertTrue(summons.bands() == KaplanSummons.BANDS / 2, "half the call lit " + summons.bands() + " bands");
                    helper.assertFalse(summons.tick(span.level, true, false), "a trespasser did not break the call");
                    helper.assertFalse(summons.calling(), "he still calls with a trespasser on the dais");
                    // Unbroken, the keep answers: a fallen bay is re-laid.
                    span.bays().fall(span.level, 0);
                    helper.assertFalse(span.bays().standing(0), "bay 0 did not fall");
                    for (int t = 0; t < KaplanSummons.EVERY && !summons.calling(); t++) summons.tick(span.level, false, false);
                    for (int t = 0; t < KaplanSummons.KNEEL + KaplanSummons.ANSWER + 1 && summons.calling(); t++) {
                        summons.tick(span.level, false, false);
                    }
                    helper.assertFalse(summons.calling(), "the call never ended");
                    helper.assertTrue(span.bays().standing(0), "the keep's answer did not re-lay bay 0");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "kaplan_hand")
    public static void theHandsShadowsLandWhereTheyAreDrawn(GameTestHelper helper) {
        Vec3 feet = new Vec3(0.0, 64.0, 0.0), out = new Vec3(0.0, 0.0, 1.0), side = new Vec3(-1.0, 0.0, 0.0);
        helper.assertTrue(KaplanHand.raked(new Vec3(1.5, 64.0, 12.0), feet, out, side), "on a finger's line and not raked");
        helper.assertFalse(KaplanHand.raked(new Vec3(0.0, 64.0, 12.0), feet, out, side), "between the fingers and raked");
        helper.assertFalse(KaplanHand.raked(new Vec3(1.5, 64.0, 30.0), feet, out, side), "past the fingers' reach and raked");
        helper.assertTrue(KaplanHand.fanned(new Vec3(2.0, 64.0, 12.0), feet, out), "in the cone and not burned");
        helper.assertFalse(KaplanHand.fanned(new Vec3(0.0, 64.0, 3.0), feet, out), "under him and burned");
        helper.assertFalse(KaplanHand.fanned(new Vec3(12.0, 64.0, 6.0), feet, out), "outside the cone and burned");
        helper.succeed();
    }

    // ---- slice 3 (#1942): the actors' caps, the Bailey, the reset, the Summons' other lenses, the Last Fall, the char
    // rule, the pegs, the hold and the spouts. Written unbuilt, never run. ----

    @GameTest(template = "empty", timeoutTicks = 100, batch = "kaplan_actors")
    public static void oneTellAnActorAndTwoLandingsAPlayerInThirtyTicks(GameTestHelper helper) {
        AttackDirector director = new AttackDirector();
        UUID player = UUID.randomUUID(), other = UUID.randomUUID();
        long now = 1000L;
        helper.assertTrue(director.admit(KaplanActors.AXE, player, now, 30), "the Axe's first tell was refused");
        helper.assertFalse(director.admit(KaplanActors.AXE, other, now + 1, 60), "the Axe showed two tells at once");
        helper.assertTrue(director.inFlight(KaplanActors.AXE, now + 1), "the Axe's tell is not in flight");
        helper.assertTrue(director.admit(KaplanActors.HAND, player, now, 45), "the Hand could not tell beside the Axe");
        helper.assertFalse(director.admit(KaplanActors.CLAMP, player, now, 55), "a third landing on one player inside 30 ticks");
        helper.assertTrue(director.landings(player, now + 30, now + 60) == AttackDirector.LANDINGS,
                "landings on the player in 30 ticks: " + director.landings(player, now + 30, now + 60));
        helper.assertTrue(director.admit(KaplanActors.CLAMP, player, now, 62), "a landing 32 ticks after the first was refused");
        helper.assertTrue(director.admit(KaplanActors.ARENA, null, now, 31), "the floor's own tell counted against a player");
        helper.assertTrue(director.admit(KaplanActors.AXE, other, now + 30, 40), "the Axe's slot was not free once its blow landed");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_bailey")
    public static void aBrokenBaileyHeartSendsNoMoreStokers(GameTestHelper helper) {
        Span span = Span.open(helper, "bailey");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanAdds adds = span.him.actors().adds;
                    CollierEntity stoker = adds.sendStoker(span.level, 0);
                    helper.assertTrue(stoker != null && stoker.job() == CollierEntity.Job.STOKER, "a burning clamp sent no stoker");
                    helper.assertFalse(span.him.smoke.flared(span.him), "he is Flared before any stoker reached him");
                    adds.stoked(span.level, stoker);
                    helper.assertTrue(span.him.smoke.flared(span.him), "a stoker reached his feet and he is not Flared");
                    helper.assertTrue(stoker.isRemoved(), "the stoker was not tipped into the clamp");
                    adds.heartBroken(span.level, 0);
                    helper.assertFalse(adds.burning(0), "clamp 0 still burns with its heart broken");
                    helper.assertTrue(adds.sendStoker(span.level, 0) == null, "a clamp with a broken heart sent a stoker");
                    CollierEntity next = adds.sendStoker(span.level, 1);
                    helper.assertTrue(next != null, "clamp 1, its heart whole, sent no stoker");
                    next.discard();
                    helper.assertTrue(KaplanAdds.cap(1) == 2 && KaplanAdds.cap(4) == 4 && KaplanAdds.cap(12) == 8, "the colliers' cap");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_reset")
    public static void aLeashResetRestoresTheSpanTheCagesAndTheClamps(GameTestHelper helper) {
        Span span = Span.open(helper, "reset");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanActors actors = span.him.actors();
                    span.bays().fall(span.level, 0);
                    helper.assertFalse(span.deck(0), "bay 0 did not fall");
                    actors.cages.snap(span.level, 0);
                    helper.assertTrue(actors.cages.left() == KaplanArena.CAGES - 1, "cages left: " + actors.cages.left());
                    helper.assertTrue(span.level.getBlockState(span.arena.cage(0)).isAir(), "the snapped cage still hangs");
                    actors.adds.heartBroken(span.level, 2);
                    actors.embers.coals(span.level, span.arena.onBay(2, 0.0, 0.0), 4.0, 100);
                    span.him.reset(span.level);
                    helper.assertTrue(span.him.mode() == Mode.KNEEL, "after the reset he is " + span.him.mode());
                    helper.assertTrue(span.bays().state(0) == Bay.STANDING && span.deck(0), "the reset left bay 0 "
                            + span.bays().state(0));
                    helper.assertTrue(actors.cages.left() == KaplanArena.CAGES, "the reset left " + actors.cages.left() + " cages");
                    helper.assertTrue(span.level.getBlockState(span.arena.cage(0)).is(Blocks.NETHERRACK), "cage 0 was not hung again");
                    helper.assertTrue(actors.adds.burning(2), "the reset did not light clamp 2 again");
                    helper.assertTrue(actors.embers.size() == 0, "coals still burn after the reset");
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(span.keys(0).size() == KaplanArena.KEYS, "reset bay 0 has "
                        + span.keys(0).size() + " keys"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "kaplan_summons_lenses")
    public static void theSummonsBreaksWhenHeIsBroughtLowAndOnBlowsToHisHead(GameTestHelper helper) {
        Span span = Span.open(helper, "lenses");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanSummons summons = span.him.summons();
                    span.him.enterPhase(KaplanSummons.FROM_PHASE);
                    for (int t = 0; t < KaplanSummons.EVERY && !summons.calling(); t++) summons.tick(span.level, false, false);
                    helper.assertTrue(summons.calling(), "he never called");
                    span.him.stride().set(span.arena, 1, 2);
                    span.bays().fall(span.level, 1);
                    helper.assertTrue(span.him.mode() == Mode.LOW, "one foot's bay fell and he is " + span.him.mode());
                    helper.assertFalse(summons.calling(), "brought low, he still calls");
                })
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    KaplanSummons summons = him.summons();
                    for (int t = 0; t < KaplanSummons.EVERY && !summons.calling(); t++) summons.tick(span.level, false, false);
                    helper.assertTrue(summons.calling(), "he never called again");
                    float half = him.getMaxHealth() * KaplanSummons.HEAD * 0.55F;
                    // A blow from the deck is not one to his head, however hard.
                    helper.assertFalse(summons.struck(span.level, span.blow(), half * 4.0F), "a blow at his feet broke the call");
                    span.player.moveTo(him.getX(), him.getY() + KaplanEntity.HEIGHT * 0.8, him.getZ() + 6.0, 0.0F, 0.0F);
                    helper.assertFalse(summons.struck(span.level, span.blow(), half), "half of 6% to his head broke the call");
                    helper.assertTrue(summons.struck(span.level, span.blow(), half), "6% to his head did not break the call");
                    helper.assertFalse(summons.calling(), "he still calls after 6% to his head");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_last_fall")
    public static void atTheLastLineTheKingsBayHangsHimAndBrokenGripsLetHimGo(GameTestHelper helper) {
        Span span = Span.open(helper, "last");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    him.enterPhase(KaplanEntity.PHASES);
                    span.hit(him.getMaxHealth());
                    helper.assertTrue(him.unbowed() && him.isAlive(), "weapons took him past his last line");
                    // Dropped anywhere but the King's Bay at his last line, he only goes down to climb back.
                    him.stride().set(span.arena, 1, 1);
                    span.bays().fall(span.level, 1);
                    helper.assertTrue(him.mode() == Mode.FALLEN && him.isAlive(), "bay 1 fell under him and he is " + him.mode());
                })
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanEntity him = span.him;
                    him.stride().kneel(span.arena);
                    span.bays().fall(span.level, KaplanArena.KINGS_BAY);
                    helper.assertTrue(him.mode() == Mode.HANG, "the King's Bay fell under him and he is " + him.mode());
                    helper.assertFalse(him.last().gripGone(), "he hangs with no grip to break");
                    helper.assertFalse(him.parts().broken(KaplanLastFall.GRIP_LEFT), "his left hand is no part while he hangs");
                    him.parts().shatter(KaplanLastFall.GRIP_LEFT, false);
                    him.parts().shatter(KaplanLastFall.GRIP_RIGHT, false);
                    helper.assertFalse(him.last().gripGone(), "both hands broken, and a whole beard did not hold him on");
                    him.parts().shatter(KaplanLastFall.BEARD, false);
                    helper.assertTrue(him.last().gripGone(), "hands and beard broken, and he still has a grip");
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertFalse(span.him.isAlive(), "his grip is gone and he has not let go"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_char")
    public static void aBlockPlacedOnTheSpanCharsAndCrumbles(GameTestHelper helper) {
        Span span = Span.open(helper, "char");
        BlockPos[] placed = new BlockPos[1];
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenExecute(() -> {
                    KaplanArena arena = span.arena;
                    BlockPos onSpan = BlockPos.containing(arena.onBay(2, 4.0, 0.0));
                    BlockPos onLanding = BlockPos.containing(arena.landing());
                    BlockPos onDais = BlockPos.containing(arena.throne().x, arena.walkY(), arena.throne().z + 8.0);
                    helper.assertTrue(arena.chars(onSpan), "a block on the Span does not char");
                    helper.assertTrue(arena.chars(onDais), "a block on the dais does not char");
                    helper.assertFalse(arena.chars(onLanding), "a block on the landing chars");
                    span.level.setBlock(onSpan, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    span.him.actors().placed(span.level, onSpan);
                    placed[0] = onSpan;
                })
                .thenIdle(KaplanActors.CHAR / 2)
                .thenExecute(() -> helper.assertTrue(span.level.getBlockState(placed[0]).is(Blocks.COBBLESTONE),
                        "the placed block went before its time"))
                .thenIdle(KaplanActors.CHAR / 2 + 3)
                .thenExecute(() -> helper.assertTrue(span.level.getBlockState(placed[0]).isAir(), "the placed block never crumbled"))
                .thenSucceed();
    }

    /**
     * Dissonant's Kiln (#1942, Ian 2026-12-13): his footfall in the last phase sets a bay alight with real fire, the
     * fire holds (the fight floor is fireproof, so the oak under it stays), the bay loses a key every {@link
     * KaplanKiln#EVERY} ticks, and beating every fire out stops it.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "kaplan_kiln")
    public static void theKilnBurnsABaysKeysUntilItsFiresAreBeatenOut(GameTestHelper helper) {
        Span span = Span.open(helper, "kiln");
        net.minecraft.server.MinecraftServer server = span.level.getServer();
        com.cybersicilian.exile_frontier.boss.Resonance.Mode was = com.cybersicilian.exile_frontier.boss.Resonance.mode(server);
        TestEnd.then(helper, () -> com.cybersicilian.exile_frontier.boss.Resonance.set(server, was));
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenWaitUntil(() -> helper.assertTrue(span.keys(1).size() == KaplanArena.KEYS,
                        "bay 1 has " + span.keys(1).size() + " keys"))
                .thenExecute(() -> {
                    KaplanKiln kiln = span.him.actors().kiln;
                    kiln.footfall(span.level, 1);
                    helper.assertFalse(kiln.burning(1), "a footfall in phase 1 set the bay alight");
                    span.him.enterPhase(KaplanKiln.FROM_PHASE);
                    if (!com.cybersicilian.exile_frontier.boss.Resonance.dissonant(server)) {
                        kiln.footfall(span.level, 1);
                        helper.assertFalse(kiln.burning(1), "the Kiln burns in Standard");
                        helper.assertTrue(com.cybersicilian.exile_frontier.boss.Resonance.set(server,
                                com.cybersicilian.exile_frontier.boss.Resonance.Mode.DISSONANT), "Dissonant could not be set");
                    }
                    kiln.footfall(span.level, 1);
                    span.him.enterPhase(1); // the peggers stay home: only the fire takes keys here
                    helper.assertTrue(kiln.fires(1).size() == KaplanKiln.CELLS.length, "bay 1 has " + kiln.fires(1).size() + " fires");
                    for (BlockPos p : kiln.fires(1)) {
                        helper.assertTrue(span.level.getBlockState(p).is(Blocks.FIRE), "no fire at " + p + ": "
                                + span.cells(kiln.fires(1)));
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(KaplanKiln.fireproof(span.level,
                        span.him.actors().kiln.fires(1).iterator().next()), "the fight floor is not fireproof"))
                .thenIdle(KaplanKiln.EVERY + 2)
                .thenExecute(() -> {
                    KaplanKiln kiln = span.him.actors().kiln;
                    helper.assertFalse(kiln.dark(), "no fire asked the hook: FireBlockMixin is not applied");
                    helper.assertTrue(span.bays().keys(1) == KaplanArena.KEYS - 1, "a burning bay has " + span.bays().keys(1) + " keys");
                    helper.assertTrue(span.keys(1).size() == KaplanArena.KEYS - 1, "the burnt key still stands");
                    helper.assertTrue(span.deck(1), "the fire burnt the deck");
                    helper.assertTrue(kiln.fires(1).size() == KaplanKiln.CELLS.length, "fires burnt out or spread: " + kiln.fires(1).size());
                    for (BlockPos p : List.copyOf(kiln.fires(1))) {
                        span.level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); // beaten out
                    }
                })
                .thenIdle(KaplanKiln.EVERY + 2)
                .thenExecute(() -> {
                    helper.assertFalse(span.him.actors().kiln.burning(1), "a bay with no fire still burns");
                    helper.assertTrue(span.bays().keys(1) == KaplanArena.KEYS - 1, "a bay beaten out lost another key");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "kaplan_pegs")
    public static void aPulledKeyIsHammeredBackAndTheHoldLetsGo(GameTestHelper helper) {
        Span span = Span.open(helper, "pegs");
        helper.startSequence()
                .thenExecute(span.him::wake)
                .thenWaitUntil(() -> helper.assertTrue(span.him.mode() == Mode.STAND, "he is " + span.him.mode()))
                .thenWaitUntil(() -> helper.assertTrue(span.keys(0).size() == KaplanArena.KEYS, "bay 0 has "
                        + span.keys(0).size() + " keys"))
                .thenExecute(() -> {
                    SpanBays bays = span.bays();
                    helper.assertTrue(bays.missingKey(span.arena.bayZ(0)) == null, "a whole Span has a key to peg");
                    SpanKey key = span.keys(0).get(0);
                    key.hurt(span.blow(), key.health(span.him));
                    helper.assertTrue(bays.keys(0) == KaplanArena.KEYS - 1, "bay 0 has " + bays.keys(0) + " keys after one was pulled");
                    int[] missing = bays.missingKey(span.arena.bayZ(4));
                    helper.assertTrue(missing != null && missing[0] == 0, "the pegger was not sent to bay 0's missing key");
                    helper.assertTrue(bays.repeg(span.level, missing[0], missing[1]), "the key would not go back in");
                    helper.assertTrue(bays.keys(0) == KaplanArena.KEYS, "re-pegged, bay 0 has " + bays.keys(0) + " keys");
                    helper.assertFalse(bays.repeg(span.level, missing[0], missing[1]), "a key was hammered in twice");
                    // The King's Bay's keys in the Last Fall are twice as hard to pull.
                    bays.toughen(span.level, KaplanArena.KINGS_BAY);
                    // The shared Hold: capped, freed by damage, then grace.
                    Hold hold = new Hold(KaplanHand.GRAB_HOLD, KaplanHand.GRAB_FREE);
                    helper.assertTrue(hold.seize(span.player) && hold.holds(span.player), "the hold would not take the player");
                    helper.assertFalse(hold.struck(1.0F, 100.0F), "1% freed a hold that asks 3%");
                    helper.assertTrue(hold.struck(2.5F, 100.0F), "3.5% did not free the hold");
                    helper.assertTrue(hold.release(span.level, span.him.director()) == span.player, "the hold let go of nobody");
                    helper.assertTrue(span.him.director().inGrace(span.player.getUUID(), span.level.getGameTime()),
                            "let go, the player has no grace");
                    helper.assertTrue(hold.seize(span.player), "the hold would not take the player again");
                    Hold.End end = Hold.End.NONE;
                    Vec3 at = span.player.position();
                    for (int t = 0; t < KaplanHand.GRAB_HOLD && end == Hold.End.NONE; t++) end = hold.tick(span.level, at);
                    helper.assertTrue(end == Hold.End.CAP && hold.ticks() == KaplanHand.GRAB_HOLD, "the hold's cap: " + end
                            + " after " + hold.ticks());
                    hold.release(span.level, span.him.director());
                    // A gap's spout scalds the gap and two blocks of deck along each of its edges, and no further.
                    Vec3 mid = span.arena.onBay(2, 0.0, 0.0);
                    double edge = KaplanArena.BAY / 2.0;
                    helper.assertTrue(GapSpouts.scalds(span.arena, 2, mid), "over the gap and not scalded");
                    helper.assertTrue(GapSpouts.scalds(span.arena, 2, mid.add(0.0, 0.0, edge + 1.0)), "at the gap's edge and not scalded");
                    helper.assertFalse(GapSpouts.scalds(span.arena, 2, mid.add(0.0, 0.0, edge + 3.5)), "back from the edge and scalded");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    List<SpanKey> kings = span.keys(KaplanArena.KINGS_BAY);
                    helper.assertTrue(kings.size() == KaplanArena.KEYS, "the King's Bay has " + kings.size() + " keys");
                    span.near(kings.get(0).health(span.him), span.him.getMaxHealth() * SpanKey.SHARE * SpanBays.TOUGH,
                            "a King's Bay key's health in the Last Fall");
                })
                .thenSucceed();
    }

    private record Span(GameTestHelper helper, ServerLevel level, KaplanArena arena, KaplanEntity him, TestPlayer player) {
        private static final BlockState DECK = Blocks.OAK_PLANKS.defaultBlockState();
        private static final BlockState BEARER = Blocks.OAK_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);

        static Span open(GameTestHelper helper, String name) {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
            // The Span runs 5 to 71 blocks north of its origin: this puts the test's spot under its middle bays.
            KaplanArena arena = new KaplanArena(at.offset(0, 0, 40));
            ChunkHold hold = hold(level, arena);
            lay(level, arena, DECK, BEARER);
            clearOver(level, arena);
            KaplanEntity him = FrontierRegistries.KAPLAN.get().create(level);
            helper.assertTrue(him != null, "no Kaplan made");
            him.moveTo(arena.x(), arena.walkY(), arena.bayZ(KaplanArena.KINGS_BAY), 0.0F, 0.0F);
            level.addFreshEntity(him);
            him.settle(level, arena);
            him.still = true;
            // Beside the Span, on the fight floor (so he never resets), and off it (so he only wakes when told).
            TestPlayer player = TestPlayers.spawn(helper,
                    new Vec3(arena.x() + KaplanArena.SPAN_HALF + 6, arena.walkY(), arena.bayZ(2)), name + "_player");
            AABB around = arena.overSpan().inflate(8.0, 60.0, 8.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(KaplanEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(SpanKey.class, around).forEach(Entity::discard);
                AABB yard = arena.floor().inflate(8.0);
                level.getEntitiesOfClass(CollierEntity.class, yard).forEach(Entity::discard);
                level.getEntitiesOfClass(BaileyClamp.class, yard).forEach(Entity::discard);
                TestPlayers.remove(player);
                BlockState air = Blocks.AIR.defaultBlockState();
                lay(level, arena, air, air);
                hold.release();
            });
            return new Span(helper, level, arena, him, player);
        }

        SpanBays bays() {
            return him.bays();
        }

        List<SpanKey> keys(int bay) {
            return level.getEntitiesOfClass(SpanKey.class, arena.overBay(bay).inflate(2.0),
                    k -> k.heldBy(him) && k.bay() == bay && !k.isRemoved());
        }

        DamageSource blow() {
            return player.damageSources().playerAttack(player);
        }

        /** A hit of {@code amount} past his armor and his hurt cooldown. */
        void hit(float amount) {
            him.invulnerableTime = 0;
            him.hurt(him.damageSources().magic(), amount);
        }

        /** What a 10-point hit past his armor took. */
        float strike() {
            float before = him.getHealth();
            hit(10.0F);
            return before - him.getHealth();
        }

        /** Whether bay i's deck is there, read across its middle row. */
        boolean deck(int bay) {
            int z = arena.origin().getZ() + KaplanArena.bayNorth(bay) + KaplanArena.BAY / 2;
            for (int dx : new int[] {-KaplanArena.SPAN_HALF, 0, KaplanArena.SPAN_HALF}) {
                BlockPos p = new BlockPos(arena.origin().getX() + dx, arena.origin().getY() + KaplanArena.DECK, z);
                if (!level.getBlockState(p).is(Blocks.OAK_PLANKS)) return false;
            }
            return true;
        }

        /**
         * For a failed fire: each cell the Kiln lit, east and south of the Span's origin, with the block in it, the
         * block under it, and whether a fire could stand there by the fire block's own rule.
         */
        String cells(java.util.Collection<BlockPos> lit) {
            StringBuilder out = new StringBuilder();
            for (BlockPos p : lit) {
                BlockState in = level.getBlockState(p), under = level.getBlockState(p.below());
                out.append('[').append(p.getX() - arena.origin().getX()).append(',').append(p.getY() - arena.origin().getY())
                        .append(',').append(p.getZ() - arena.origin().getZ()).append(' ')
                        .append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(in.getBlock())).append(" on ")
                        .append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(under.getBlock()))
                        .append(Blocks.FIRE.defaultBlockState().canSurvive(level, p) ? " can stand" : " cannot stand")
                        .append("] ");
            }
            return out.append("raining ").append(level.isRaining()).append(", test origin ")
                    .append(helper.absolutePos(BlockPos.ZERO)).toString();
        }

        void near(float got, float want, String what) {
            helper.assertTrue(Math.abs(got - want) <= Math.max(0.5F, Math.abs(want) * 0.02F),
                    what + ": " + got + ", not " + want);
        }

        /**
         * Empties the air over every bay's deck. The Span lies across the runner's grid, where this test's barrier cage
         * and the cages of the tests run before it still stand at walk level (the grid is never cleared), and the Kiln
         * sets no fire in a cell that isn't air (two of bay 1's six were lost to them, 2026-12-14).
         */
        private static void clearOver(ServerLevel level, KaplanArena arena) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int b = 0; b < KaplanArena.BAYS; b++) {
                var box = arena.bayBox(b);
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.maxY() + 1, box.minZ(),
                        box.maxX(), box.maxY() + 5, box.maxZ())) {
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, air, Block.UPDATE_CLIENTS);
                }
            }
        }

        /** Lays each bay's deck and bearers and hangs a brazier where each fire cage is (or clears them, with air). */
        private static void lay(ServerLevel level, KaplanArena arena, BlockState deck, BlockState bearer) {
            BlockState brazier = deck.isAir() ? deck : Blocks.NETHERRACK.defaultBlockState();
            for (int i = 0; i < KaplanArena.CAGES; i++) level.setBlock(arena.cage(i), brazier, Block.UPDATE_CLIENTS);
            for (int b = 0; b < KaplanArena.BAYS; b++) {
                var box = arena.bayBox(b);
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    for (int x = box.minX(); x <= box.maxX(); x++) {
                        level.setBlock(new BlockPos(x, box.maxY(), z), deck, Block.UPDATE_CLIENTS);
                    }
                    for (int bx : KaplanArena.BEARERS) {
                        level.setBlock(new BlockPos(arena.origin().getX() + bx, box.minY(), z), bearer,
                                Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        /** Holds the Span's chunks, its cages' and the Bailey clamps', with 8 blocks to spare on each side, for the test. */
        private static ChunkHold hold(ServerLevel level, KaplanArena arena) {
            BlockPos o = arena.origin();
            ChunkPos from = new ChunkPos(o.offset(-KaplanArena.CAGE_X - 8, 0, KaplanArena.bayNorth(KaplanArena.KINGS_BAY) - 4));
            ChunkPos to = new ChunkPos(o.offset(KaplanArena.CAGE_X + 8, 0, KaplanArena.CLAMPS[KaplanArena.CLAMPS.length - 1][1] + 8));
            return ChunkHold.box(level, from, to);
        }
    }
}
