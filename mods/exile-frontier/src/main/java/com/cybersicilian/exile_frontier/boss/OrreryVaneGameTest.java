package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Gale Orrery's vane lance (#2043, {@link OrreryLance}): the bolt lands on the player the vane locked on, and only
 * once its tell is over; a sidestep out of its line is a miss; and an Orrery whose vane is broken off has no lance.
 *
 * <p>Each test is a batch of its own: a test that passes discards every entity within a block of its small "empty"
 * structure, and the Orrery is big enough to reach into its neighbours'. Each spawns the Orrery only once every chunk
 * round it ticks entities ({@link Arena#whenLoaded}, as {@link OrreryRingsGameTest} does, #2090): the 1-block template
 * forces only its own chunk, so in a run whose origin falls within three blocks of a chunk's edge the Orrery stood in
 * an unforced chunk, never ticked and never posed ("no pose for the vane" in one run and not the next). Each then
 * waits for the Orrery's first tick, which builds its hitboxes and poses. Out of a thunderstorm the Orrery climbs away,
 * but the lance's line is fixed when the vane locks on, so it flies from where it was aimed.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrreryVaneGameTest {
    private OrreryVaneGameTest() {
    }

    /**
     * An Orrery ten blocks up, and a player on a stone floor eight blocks out from under it, handed to {@code body}
     * once the chunks under both tick entities.
     */
    private static void setUp(GameTestHelper helper, String name, BiConsumer<GaleOrreryEntity, TestPlayer> body) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, 0), new BlockPos(7, 0, 15), () -> {
            for (int x = -1; x <= 7; x++) {
                for (int z = 7; z <= 15; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
            GaleOrreryEntity orrery = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 12, 3));
            TestEnd.then(helper, orrery::discard);
            body.accept(orrery, TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 11))), name));
        });
    }

    private static void ready(GameTestHelper helper, GaleOrreryEntity orrery) {
        helper.assertTrue(orrery.lance().hub() != null, "no pose for the vane");
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "orrery_vane_lance")
    public static void lanceLandsOnWhoItLocksOn(GameTestHelper helper) {
        setUp(helper, "vane_lance", (orrery, player) ->
                helper.startSequence().thenWaitUntil(() -> ready(helper, orrery)).thenExecute(() ->
                        helper.assertTrue(orrery.lance().start(helper.getLevel(), player), "the vane would not lance"))
                        .thenExecuteAfter(OrreryLance.TELL - 3, () -> helper.assertTrue(player.hits.isEmpty(),
                                "hit " + player.hits.size() + " times before the lance's tell was over"))
                        .thenWaitUntil(() -> {
                            helper.assertFalse(player.hits.isEmpty(), "the lance missed the player it locked on");
                            helper.assertTrue(player.hits.get(0).getEntity() == orrery, "hit by " + player.hits.get(0));
                        }).thenSucceed());
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "orrery_vane_dodge")
    public static void sidestepDodgesTheLance(GameTestHelper helper) {
        setUp(helper, "vane_dodge", (orrery, player) ->
                helper.startSequence().thenWaitUntil(() -> ready(helper, orrery)).thenExecute(() -> {
                    helper.assertTrue(orrery.lance().start(helper.getLevel(), player), "the vane would not lance");
                    player.setPos(player.getX() + 3.0, player.getY(), player.getZ()); // three blocks across its line
                }).thenExecuteAfter(OrreryLance.TELL + 5, () -> helper.assertTrue(player.hits.isEmpty(),
                        "the lance hit a player who had stepped out of its line")).thenSucceed());
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "orrery_vane_broken")
    public static void brokenVaneHasNoLance(GameTestHelper helper) {
        setUp(helper, "vane_broken", (orrery, player) ->
                helper.startSequence().thenWaitUntil(() -> ready(helper, orrery)).thenExecute(() -> {
                    orrery.parts().shatter(GaleOrreryEntity.VANE_PART, true);
                    helper.assertFalse(orrery.lance().start(helper.getLevel(), player), "lanced with its vane broken off");
                }).thenSucceed());
    }
}
