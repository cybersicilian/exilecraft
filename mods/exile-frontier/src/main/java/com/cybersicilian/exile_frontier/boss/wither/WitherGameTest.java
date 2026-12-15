package com.cybersicilian.exile_frontier.boss.wither;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.boss.layer.PassableMark;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Wither rework's rules (docs/bosses/10-wither.md § GameTests; #2293): the brand's numbers (a hand-off restarts the
 * fuse, a post banks it, a fuse run out is ripe and a debt run out is paid, Hollow cuts a quick pass), the Tithe
 * Court's plan, and the layer on vanilla's Wither (it wakes only over a dais, cannot be hurt while it wakes, and the
 * court takes back what is placed).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WitherGameTest {
    private WitherGameTest() {
    }

    @GameTest(template = "empty", batch = "wither")
    public static void aHandOffTakesTenTicksAndRestartsTheFuse(GameTestHelper helper) {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        PassableMark mark = new PassableMark(a, 160, 480);
        for (int i = 0; i < 100; i++) helper.assertTrue(mark.tick(null, false, false) == PassableMark.Outcome.HELD, "it ended early");
        for (int i = 0; i < 9; i++) helper.assertTrue(mark.tick(b, false, false) == PassableMark.Outcome.HELD, "it passed in under ten ticks");
        helper.assertTrue(mark.tick(b, false, false) == PassableMark.Outcome.PASSED, "ten ticks side by side did not pass it");
        helper.assertTrue(b.equals(mark.holder()), "the ally does not hold it");
        helper.assertTrue(mark.fuse() == 160, "the pass did not restart the fuse");
        helper.assertTrue(mark.debt() == 480 - 110, "the debt did not keep running through the pass");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wither")
    public static void aFuseRunOutIsRipeAndADebtRunOutIsPaid(GameTestHelper helper) {
        PassableMark ripe = new PassableMark(UUID.randomUUID(), 160, 480);
        PassableMark.Outcome out = PassableMark.Outcome.HELD;
        int ticks = 0;
        while (out == PassableMark.Outcome.HELD) {
            out = ripe.tick(null, false, false);
            ticks++;
        }
        helper.assertTrue(out == PassableMark.Outcome.RIPE && ticks == 160, "a fuse of 160 did not come due at 160");
        // Three passes pay it off: 3 x 160 = 480.
        UUID[] ring = {UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
        PassableMark paid = new PassableMark(ring[0], 160, 480);
        int at = 0;
        out = PassableMark.Outcome.HELD;
        for (int i = 0; i < 600 && out != PassableMark.Outcome.PAID && out != PassableMark.Outcome.RIPE; i++) {
            boolean meet = paid.fuse() <= 30;
            out = paid.tick(meet ? ring[(at + 1) % 4] : null, false, false);
            if (out == PassableMark.Outcome.PASSED) {
                at++;
                out = PassableMark.Outcome.HELD;
            }
        }
        helper.assertTrue(out == PassableMark.Outcome.PAID, "a brand handed round the ring was not paid off");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wither")
    public static void aPostBanksInTwentyTicksAndHollowCutsAQuickPass(GameTestHelper helper) {
        PassableMark mark = new PassableMark(UUID.randomUUID(), 160, 480);
        for (int i = 0; i < 19; i++) helper.assertTrue(mark.tick(null, true, false) == PassableMark.Outcome.HELD, "it banked early");
        helper.assertTrue(mark.tick(null, true, false) == PassableMark.Outcome.BANKED, "twenty ticks on a plate did not bank it");
        UUID b = UUID.randomUUID();
        PassableMark quick = new PassableMark(UUID.randomUUID(), 160, 480);
        for (int i = 0; i < 10; i++) quick.tick(b, false, true);
        helper.assertTrue(quick.fuse() == 130, "Hollow did not cut a brand passed at once by 30");
        PassableMark floor = new PassableMark(UUID.randomUUID(), 80, 480);
        for (int i = 0; i < 10; i++) floor.tick(b, false, true);
        helper.assertTrue(floor.fuse() == 70, "Hollow cut a fuse under 70");
        PassableMark paused = new PassableMark(UUID.randomUUID(), 160, 480);
        paused.pause(20);
        for (int i = 0; i < 20; i++) paused.tick(null, false, false);
        helper.assertTrue(paused.fuse() == 160, "the fuse burned through a knockback's grace");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wither")
    public static void theCourtsPlanHolds(GameTestHelper helper) {
        helper.assertTrue(TitheCourt.at(0, 0, 0).is(WitherRegistry.TITHE_DAIS.get()), "the dais block is not at the middle");
        helper.assertTrue(TitheCourt.at(3, 0, 2).is(Blocks.OBSIDIAN), "the dais is not obsidian");
        helper.assertTrue(TitheCourt.at(0, -1, 10).is(WitherRegistry.TITHE_SOIL.get()), "no furrow runs south");
        helper.assertTrue(TitheCourt.at(6, -1, 6).is(WitherRegistry.TITHE_BRICK.get()), "the floor is not tithe brick");
        helper.assertTrue(TitheCourt.at(0, -1, 3).is(WitherRegistry.TITHE_BRICK.get()), "a furrow runs under the dais");
        for (int[] post : TitheCourt.POSTS) {
            helper.assertTrue(TitheCourt.at(post[0], 1, post[1]).is(WitherRegistry.TITHE_POST.get()), "a post is missing");
            helper.assertTrue(TitheCourt.at(post[0] + 1, -1, post[1] - 1).is(WitherRegistry.TITHE_SOIL.get()), "a post has no plate");
            helper.assertTrue(Math.abs(Math.hypot(post[0], post[1]) - 14.0) < 0.5, "a post is not 14 blocks out");
        }
        helper.assertTrue(TitheCourt.plate(10, 11) == 1 && TitheCourt.plate(5, 5) == -1, "the plates are misread");
        helper.assertTrue(TitheCourt.at(19, 1, 3).is(WitherRegistry.TITHE_BRICK.get()), "the wall is not tithe brick");
        helper.assertTrue(TitheCourt.at(19, 1, 0).isAir() && TitheCourt.gate(19, 0), "the east gate is not open");
        helper.assertTrue(TitheCourt.gates(BlockPos.ZERO).size() >= 4 * 3 * 3, "the gates are too few");
        helper.assertTrue(TitheCourt.at(25, 0, 0) == null, "the court reaches past its walls");
        for (BlockPos p : TitheCourt.furrows(BlockPos.ZERO)) {
            BlockState below = TitheCourt.at(p.getX(), -1, p.getZ());
            helper.assertTrue(below != null && below.is(WitherRegistry.TITHE_SOIL.get()), "a furrow cell has no soil under it");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "wither")
    public static void theCourtsWitherIsALayerOnVanillas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dais = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.assertTrue(!WitherRegistry.mayWake(level, dais.above(3)), "a frame woke with no dais under it");
        level.setBlockAndUpdate(dais, WitherRegistry.TITHE_DAIS.get().defaultBlockState());
        helper.assertTrue(WitherRegistry.mayWake(level, dais.above(3)), "a frame over a dais did not wake");
        WitherBoss wither = EntityType.WITHER.create(level);
        wither.moveTo(dais.getX() + 0.5, dais.getY() + 1.55, dais.getZ() + 0.5, 0.0F, 0.0F);
        wither.makeInvulnerable();
        level.addFreshEntity(wither);
        WitherTithe fight = LayerFights.of(wither, WitherTithe.class);
        helper.assertTrue(fight != null, "no fight was laid over a Wither that woke on a dais");
        helper.assertTrue(dais.equals(fight.centre()), "the fight is not centred on the dais");
        helper.assertTrue(fight.bossHurt(level, wither, level.damageSources().generic(), 10.0F) == 0.0F, "it could be hurt while it woke");
        BlockPos put = dais.offset(2, 0, 0);
        level.setBlockAndUpdate(put, Blocks.COBBLESTONE.defaultBlockState());
        fight.placed(level, put, null);
        helper.assertTrue(fight.placed.has(put) && !fight.keeps(put), "a placed block was not noted");
        helper.assertTrue(fight.keeps(dais), "the court does not keep its dais from a blast");
        helper.runAtTickTime(20, () -> {
            LayerFights.of(level).end(level, fight.boss);
            helper.assertTrue(!level.getBlockState(put).is(Blocks.COBBLESTONE), "the court did not take the placed block back");
            wither.discard();
            level.setBlockAndUpdate(dais, Blocks.AIR.defaultBlockState());
            helper.succeed();
        });
    }

    /** A wipe returns the Wither to the dais (Ian, 2026-12-13, #2293): whole, asleep, out of reach, its fight kept. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "wither")
    public static void aWipeReturnsTheWitherToTheDais(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dais = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(dais, WitherRegistry.TITHE_DAIS.get().defaultBlockState());
        WitherBoss wither = EntityType.WITHER.create(level);
        wither.moveTo(dais.getX() + 0.5, dais.getY() + 1.55, dais.getZ() + 0.5, 0.0F, 0.0F);
        wither.makeInvulnerable();
        level.addFreshEntity(wither);
        WitherTithe fight = LayerFights.of(wither, WitherTithe.class);
        helper.assertTrue(fight != null, "no fight was laid over a Wither that woke on a dais");
        BlockPos put = dais.offset(2, 0, 0);
        level.setBlockAndUpdate(put, Blocks.COBBLESTONE.defaultBlockState());
        fight.placed(level, put, null);
        helper.runAtTickTime(10, () -> {
            wither.setInvulnerableTicks(0);
            wither.setHealth(wither.getMaxHealth() * 0.4F);
            wither.setPos(wither.getX() + 6.0, wither.getY() + 5.0, wither.getZ());
            fight.emptied(level, wither);
            helper.assertTrue(fight.state == WitherTithe.State.RESTING, "a wipe did not put it to rest");
            helper.assertTrue(wither.isAlive() && !wither.isRemoved(), "a wipe discarded the Wither: the skulls were lost");
            helper.assertTrue(LayerFights.of(wither, WitherTithe.class) == fight, "a wipe ended its fight");
            helper.assertTrue(wither.getHealth() == wither.getMaxHealth(), "it did not heal on the dais");
            helper.assertTrue(wither.position().distanceTo(fight.restAt()) < 0.01, "it is not back over the dais");
            helper.assertTrue(fight.phase() == 1, "it kept its phase through a wipe");
            helper.assertTrue(!level.getBlockState(put).is(Blocks.COBBLESTONE), "a wipe left a placed block in the court");
            helper.assertTrue(fight.bossHurt(level, wither, level.damageSources().generic(), 10.0F) == 0.0F, "it could be hurt asleep on the dais");
            fight.emptied(level, wither); // a second empty spell changes nothing
            helper.assertTrue(fight.state == WitherTithe.State.RESTING && wither.isAlive(), "a second empty spell disturbed it");
            LayerFights.of(level).end(level, fight.boss);
            wither.discard();
            level.setBlockAndUpdate(dais, Blocks.AIR.defaultBlockState());
            helper.succeed();
        });
    }
}
