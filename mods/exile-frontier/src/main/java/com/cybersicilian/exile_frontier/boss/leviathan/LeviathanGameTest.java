package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Sapper Leviathan's lever, headless (docs/bosses/13-sapper-leviathan.md § GameTests, #2999): a lunge at a target
 * beyond the reach stops on the reach line and overreaches, one inside it opens nothing; four links pop at most, two
 * blocks each, and none once the chain breaks; a retch's "outside the reach" is the same line; its parts fit the 32
 * zones a parted mob may have; and an overreach opens its seams for exactly the stretch's ticks.
 *
 * <p>Left for the Stall's slice: bait drawing a lunge with nobody near, the anchor scene's footprint, the Hollow counter
 * and the empty-vault reset, which want the hangar built round it.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LeviathanGameTest {
    private LeviathanGameTest() {
    }

    private static LeviathanChain chain() {
        LeviathanChain chain = new LeviathanChain();
        chain.anchor(new Vec3(0.5, 64.0, 0.5), new Vec3(40.0, 64.0, 0.5));
        return chain;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "leviathan_reach")
    public static void lungeStopsOnTheReachLine(GameTestHelper helper) {
        LeviathanChain chain = chain();
        double reach = LeviathanChain.CHAIN + LeviathanChain.HEAD;
        helper.assertTrue(Math.abs(chain.reach() - reach) < 1.0E-6, "the reach was " + chain.reach());
        Vec3 far = new Vec3(40.5, 64.0, 0.5);
        Vec3 stop = chain.stop(far);
        helper.assertTrue(Math.abs(LeviathanChain.distance(chain.anchor(), stop) - reach) < 1.0E-6,
                "a lunge past the reach stopped at " + LeviathanChain.distance(chain.anchor(), stop));
        helper.assertTrue(chain.overreaches(far), "a lunge past the reach did not overreach");
        helper.assertTrue(chain.stretched(stop), "its maw on the reach line is not stretched");
        Vec3 near = new Vec3(12.5, 64.0, 0.5);
        helper.assertTrue(LeviathanChain.distance(chain.stop(near), near) < 1.0E-6, "a lunge inside the reach fell short");
        helper.assertFalse(chain.overreaches(near), "a lunge inside the reach overreached");
        helper.assertFalse(chain.stretched(chain.stop(near)), "a lunge inside the reach stretched it");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "leviathan_links")
    public static void fourLinksPopAtMost(GameTestHelper helper) {
        LeviathanChain chain = chain();
        double before = chain.reach();
        for (int i = 0; i < LeviathanChain.POPS; i++) helper.assertTrue(chain.pop(), "link " + (i + 1) + " held");
        helper.assertFalse(chain.pop(), "a fifth link popped");
        helper.assertTrue(Math.abs(chain.reach() - before - LeviathanChain.POPS * LeviathanChain.POP) < 1.0E-6,
                "four pops gave " + (chain.reach() - before) + " blocks");
        Vec3 justPast = chain.anchor().add(chain.out().scale(before + 1.0));
        helper.assertTrue(chain.inside(justPast), "a spot just past the old reach is still outside after the pops");
        chain.snap();
        helper.assertFalse(chain.pop(), "a link popped on a broken chain");
        helper.assertFalse(chain.overreaches(justPast.add(chain.out().scale(40.0))), "it overreached loose");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "leviathan_parts")
    public static void partsFitAndTwinLungeStretches(GameTestHelper helper) {
        helper.assertTrue(LeviathanRig.PARTS.zones().size() <= BossParts.MAX_ZONES,
                "its parts have " + LeviathanRig.PARTS.zones().size() + " zones");
        helper.assertTrue(Integer.bitCount(LeviathanRig.ALL_SEAMS) == LeviathanRig.SEAMS, "not every seam opens");
        helper.assertTrue(Integer.bitCount(LeviathanRig.MIDDLE_SEAMS) == 6
                && (LeviathanRig.MIDDLE_SEAMS & ~LeviathanRig.ALL_SEAMS) == 0, "the twin lunge's middle six are wrong");
        helper.assertTrue(LeviathanRig.seamOf("seam_07") == 7 && LeviathanRig.seamOf("plate_07") < 0, "seam bones misread");
        Vec3 a = new Vec3(0.0, 0.0, 0.0);
        helper.assertTrue(LeviathanChain.spans(a, new Vec3(11.5, 0.0, 0.0), 12.0), "a lane run to its end did not span");
        helper.assertFalse(LeviathanChain.spans(a, new Vec3(8.0, 0.0, 0.0), 12.0), "a short lane spanned");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "leviathan_seams")
    public static void anOverreachOpensTheSeamsForItsStretch(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            SapperLeviathanEntity worm = helper.spawn(LeviathanRegistry.SAPPER_LEVIATHAN.get(), new BlockPos(1, 2, 1));
            worm.open(LeviathanRig.ALL_SEAMS, LeviathanRig.STRETCH_TICKS);
            helper.runAfterDelay(LeviathanRig.STRETCH_TICKS - 5, () -> helper.assertTrue(
                    worm.openSeams() == LeviathanRig.ALL_SEAMS, "its seams shut before the stretch ended"));
            helper.runAfterDelay(LeviathanRig.STRETCH_TICKS + 5, () -> {
                helper.assertTrue(worm.openSeams() == 0, "its seams stayed open past the stretch");
                worm.discard();
                helper.succeed();
            });
        });
    }
}
