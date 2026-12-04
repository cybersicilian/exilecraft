package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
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
 * dropping a second time.
 *
 * <p>Each test is a batch of its own, and waits for what it needs (the web strung, her hold on it) rather than
 * counting ticks. She, her pegs and shards, the player and the forced chunks are cleared when it ends ({@link TestEnd}).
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
                    helper.assertFalse(BossFinisher.pinned(hollow.player), "a peg snapped and she still holds them");
                    helper.assertTrue(hollow.player.isAlive(), "the gripped player died");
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
            force(level, centre, true);
            SplinterMatriarchEntity her = FrontierRegistries.SPLINTER_MATRIARCH.get().create(level);
            helper.assertTrue(her != null, "no Splinter Matriarch made");
            her.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(her);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(SplinterMatriarchEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(StrandPegEntity.class, around).forEach(Entity::discard);
                level.getEntitiesOfClass(MatriarchShard.class, around).forEach(Entity::discard);
                TestPlayers.remove(player);
                force(level, centre, false);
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

        private static void force(ServerLevel level, ChunkPos centre, boolean forced) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) level.setChunkForced(centre.x + dx, centre.z + dz, forced);
            }
        }
    }
}
