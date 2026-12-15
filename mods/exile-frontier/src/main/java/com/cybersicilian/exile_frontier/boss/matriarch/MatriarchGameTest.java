package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * The Splinter Matriarch's web, headless (docs/bosses/03-splinter-matriarch.md § GameTests): she strings six strands
 * on arriving (crystal posts where the test's flat ground has no walls); a peg that takes its whole health snaps and
 * takes its strand and the strand's other peg with it, leaving the rest; and snapping the strand she hangs from drops
 * her: she takes the fall, takes half again from blows while on her back, and within the lock she clings instead of
 * dropping a second time. A snapped strand lies as a shardglass ridge that skips the player's block.
 *
 * <p>Each test is a batch of its own, and waits for what it needs (the web strung, her hold on it) rather than
 * counting ticks. She, her pegs and shards, the player and the held chunks ({@link ChunkHold}) are let go when it ends ({@link TestEnd}).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MatriarchGameTest {
    private MatriarchGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "splinter_matriarch_snap")
    public static void snappedPegDropsItsStrand(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "snap");
        helper.startSequence()
                .thenWaitUntil(hollow::strung)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    MatriarchWeb.Strand strand = her.web().strand(0);
                    StrandPegEntity low = hollow.peg(strand.lowPeg), high = hollow.peg(strand.highPeg);
                    float health = her.getMaxHealth() * StrandPegEntity.SHARE;
                    DamageSource blow = hollow.player.damageSources().playerAttack(hollow.player);
                    low.hurt(blow, health * 0.5F);
                    helper.assertTrue(her.web().whole(0) && low.crack() > 0,
                            "half a peg's health: strand whole " + her.web().whole(0) + ", crack " + low.crack());
                    low.hurt(blow, health * 0.6F);
                    helper.assertFalse(her.web().whole(0), "the strand still stands after its peg took its whole health");
                    helper.assertTrue(low.isRemoved() && high.isRemoved(), "a snapped strand's pegs are still standing");
                    for (int i = 1; i < MatriarchWeb.STRANDS; i++) {
                        helper.assertTrue(her.web().whole(i), "snapping strand 0 took strand " + i + " down too");
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "splinter_matriarch_drop")
    public static void snappingHerStrandDropsHer(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "drop");
        float[] taken = new float[3];
        helper.startSequence()
                .thenWaitUntil(() -> hollow.riding())
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    float before = her.getHealth();
                    hollow.snapUnder(her);
                    helper.assertTrue(her.mode() == Mode.DROPPED, "she is " + her.mode() + " after her strand snapped");
                    helper.assertTrue(her.getHealth() < before, "the fall cost her nothing");
                })
                .thenIdle(12) // past the fall's hurt cooldown
                .thenExecute(() -> taken[0] = hollow.blow())
                .thenWaitUntil(() -> helper.assertTrue(hollow.her().mode() != Mode.DROPPED, "she is still on her back"))
                .thenIdle(12)
                .thenExecute(() -> {
                    taken[1] = hollow.blow();
                    float ratio = taken[0] / Math.max(0.01F, taken[1]);
                    helper.assertTrue(Math.abs(ratio - 1.5F) < 0.2F,
                            "on her back she took " + taken[0] + " and on her feet " + taken[1] + ": not half again");
                })
                .thenWaitUntil(() -> hollow.riding())
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    hollow.snapUnder(her);
                    helper.assertTrue(her.mode() == Mode.RIDE, "within the lock she should cling, but is " + her.mode());
                })
                .thenSucceed();
    }

    /**
     * A snapped strand lies as a shardglass ridge on the floor under it (§ Snapping, #2048), skipping the block a
     * player stands in; a ridge stops a converge splinter's line, and her shatter-run smashes through it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "splinter_matriarch_ridge")
    public static void snappedStrandLaysARidge(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "ridge");
        helper.startSequence()
                .thenWaitUntil(hollow::strung)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    MatriarchWeb.Strand strand = her.web().strand(0);
                    BlockPos stand = ShardRidgeBlock.floor(hollow.level, strand.at(strand.lowLength() * 0.5));
                    BlockPos other = ShardRidgeBlock.floor(hollow.level, strand.at(strand.lowLength() * 0.2));
                    helper.assertTrue(stand != null && other != null && !stand.equals(other), "no floor under strand 0");
                    hollow.player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
                    hollow.peg(strand.lowPeg).hurt(hollow.player.damageSources().playerAttack(hollow.player), her.getMaxHealth());
                    helper.assertFalse(her.web().whole(0), "strand 0 still stands");
                    helper.assertTrue(ShardRidgeBlock.is(hollow.level.getBlockState(other)),
                            "no ridge under the fallen strand at " + other);
                    helper.assertFalse(ShardRidgeBlock.is(hollow.level.getBlockState(stand)),
                            "a ridge was laid in the player's block at " + stand);
                    Vec3 over = Vec3.atCenterOf(other).add(0, 2.0, 0), under = Vec3.atCenterOf(other).add(0, -0.2, 0);
                    helper.assertTrue(other.equals(ShardRidgeBlock.across(hollow.level, over, under)),
                            "a line down through the ridge does not meet it");
                    helper.assertTrue(ShardRidgeBlock.smash(hollow.level, over, under) == 1
                            && !ShardRidgeBlock.is(hollow.level.getBlockState(other)), "a run through the ridge left it standing");
                })
                .thenSucceed();
    }

    /**
     * Legs are her grip (Ian, 2026-12-03): with four gone she can't hold her strand and is Dropped, stays off her web,
     * and the shatter's regrowth makes her whole again.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "splinter_matriarch_grip")
    public static void fourLegsGoneDropHer(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "grip");
        helper.startSequence()
                .thenWaitUntil(() -> hollow.riding())
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    for (String leg : List.of("leg_l1_femur", "leg_l2_femur", "leg_l3_femur")) her.parts().shatter(leg, false);
                    helper.assertFalse(MatriarchBody.gripless(her), "three legs gone and she already can't hold on");
                    her.parts().shatter("leg_l4_femur", false);
                    helper.assertTrue(MatriarchBody.gripless(her), "four legs gone and she still holds on");
                })
                .thenWaitUntil(() -> helper.assertTrue(hollow.her().mode() == Mode.DROPPED,
                        "four legs gone, she is " + hollow.her().mode() + ", not Dropped"))
                .thenWaitUntil(() -> helper.assertTrue(hollow.her().mode() != Mode.DROPPED, "she is still on her back"))
                .thenIdle(60)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    Mode now = her.mode(); // the floor, or a pounce from it: never back up on a strand or a wall
                    helper.assertTrue(now != Mode.RIDE && now != Mode.CLIMB && now != Mode.WALL,
                            "with four legs gone she got back to " + now);
                    MatriarchBody.LIMBS.regrow(her, her.parts());
                    helper.assertFalse(MatriarchBody.gripless(her) || her.parts().broken("leg_l1_femur"),
                            "her legs did not grow back");
                })
                .thenSucceed();
    }

    /**
     * Her finisher, Spun Up (docs/bosses/finishers.md): a spent player under her web is marked and gripped, and a peg
     * of any other strand snapping lets go of them (her verb) without dropping her.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "splinter_matriarch_finisher")
    public static void snappingAnyPegFreesHerGrip(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "spun");
        helper.startSequence()
                .thenWaitUntil(() -> hollow.riding())
                .thenExecute(() -> {
                    // Test players don't fall: this one waits under her, spent, inside her grip ring.
                    SplinterMatriarchEntity her = hollow.her();
                    hollow.player.moveTo(her.getX() + 0.5, her.getY() - 2.5, her.getZ() + 0.5);
                    hollow.player.setHealth(hollow.player.getMaxHealth() * 0.2F);
                })
                .thenWaitUntil(() -> helper.assertTrue(BossFinisher.pinned(hollow.player),
                        "she never gripped the player"))
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    MatriarchWeb.Spot spot = her.web().nearest(her.grip());
                    int other = -1;
                    for (int i = 0; i < her.web().size() && other < 0; i++) {
                        if (her.web().whole(i) && (spot == null || i != spot.strand())) other = i;
                    }
                    helper.assertTrue(other >= 0, "no other strand stands to snap");
                    hollow.peg(her.web().strand(other).lowPeg).hurt(
                            hollow.player.damageSources().playerAttack(hollow.player), her.getMaxHealth());
                })
                // Her verb breaks the hold on her next tick (BossFinisher.free), not on the blow's own: looked at on
                // the tick the peg snapped, the player was still held.
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertFalse(BossFinisher.pinned(hollow.player), "a peg snapped and she still holds them");
                    helper.assertTrue(hollow.player.isAlive(), "the gripped player died");
                })
                .thenSucceed();
    }

    /**
     * The shatter (§ The shatter, #2047): at half health she bursts into 24 splinters; each one broken takes 0.5% of her
     * max health, never more than 12% in all; and she reforms whole, in phase two.
     */
    @GameTest(template = "empty", timeoutTicks = 1600, batch = "splinter_matriarch_shatter")
    public static void brokenSplintersTakeHerHealth(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "shatter");
        float[] before = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> hollow.riding())
                .thenExecute(() -> hollow.her().setHealth(hollow.her().getMaxHealth() * 0.49F))
                .thenWaitUntil(() -> helper.assertTrue(hollow.her().shatter().stage() == MatriarchShatter.Stage.SCATTER,
                        "she is " + hollow.her().mode() + ", not scattered"))
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    List<SplinterEntity> splinters = List.copyOf(her.shatter().splinters());
                    helper.assertTrue(splinters.size() == MatriarchShatter.SPLINTERS, "she burst into " + splinters.size());
                    helper.assertTrue(her.phase() == 2 && her.isInvisible(), "scattered, she is phase " + her.phase());
                    before[0] = her.getHealth();
                    DamageSource blow = hollow.player.damageSources().playerAttack(hollow.player);
                    for (int i = 0; i < 5; i++) splinters.get(i).hurt(blow, 5.0F);
                    float took = before[0] - her.getHealth(), share = 5 * MatriarchShatter.SHARE * her.getMaxHealth();
                    helper.assertTrue(Math.abs(took - share) < 0.01F, "five splinters took " + took + ", not " + share);
                    for (int i = 5; i < splinters.size(); i++) splinters.get(i).hurt(blow, 5.0F);
                    for (int i = 0; i < 5; i++) her.splinterLost(); // past the cap: nothing more
                    float all = before[0] - her.getHealth(), cap = MatriarchShatter.CAP * her.getMaxHealth();
                    helper.assertTrue(all <= cap + 0.01F, "the splinters took " + all + ", past the cap of " + cap);
                    helper.assertTrue(all >= cap - 0.01F, "all 24 broken took " + all + ", not the cap of " + cap);
                })
                .thenWaitUntil(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    helper.assertTrue(her.mode() != Mode.SHATTER && !her.isInvisible(), "she has not reformed");
                })
                .thenExecute(() -> helper.assertTrue(hollow.her().phase() == 2, "reformed, she is not in phase two"))
                .thenSucceed();
    }

    /** Her hollow's rule (#2049): a player's blow from more than 20 blocks out clinks off her and her pegs; nearer, it lands. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "splinter_matriarch_far")
    public static void farDamageClinksOff(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "far");
        helper.startSequence()
                .thenWaitUntil(hollow::riding)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    Vec3 near = hollow.player.position();
                    hollow.player.moveTo(near.x + 16, near.y, near.z);
                    helper.assertTrue(hollow.blow() == 0.0F, "a blow from " + (int) hollow.player.position()
                            .distanceTo(Vec3.atBottomCenterOf(her.hollowCentre())) + " blocks out landed");
                    StrandPegEntity peg = hollow.peg(her.web().strand(0).lowPeg);
                    peg.hurt(hollow.player.damageSources().playerAttack(hollow.player), her.getMaxHealth());
                    helper.assertTrue(her.web().whole(0) && peg.crack() == 0, "a far blow cracked a peg");
                    hollow.player.moveTo(near.x, near.y, near.z);
                })
                .thenIdle(12)
                .thenExecute(() -> helper.assertTrue(hollow.blow() > 0.0F, "a blow from inside the hollow did nothing"))
                .thenSucceed();
    }

    /** A block a player sets in her hollow sours: it shatters at 100 ticks and gives its item back (#2049). */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "splinter_matriarch_sour")
    public static void placedBlockSours(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "sour");
        BlockPos[] pillar = new BlockPos[1];
        helper.startSequence()
                .thenWaitUntil(hollow::strung)
                .thenExecute(() -> {
                    BlockPos c = hollow.her().hollowCentre();
                    helper.assertTrue(c != null, "her hollow has no centre");
                    pillar[0] = c.offset(4, 0, 4);
                    hollow.level.setBlockAndUpdate(pillar[0], net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
                    hollow.her().hollow().placed(pillar[0], hollow.level.getGameTime());
                })
                .thenIdle(MatriarchHollow.SHATTER_AT - 10)
                .thenExecute(() -> helper.assertFalse(hollow.level.getBlockState(pillar[0]).isAir(), "it shattered early"))
                .thenIdle(12)
                .thenExecute(() -> {
                    helper.assertTrue(hollow.level.getBlockState(pillar[0]).isAir(), "the placed block still stands");
                    List<net.minecraft.world.entity.item.ItemEntity> back = hollow.level.getEntitiesOfClass(
                            net.minecraft.world.entity.item.ItemEntity.class, new AABB(pillar[0]).inflate(2.0),
                            e -> e.getItem().is(net.minecraft.world.item.Items.COBBLESTONE));
                    helper.assertFalse(back.isEmpty(), "the shattered block gave no item back");
                    back.forEach(Entity::discard);
                })
                .thenSucceed();
    }

    /** Alone 200 ticks (nobody within 24 blocks), she heals to full and restrings every peg (#2049). */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "splinter_matriarch_reset")
    public static void resetsWhenAlone(GameTestHelper helper) {
        Hollow hollow = Hollow.open(helper, "reset");
        helper.startSequence()
                .thenWaitUntil(hollow::riding)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    hollow.peg(her.web().strand(0).lowPeg).hurt(hollow.player.damageSources().playerAttack(hollow.player),
                            her.getMaxHealth());
                    hollow.blow();
                    helper.assertTrue(her.getHealth() < her.getMaxHealth() && !her.web().whole(0), "the setup did nothing");
                    Vec3 at = hollow.player.position();
                    hollow.player.moveTo(at.x + 30, at.y, at.z + 30);
                })
                .thenIdle(MatriarchHollow.RESET_AFTER + 20)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    helper.assertTrue(her.getHealth() >= her.getMaxHealth(), "alone, she healed only to " + her.getHealth());
                    hollow.strung();
                })
                .thenSucceed();
    }

    /**
     * Phase three is Dissonant's (#2049, #3130): at a quarter health in phase two she screams and strings two strands
     * more, and a harp run then lights every standing strand in turn.
     */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "splinter_matriarch_discord")
    public static void phaseThreeInDissonant(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Resonance.Mode was = Resonance.mode(server);
        TestEnd.then(helper, () -> Resonance.set(server, was));
        helper.assertTrue(Resonance.set(server, Resonance.Mode.DISSONANT), "Dissonant could not be set");
        Hollow hollow = Hollow.open(helper, "discord");
        int[] strands = new int[1];
        helper.startSequence()
                .thenWaitUntil(hollow::riding)
                .thenExecute(() -> hollow.her().setHealth(hollow.her().getMaxHealth() * 0.49F))
                .thenWaitUntil(hollow::swarming)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    strands[0] = her.web().size();
                    her.setHealth(her.getMaxHealth() * (MatriarchDiscord.AT - 0.02F));
                })
                .thenWaitUntil(() -> helper.assertTrue(hollow.her().phase() == 3, "at a quarter health in Dissonant she is "
                        + "still phase " + hollow.her().phase()))
                .thenWaitUntil(() -> helper.assertTrue(hollow.her().web().size() == strands[0] + MatriarchDiscord.STRANDS,
                        "her scene strung " + (hollow.her().web().size() - strands[0]) + " new strands"))
                .thenExecute(() -> {
                    MatriarchWeb web = hollow.her().web();
                    for (int i = strands[0]; i < web.size(); i++) {
                        helper.assertTrue(web.whole(i), "new strand " + i + " does not stand");
                        hollow.peg(web.strand(i).lowPeg);
                        hollow.peg(web.strand(i).highPeg);
                    }
                })
                .thenSucceed();
    }

    /** In Standard a quarter health starts nothing: phase two goes on to the end. */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "splinter_matriarch_no_discord")
    public static void noPhaseThreeInStandard(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        if (Resonance.mode(server) != Resonance.Mode.STANDARD && !Resonance.set(server, Resonance.Mode.STANDARD)) {
            helper.succeed(); // a boss has fallen in this world above Standard: the mode can't be lowered to test it
            return;
        }
        Hollow hollow = Hollow.open(helper, "no_discord");
        int[] strands = new int[1];
        helper.startSequence()
                .thenWaitUntil(hollow::riding)
                .thenExecute(() -> hollow.her().setHealth(hollow.her().getMaxHealth() * 0.49F))
                .thenWaitUntil(hollow::swarming)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    strands[0] = her.web().size();
                    her.setHealth(her.getMaxHealth() * (MatriarchDiscord.AT - 0.02F));
                })
                .thenIdle(MatriarchDiscord.SCENE + 60)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    helper.assertTrue(her.phase() == 2, "in Standard she went to phase " + her.phase());
                    helper.assertTrue(her.web().size() == strands[0], "in Standard she strung new strands");
                })
                .thenSucceed();
    }

    /**
     * Hollow's straddle (#2049): once she has been Dropped, a strand snapped under her is caught by another line; that
     * line's snap, inside the window, drops her after all.
     */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "splinter_matriarch_straddle")
    public static void hollowStraddleCatchesHer(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Resonance.Mode was = Resonance.mode(server);
        TestEnd.then(helper, () -> Resonance.set(server, was));
        helper.assertTrue(Resonance.set(server, Resonance.Mode.HOLLOW), "Hollow could not be set");
        Hollow hollow = Hollow.open(helper, "straddle");
        helper.startSequence()
                .thenWaitUntil(hollow::riding)
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    hollow.snapUnder(her);
                    helper.assertTrue(her.mode() == Mode.DROPPED, "her first snapped strand left her " + her.mode());
                    her.setHealth(her.getMaxHealth()); // keep her in phase one: the straddle is what is under test
                })
                .thenWaitUntil(() -> {
                    hollow.riding();
                    helper.assertFalse(hollow.her().unstring().locked(), "her drop lock still runs");
                })
                .thenExecute(() -> {
                    SplinterMatriarchEntity her = hollow.her();
                    int standing = her.web().standing();
                    hollow.snapUnder(her);
                    helper.assertTrue(her.web().standing() == standing - 1, "the strand under her still stands");
                    helper.assertTrue(her.mode() == Mode.RIDE, "straddling, a snap under her left her " + her.mode());
                    hollow.snapUnder(her); // the line that caught her, inside the window
                    helper.assertTrue(her.mode() == Mode.DROPPED, "her second line cut, she is " + her.mode());
                })
                .thenSucceed();
    }

    private record Hollow(GameTestHelper helper, ServerLevel level, TestPlayer player, AABB around) {
        static Hollow open(GameTestHelper helper, String name) {
            ServerLevel level = helper.getLevel();
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
            // Out of reach of her drop-bite, so the test's own blows are the only ones that matter.
            TestPlayer player = TestPlayers.spawn(helper, at.add(14, 0, 14), name + "_player");
            AABB around = new AABB(at, at).inflate(48.0);
            ChunkPos centre = new ChunkPos(BlockPos.containing(at));
            ChunkHold hold = ChunkHold.around(level, centre, 2);
            SplinterMatriarchEntity her = FrontierRegistries.SPLINTER_MATRIARCH.get().create(level);
            helper.assertTrue(her != null, "no Splinter Matriarch made");
            her.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(her);
            TestEnd.then(helper, () -> {
                // fallen strands' ridges lie out to her posts: clear them now rather than when they next look for her
                for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at).offset(-16, -2, -16),
                        BlockPos.containing(at).offset(16, 3, 16))) {
                    if (ShardRidgeBlock.is(level.getBlockState(p))) level.removeBlock(p, false);
                }
                level.getEntitiesOfClass(SplinterMatriarchEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(StrandPegEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(MatriarchShard.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(SplinterEntity.class, around).forEach(Entity::discard);
                TestPlayers.remove(player);
                hold.release();
            });
            return new Hollow(helper, level, player, around);
        }

        /** The one Matriarch here; an assertion, so a wait retries it. */
        SplinterMatriarchEntity her() {
            List<SplinterMatriarchEntity> all = level.getEntitiesOfClass(SplinterMatriarchEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Splinter Matriarch, found " + all.size());
            return all.get(0);
        }

        void strung() {
            MatriarchWeb web = her().web();
            helper.assertTrue(web.size() == MatriarchWeb.STRANDS, "her web has " + web.size() + " strands laid");
            for (int i = 0; i < web.size(); i++) helper.assertTrue(web.whole(i), "strand " + i + " is not strung yet");
        }

        /** On her web and dwelling, so the strand nearest her is the one she grips. */
        void riding() {
            SplinterMatriarchEntity her = her();
            helper.assertTrue(her.mode() == Mode.RIDE && !her.crawling(), "she is " + her.mode() + ", not still on her web");
        }

        /** Reformed from the shatter, whole, in phase two. */
        void swarming() {
            SplinterMatriarchEntity her = her();
            helper.assertTrue(her.phase() == 2 && her.mode() != Mode.SHATTER && her.mode() != Mode.STREAM
                    && !her.isInvisible(), "she is phase " + her.phase() + ", " + her.mode());
        }

        StrandPegEntity peg(@Nullable UUID id) {
            Entity e = id == null ? null : level.getEntity(id);
            helper.assertTrue(e instanceof StrandPegEntity, "a strand's peg is missing");
            return (StrandPegEntity) e;
        }

        /** Snaps the strand she hangs from, by its low peg taking its whole health from the player. */
        void snapUnder(SplinterMatriarchEntity her) {
            MatriarchWeb.Spot spot = her.web().nearest(her.grip());
            helper.assertTrue(spot != null, "no strand stands near her");
            StrandPegEntity peg = peg(her.web().strand(spot.strand()).lowPeg);
            peg.hurt(player.damageSources().playerAttack(player), her.getMaxHealth());
        }

        /** A plain blow from the player (no line through her parts), and what it took. */
        float blow() {
            SplinterMatriarchEntity her = her();
            float before = her.getHealth();
            DamageSource magic = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(DamageTypes.MAGIC), null, player);
            her.hurt(magic, 10.0F);
            return before - her.getHealth();
        }

    }
}
