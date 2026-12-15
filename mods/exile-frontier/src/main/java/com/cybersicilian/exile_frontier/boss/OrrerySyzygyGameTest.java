package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Gale Orrery's syzygy (#2165, {@link OrrerySyzygy}) strikes only inside the lane it marks: the player it lined up
 * on is struck, and nobody standing just off the lane's edge, just past its far end, or just behind where it starts.
 * Its lane runs from its ground along +x through the marked player, so the others stand where the old hit (which ran
 * {@link OrrerySyzygy#HALF} past both ends) would have reached them.
 *
 * <p>A batch of its own, the Orrery spawned once every chunk round it ticks entities ({@link Arena#whenLoaded}), as in
 * {@link OrreryRingsGameTest}. Test players are never ticked, so its gusts' shoves don't move them; only the crown's
 * blows (a mob attack dealt by the Orrery itself) at the discharge are counted.
 *
 * <p>The Orrery fights only under a thunderstorm: out of one it climbs away, ticks none of its moves (so the syzygy's
 * clock never leaves its charge) and is gone in 100 ticks. The test brings the storm over it ({@link Sky}) and clears
 * it at its end. The syzygy's clock also runs only while the Orrery has a target, so the strike is started once it has
 * one. The blows counted "before" are those up to the last tick of the charge: the discharge lands in the Orrery's own
 * tick, before its clock says the charge is over, so a count taken once it is over already holds the strike.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrrerySyzygyGameTest {
    private OrrerySyzygyGameTest() {
    }

    /** How far round the Orrery its lane and its planets reach, in blocks, for the chunks forced under it. */
    private static final int SPAN = 28;

    @GameTest(template = "empty", timeoutTicks = 600, batch = "orrery_syzygy_lane")
    public static void syzygyStrikesOnlyInsideItsLane(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(3 - SPAN, 0, 3 - SPAN), new BlockPos(3 + SPAN, 0, 3 + SPAN), () -> {
            ServerLevel level = helper.getLevel();
            BlockPos under = helper.absolutePos(new BlockPos(3, 2, 3));
            Sky.summonThunder(level, under);
            if (!Sky.local(level)) { // vanilla's sky fades a summoned storm in over ticks; the Orrery reads it at once
                level.setRainLevel(1.0F);
                level.setThunderLevel(1.0F);
            }
            TestEnd.then(helper, () -> {
                Sky.clearStorms(level, under);
                if (!Sky.local(level)) {
                    level.setRainLevel(0.0F);
                    level.setThunderLevel(0.0F);
                }
            });
            GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 2, 3));
            TestEnd.then(helper, () -> {
                helper.getLevel().getEntitiesOfClass(OrreryPlanetEntity.class, orrery.getBoundingBox().inflate(SPAN))
                        .forEach(Entity::discard);
                orrery.discard();
            });
            lane(helper, orrery);
        });
    }

    private static void lane(GameTestHelper helper, GaleOrreryEntity orrery) {
        Vec3 near = orrery.position();
        TestPlayer marked = TestPlayers.spawn(helper, near, "syzygy_marked");
        TestPlayer aside = TestPlayers.spawn(helper, near, "syzygy_aside");
        TestPlayer past = TestPlayers.spawn(helper, near, "syzygy_past");
        TestPlayer behind = TestPlayers.spawn(helper, near, "syzygy_behind");
        TestPlayer[] all = {marked, aside, past, behind};
        int[] before = new int[all.length];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(orrery.tickCount > 0, "the Orrery has not ticked");
                    helper.assertTrue(Sky.thunderingAt(helper.getLevel(), orrery.blockPosition()), "no thunderstorm over the Orrery");
                })
                // Stand them round its ground and start the great strike on the marked player, once it may.
                .thenWaitUntil(() -> {
                    Vec3 g = orrery.course().ground();
                    place(marked, g.add(8.0, 0.0, 0.0));
                    place(aside, g.add(8.0, 0.0, OrrerySyzygy.HALF + 1.5));
                    place(past, g.add(OrrerySyzygy.LONG + 1.5, 0.0, 0.0));
                    place(behind, g.add(-1.5, 0.0, 0.0));
                    helper.assertTrue(orrery.getTarget() != null && orrery.getTarget().isAlive(), "the Orrery has no target yet");
                    helper.assertTrue(orrery.syzygy().start(helper.getLevel(), marked), "the syzygy would not start");
                })
                .thenWaitUntil(() -> {
                    if (orrery.syzygy().charging()) {
                        for (int i = 0; i < all.length; i++) before[i] = crown(orrery, all[i]);
                    }
                    helper.assertFalse(orrery.syzygy().charging(), "still charging");
                })
                .thenWaitUntil(() -> helper.assertTrue(crown(orrery, marked) > before[0],
                        "the syzygy never struck the player it lined up on"))
                .thenExecute(() -> {
                    helper.assertTrue(crown(orrery, aside) == before[1], "the syzygy struck a player off its lane's edge");
                    helper.assertTrue(crown(orrery, past) == before[2], "the syzygy struck a player past its lane's end");
                    helper.assertTrue(crown(orrery, behind) == before[3], "the syzygy struck a player behind its lane");
                })
                .thenSucceed();
    }

    private static void place(TestPlayer player, Vec3 at) {
        player.moveTo(at.x, at.y, at.z);
        player.setHealth(player.getMaxHealth());
    }

    /** Blows of the Orrery itself: any it dealt directly (its planets' come from the planets). */
    private static int crown(GaleOrreryEntity orrery, TestPlayer player) {
        return (int) player.hits.stream()
                .filter(s -> s.getDirectEntity() == orrery).count();
    }
}
