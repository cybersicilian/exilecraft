package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.SpinePath;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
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
 * <p>With the Stall: the body trails its head's path and "stretched" is the path's span; the hangar is read from its
 * feed chute whichever way it was turned, its anchor 65 east and its reach line on the gouge ring; the coil's gap closes
 * as it goes; a louse's crust makes a bare segment a plate again. The whole fight in the placed hangar (bait with
 * nobody near, the slab's footprint, the Hollow counter, the empty-vault reset) is a play check: it wants the worm run
 * for minutes in the generated structure.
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

    @GameTest(template = "empty", timeoutTicks = 20, batch = "leviathan_spine")
    public static void theBodyTrailsWhereTheHeadWent(GameTestHelper helper) {
        SpinePath spine = new SpinePath(0.5, 44.0);
        spine.lay(new Vec3(0.0, 64.0, 0.0), new Vec3(-1.0, 0.0, 0.0), false);
        helper.assertTrue(spine.stretched(40.0, LeviathanChain.STRETCHED), "a body laid out straight is not stretched");
        helper.assertTrue(spine.at(10.0).distanceTo(new Vec3(-10.0, 64.0, 0.0)) < 1.0E-6, "ten back was " + spine.at(10.0));
        for (int i = 1; i <= 80; i++) spine.advance(new Vec3(0.0, 64.0, i * 0.5), i > 40); // it turns hard left for 40 blocks
        helper.assertTrue(spine.at(10.0).distanceTo(new Vec3(0.0, 64.0, 30.0)) < 0.51, "ten back after the turn was " + spine.at(10.0));
        helper.assertTrue(Math.abs(spine.yaw(10.0)) < 1.0, "its heading ten back was " + spine.yaw(10.0));
        helper.assertTrue(spine.under(5.0) && !spine.under(30.0), "the burrow flag did not ride the path");
        helper.assertTrue(spine.stretched(38.0, LeviathanChain.STRETCHED), "forty blocks straight behind the head are not stretched");
        for (int i = 1; i <= 40; i++) spine.advance(new Vec3(i * 0.5, 64.0, 40.0), false); // then right again: a bend
        helper.assertFalse(spine.stretched(40.0, LeviathanChain.STRETCHED), "a bent body counted as stretched");
        helper.assertTrue(LeviathanRig.arcOf("plate_00") < LeviathanRig.arcOf("seam_00")
                && LeviathanRig.arcOf("seam_00") < LeviathanRig.arcOf("plate_01") && LeviathanRig.arcOf("head") < 0.0
                && LeviathanRig.arcOf("tail") <= SapperLeviathanEntity.BODY, "its bones are out of order on the path");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "leviathan_stall")
    public static void theStallIsReadFromItsChute(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        for (net.minecraft.core.Direction east : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            helper.getLevel().setBlockAndUpdate(at, LeviathanRegistry.FEED_CHUTE.get().defaultBlockState()
                    .setValue(FeedChuteBlock.FACING, east));
            LeviathanStall stall = LeviathanStall.at(helper.getLevel(), at);
            helper.assertTrue(stall != null, "no Stall read from a chute facing " + east);
            helper.assertTrue(stall.cell(0, LeviathanStall.CHUTE_Y, LeviathanStall.MID).equals(at), "the chute is not its own cell");
            BlockPos far = stall.cell(LeviathanStall.LONG + 1, LeviathanStall.CHUTE_Y, LeviathanStall.MID);
            helper.assertTrue(far.equals(at.relative(east, LeviathanStall.LONG + 1)), "the east wall is not " + east + " of the chute");
            Vec3 anchor = stall.anchor();
            Vec3 plan = stall.plan(anchor);
            helper.assertTrue(Math.abs(plan.x - (LeviathanStall.LONG + 1)) < 1.0E-6 && Math.abs(plan.y - LeviathanStall.YARD) < 1.0E-6
                    && Math.abs(plan.z - (LeviathanStall.MID + 0.5)) < 1.0E-6, "the anchor read back as " + plan);
            helper.assertTrue(stall.inVault(anchor.add(stall.yardward().scale(30.0))), "the yard is not in the vault");
            helper.assertFalse(stall.inVault(anchor.subtract(stall.yardward().scale(6.0))), "the bore counts as the vault");
            Vec3 line = anchor.add(stall.yardward().scale(LeviathanStall.GOUGE));
            Vec3 on = stall.plan(line);
            helper.assertTrue(LeviathanStall.gouged((int) Math.floor(on.x), (int) Math.floor(on.z)), "the reach line is off the gouge ring");
        }
        helper.getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        helper.assertTrue(LeviathanStall.at(helper.getLevel(), at) == null, "a Stall was read from thin air");
        helper.assertTrue(LeviathanStall.yard(30, 20) && !LeviathanStall.yard(3, 20) && !LeviathanStall.yard(30, 2),
                "the walkway and the yard are confused");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "leviathan_coil")
    public static void theCoilsGapClosesAsItGoes(GameTestHelper helper) {
        helper.assertTrue(LeviathanLoose.gapHalf(0) == LeviathanLoose.GAP, "the gap opened at " + LeviathanLoose.gapHalf(0));
        helper.assertTrue(LeviathanLoose.gapHalf(LeviathanRig.COIL_TELL) == 0.0, "the gap never closed");
        helper.assertTrue(LeviathanLoose.gapHalf(20) < LeviathanLoose.gapHalf(10), "the gap did not narrow");
        helper.assertTrue(LeviathanLoose.inGap(180.0, 0) && LeviathanLoose.inGap(-170.0, 0), "the tail end is not the gap");
        helper.assertFalse(LeviathanLoose.inGap(0.0, 0), "the head's side of the ring is open");
        helper.assertFalse(LeviathanLoose.inGap(180.0, LeviathanRig.COIL_TELL), "the gap is open when the coil lands");
        helper.succeed();
    }

    /**
     * The worm's path is laid on its first tick ({@code SapperLeviathanEntity.tick}); before it a broken plate's place
     * on the path is the world's origin, far past any louse's reach, so the test waits for that tick.
     */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "leviathan_lice")
    public static void aLouseCrustsABareSegmentOver(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> {
            SapperLeviathanEntity worm = helper.spawn(LeviathanRegistry.SAPPER_LEVIATHAN.get(), new BlockPos(1, 2, 1));
            TestEnd.then(helper, worm::discard);
            String plate = LeviathanRig.plate(3);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(worm.spine().empty(), "the worm has not ticked: no path laid"))
                    .thenExecute(() -> {
                        worm.parts().shatter(plate, true);
                        helper.assertTrue(worm.parts().broken(plate), "the plate did not break");
                        helper.assertTrue(worm.barePlateNear(worm.position(), 64.0) == 3, "the bare segment was not found");
                        worm.crust(3);
                        helper.assertFalse(worm.parts().broken(plate), "a crusted segment is still bare");
                        helper.assertTrue(worm.barePlateNear(worm.position(), 64.0) < 0, "a whole worm has a bare segment");
                    })
                    .thenSucceed();
        });
    }
}
