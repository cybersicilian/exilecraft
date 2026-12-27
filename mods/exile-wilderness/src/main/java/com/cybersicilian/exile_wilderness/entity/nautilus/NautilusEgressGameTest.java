package com.cybersicilian.exile_wilderness.entity.nautilus;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Executes the search itself; world collision and dismount behavior need entity tests. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class NautilusEgressGameTest {
    private NautilusEgressGameTest() {}

    @GameTest(template = "empty")
    public static void boundedSearchFailsClosed(GameTestHelper h) {
        int[] visited = {0};
        var none = NautilusEgress.find(offset -> { visited[0]++; return false; });
        h.assertTrue(none.isEmpty() && visited[0] == 288, "blocked egress must not pick an unchecked fallback");
        var target = new NautilusEgress.Offset(4, -1, 4);
        var found = NautilusEgress.find(target::equals);
        h.assertTrue(found.isPresent() && found.get().equals(target), "search reaches a later safe candidate");
        h.succeed();
    }
}
