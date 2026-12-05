package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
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
 * structure, and the Orrery is big enough to reach into its neighbours'. Each waits for the Orrery's first tick, which
 * builds its hitboxes and poses. Out of a thunderstorm the Orrery climbs away, but the lance's line is fixed when the
 * vane locks on, so it flies from where it was aimed.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrreryVaneGameTest {
    private OrreryVaneGameTest() {
    }

    /** An Orrery ten blocks up, and a player on a stone floor eight blocks out from under it. */
    private static TestPlayer setUp(GameTestHelper helper, GaleOrreryEntity[] orrery, String name) {
        for (int x = -1; x <= 7; x++) {
            for (int z = 7; z <= 15; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        orrery[0] = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(3, 12, 3));
        TestEnd.then(helper, orrery[0]::discard);
        return TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 11))), name);
    }

    private static void ready(GameTestHelper helper, GaleOrreryEntity orrery) {
        helper.assertTrue(orrery.lance().hub() != null, "no pose for the vane");
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "orrery_vane_lance")
    public static void lanceLandsOnWhoItLocksOn(GameTestHelper helper) {
        GaleOrreryEntity[] orrery = new GaleOrreryEntity[1];
        TestPlayer player = setUp(helper, orrery, "vane_lance");
        helper.startSequence().thenWaitUntil(() -> ready(helper, orrery[0])).thenExecute(() ->
                helper.assertTrue(orrery[0].lance().start(helper.getLevel(), player), "the vane would not lance"))
                .thenExecuteAfter(OrreryLance.TELL - 3, () -> helper.assertTrue(player.hits.isEmpty(),
                        "hit " + player.hits.size() + " times before the lance's tell was over"))
                .thenWaitUntil(() -> {
                    helper.assertFalse(player.hits.isEmpty(), "the lance missed the player it locked on");
                    helper.assertTrue(player.hits.get(0).getEntity() == orrery[0], "hit by " + player.hits.get(0));
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "orrery_vane_dodge")
    public static void sidestepDodgesTheLance(GameTestHelper helper) {
        GaleOrreryEntity[] orrery = new GaleOrreryEntity[1];
        TestPlayer player = setUp(helper, orrery, "vane_dodge");
        helper.startSequence().thenWaitUntil(() -> ready(helper, orrery[0])).thenExecute(() -> {
            helper.assertTrue(orrery[0].lance().start(helper.getLevel(), player), "the vane would not lance");
            player.setPos(player.getX() + 3.0, player.getY(), player.getZ()); // three blocks across its line
        }).thenExecuteAfter(OrreryLance.TELL + 5, () -> helper.assertTrue(player.hits.isEmpty(),
                "the lance hit a player who had stepped out of its line")).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "orrery_vane_broken")
    public static void brokenVaneHasNoLance(GameTestHelper helper) {
        GaleOrreryEntity[] orrery = new GaleOrreryEntity[1];
        TestPlayer player = setUp(helper, orrery, "vane_broken");
        helper.startSequence().thenWaitUntil(() -> ready(helper, orrery[0])).thenExecute(() -> {
            orrery[0].parts().shatter(GaleOrreryEntity.VANE_PART, true);
            helper.assertFalse(orrery[0].lance().start(helper.getLevel(), player), "lanced with its vane broken off");
        }).thenSucceed();
    }
}
