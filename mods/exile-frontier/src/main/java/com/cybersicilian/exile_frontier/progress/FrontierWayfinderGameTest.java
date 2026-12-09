package com.cybersicilian.exile_frontier.progress;

import com.cybersicilian.exile_core.progress.WayfinderGameTest;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Exile Core's Wayfinder tests over the tabs this server loads, which add Frontier's Acts 1-3 to Landfall: a player who
 * only does what the Wayfinder names opens each act in turn and finishes its required nodes, and every node shows.
 * Nodes needing mods this server lacks are dropped as in a pack without them.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FrontierWayfinderGameTest {
    private FrontierWayfinderGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void followingTheWayfinderOpensActsOneToThree(GameTestHelper h) {
        WayfinderGameTest.followingTheWayfinderFinishesEveryAct(h);
    }

    @GameTest(template = "empty")
    public static void everyActNodeShowsInTheTree(GameTestHelper h) {
        WayfinderGameTest.everyLoadedNodeShowsInTheTree(h);
    }
}
