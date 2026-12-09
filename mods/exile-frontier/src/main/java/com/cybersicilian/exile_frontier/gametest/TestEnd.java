package com.cybersicilian.exile_frontier.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;

/**
 * Cleanup that runs when a GameTest ends, whether it passed, failed or timed out (#2006). A test's own last step
 * never runs once an assertion fails, so anything it put in the level stays there for the tests after it. Players are
 * the worst case: a passing neighbour's {@code succeed()} discards every entity near its structure except players.
 */
public final class TestEnd {
    private TestEnd() {
    }

    /** Runs {@code cleanup} once, when the test ends. */
    public static void then(GameTestHelper helper, Runnable cleanup) {
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                cleanup.run();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                cleanup.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo fresh, GameTestRunner runner) {
            }
        });
    }
}
