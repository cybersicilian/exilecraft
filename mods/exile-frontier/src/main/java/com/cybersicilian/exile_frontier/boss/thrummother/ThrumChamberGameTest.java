package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Royal Chamber, headless (docs/bosses/04-thrummother.md § GameTests, #2580): 2, a strike never targets a cell in
 * smoke, or within 2 spokes of the curtain at landing, and smoke parts the curtain (4's last clause); 5, the Fan's wind
 * doesn't move a player on honeyed wax but moves one beside it, and its cone never holds the curtain; 6, a block placed
 * in the chamber breaks at 100 ticks and drops its item; and 8's last clause, a Hollow queen's door can't be broken
 * while an arena block can't be mined at all. Each builds only the cells it needs round a queen let out by hand, its
 * chunks held for the test.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThrumChamberGameTest {
    private ThrumChamberGameTest() {
    }

    /**
     * A chamber queen at the floor: woken by hand, let out of a comb, her chunks held until the test ends. The floor
     * (1, 1, 1) is a corner of the barrier ring the runner walls the 1-block template with, two blocks high: it is
     * opened first ({@link Arena#open}), or she stands inside a barrier and every sight line from her (the Fan's
     * wind, {@code ThrumAttacks.shielded}) ends in it at once.
     */
    private static Supplier<ThrummotherEntity> chamberQueen(GameTestHelper helper, Vec3 c) {
        Arena.open(helper, new BlockPos(-1, 1, -1), new BlockPos(1, 2, 1));
        ChunkHold.around(helper.getLevel(), new ChunkPos(BlockPos.containing(c)), 2).untilEnd(helper);
        return ThrumGameTest.queen(helper, c);
    }

    private static void wake(ThrummotherEntity q) {
        q.wakeForTest();
        q.chamber().open();
        q.attacks().restart(); // nothing of her own for GAP ticks: the test runs its move
    }

    /** 2: the lit pot's column calms its spoke; a dance at a player inside it lands clear of smoke and the curtain. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "thrummother_smoke")
    public static void strikesKeepOutOfSmoke(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        BlockPos cb = BlockPos.containing(c);
        for (int spoke : RoyalChamber.POT_SPOKES) {
            level.setBlock(RoyalChamber.pot(cb, spoke), ThrumRegistry.SMOKE_POT.get().defaultBlockState(), 3);
        }
        Supplier<ThrummotherEntity> queen = chamberQueen(helper, c);
        TestPlayer target = TestPlayers.spawn(helper, c.add(ThrumDance.along(0).scale(10.0)), "smoke_target");
        int[] danced = {-1};
        helper.startSequence()
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    wake(q);
                    helper.assertTrue(ThrumChamberBlocks.SmokePot.light(level, RoyalChamber.pot(cb, 0), null), "the pot didn't light");
                    helper.assertTrue(q.chamber().smoke(target.position()), "the lit pot's column doesn't reach its player");
                    helper.assertFalse(q.chamber().smoke(c.add(ThrumDance.along(4).scale(10.0))), "an unlit pot smokes");
                    // smoke parts a standing curtain: no bees at the pot, bees four blocks further out
                    q.curtains().raise(level, 0, 1000);
                    helper.assertFalse(q.curtains().solidAt(target.position().add(0.0, 1.0, 0.0)), "the curtain fills the smoke");
                    helper.assertTrue(q.curtains().solidAt(c.add(ThrumDance.along(0).scale(14.5)).add(0.0, 1.0, 0.0)),
                            "the curtain is gone past the smoke too");
                    q.curtains().clear();
                    q.curtains().raise(level, 3, 0); // turning, three spokes on
                    helper.assertTrue(q.dance().at(level, target), "no spoke was clear to dance at");
                    danced[0] = q.dance().spoke();
                    Vec3 land = ThrumDance.landing(c, danced[0], q.dance().buzzes());
                    helper.assertTrue(danced[0] != 0, "she danced onto the smoked spoke");
                    helper.assertFalse(q.chamber().smoke(land), "the swarm will land in smoke at " + land);
                })
                .thenWaitUntil(() -> helper.assertTrue(queen.get().dance().tookTicks() >= 0, "the swarm never landed"))
                .thenExecute(() -> {
                    ThrumCurtains.Curtain curtain = queen.get().curtains().all().get(0);
                    double apart = ThrumCurtains.spokesApart(ThrumCurtains.norm(curtain.angle) / 30.0, danced[0]);
                    helper.assertTrue(apart > ThrumDance.CURTAIN_CLEAR - 0.1, "it landed " + apart + " spokes from the curtain");
                    helper.assertTrue(target.hits.isEmpty(), "a bee stung the player standing in smoke");
                })
                .thenSucceed();
    }

    /** 5: honeyed wax holds a player against the wind while the one beside it is blown; the cone misses the curtain. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "thrummother_fan")
    public static void fanSparesHoneyAndCurtain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        Vec3 held = c.add(ThrumDance.along(6).scale(6.0)), loose = c.add(ThrumDance.along(6).scale(9.0));
        level.setBlock(BlockPos.containing(held).below(), ThrumRegistry.HONEYED_WAX.get().defaultBlockState(), 3);
        level.setBlock(BlockPos.containing(loose).below(), Blocks.STONE.defaultBlockState(), 3);
        Supplier<ThrummotherEntity> queen = chamberQueen(helper, c);
        TestPlayer stuck = TestPlayers.spawn(helper, held, "honey_stuck");
        TestPlayer blown = TestPlayers.spawn(helper, loose, "honey_blown");
        helper.startSequence()
                .thenExecute(() -> {
                    wake(queen.get());
                    queen.get().attacks().fan(level, held);
                })
                .thenIdle(ThrumAttacks.FAN_TELL + 6)
                .thenExecute(() -> {
                    helper.assertTrue(queen.get().flood().holds(stuck.position()), "honeyed wax doesn't hold");
                    helper.assertTrue(stuck.getDeltaMovement().horizontalDistanceSqr() < 1.0E-8,
                            "the wind moved the player on honeyed wax: " + stuck.getDeltaMovement());
                    helper.assertTrue(blown.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4,
                            "the wind never reached the player beside the honey");
                })
                .thenWaitUntil(() -> helper.assertTrue(queen.get().attacks().fanCone() == null, "the Fan is still blowing"))
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    q.dance().stop(); // whatever she began after the first Fan: she stands at the centre for this one
                    q.charge().stop();
                    q.attacks().restart();
                    q.curtains().raise(level, 0, 0);
                    q.attacks().fan(level, held);
                })
                .thenExecuteFor(ThrumAttacks.FAN_TELL + ThrumAttacks.FAN_BLOW - 1, () -> {
                    GroundArc cone = queen.get().attacks().fanCone();
                    if (cone == null) return;
                    for (ThrumCurtains.Curtain curtain : queen.get().curtains().all()) {
                        Vec3 arm = ThrumDance.alongDegrees(curtain.angle), side = new Vec3(-arm.z, 0.0, arm.x);
                        for (double r = ThrumCurtains.INNER; r <= ThrummotherEntity.WALL; r += 1.0) {
                            for (double s = -ThrumCurtains.THICK / 2.0; s <= ThrumCurtains.THICK / 2.0; s += ThrumCurtains.THICK / 2.0) {
                                Vec3 at = c.add(arm.scale(r)).add(side.scale(s));
                                helper.assertFalse(cone.contains(at), "the Fan's cone holds the curtain at " + at);
                            }
                        }
                    }
                })
                .thenSucceed();
    }

    /** 6: a block placed in the chamber cracks, still stands at 60 ticks, and breaks at 100 with its item dropped. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "thrummother_wax")
    public static void placedBlockBreaksAtHundred(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        BlockPos at = BlockPos.containing(c).offset(3, 0, 0);
        Supplier<ThrummotherEntity> queen = chamberQueen(helper, c);
        helper.startSequence()
                .thenExecute(() -> {
                    wake(queen.get());
                    helper.assertTrue(queen.get().chamber().inside(at), "the block is not inside her chamber");
                    level.setBlock(at, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    queen.get().chamber().waxOver(level, at);
                })
                .thenIdle(ThrumChamber.CRACK + 5)
                .thenExecute(() -> helper.assertTrue(level.getBlockState(at).is(Blocks.COBBLESTONE), "it broke before 100 ticks"))
                .thenIdle(ThrumChamber.BREAK - ThrumChamber.CRACK)
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(at).isAir(), "it still stands after 100 ticks");
                    boolean dropped = !level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0),
                            e -> e.getItem().is(Items.COBBLESTONE)).isEmpty();
                    helper.assertTrue(dropped, "its item didn't drop back");
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0)).forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }

    /** 8, the door: Hollow's soft wax can't be broken while she lives, Standard's can; arena blocks never can. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "thrummother_door")
    public static void hollowKeepsTheDoorShut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        BlockPos cb = BlockPos.containing(c), wax = cb.offset(-2, -1, 0);
        level.setBlock(wax, ThrumRegistry.ROYAL_WAX.get().defaultBlockState(), 3);
        Supplier<ThrummotherEntity> queen = chamberQueen(helper, c);
        TestPlayer breaker = TestPlayers.spawn(helper, c.add(0.0, 0.0, 14.0), "door_breaker");
        helper.startSequence()
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    wake(q);
                    q.resonanceForTest(Resonance.Mode.HOLLOW);
                    q.chamber().wake(level);
                    BlockPos door = RoyalChamber.door(cb).get(4);
                    helper.assertTrue(level.getBlockState(door).is(ThrumRegistry.SOFT_WAX.get()), "the door didn't fill");
                    helper.assertTrue(cancelled(level, door, breaker), "Hollow's door broke");
                    helper.assertTrue(cancelled(level, wax, breaker), "the royal wax could be mined");
                    q.resonanceForTest(Resonance.Mode.STANDARD);
                    helper.assertFalse(cancelled(level, door, breaker), "Standard's door can't be broken");
                    q.discard();
                    helper.assertTrue(level.getBlockState(door).isAir(), "the door stayed shut after the fight");
                })
                .thenSucceed();
    }

    private static boolean cancelled(ServerLevel level, BlockPos pos, TestPlayer by) {
        return NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), by)).isCanceled();
    }
}
