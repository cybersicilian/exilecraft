package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Prism's beam rules (#3101), headless and without the Choir: a pane set facing the beam's singer sends it home,
 * returned; a pane met from behind stops it; a pane turned a quarter sends it on, not home.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PrismBeamGameTest {
    private PrismBeamGameTest() {
    }

    @GameTest(template = "empty", batch = "prism_beam")
    public static void paneFacingTheSingerReturnsTheBeam(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        Vec3 singer = Vec3.atBottomCenterOf(at).add(0.0, LightBeam.PANE_UP, 6.0); // six blocks south, at pane height
        LightBeam.End home = trace(helper, at, 0, singer);   // faces south, at the singer
        LightBeam.End back = trace(helper, at, 8, singer);   // faces north: the beam meets its back
        LightBeam.End aside = trace(helper, at, 4, singer);  // faces west: the beam goes on
        helper.assertTrue(home == LightBeam.End.RETURNED, "a pane facing the singer did not return the beam: " + home);
        helper.assertTrue(back == LightBeam.End.STOPPED, "a pane's back did not stop the beam: " + back);
        helper.assertTrue(aside != LightBeam.End.RETURNED, "a pane turned aside returned the beam");
        helper.succeed();
    }

    /** #3199: a fogged pane drinks the beam even when it faces home; the echo bell's toll misses a jumper. */
    @GameTest(template = "empty", batch = "prism_beam")
    public static void foggedPaneReturnsNothing(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        Vec3 singer = Vec3.atBottomCenterOf(at).add(0.0, LightBeam.PANE_UP, 6.0);
        helper.getLevel().setBlock(at, PrismRegistry.CHOIR_MIRROR.get().defaultBlockState()
                .setValue(ChoirMirrorBlock.BEARING, 0), 3);
        PrismBelfry.fog(helper.getLevel(), at, true);
        Vec3 pane = Vec3.atBottomCenterOf(at).add(0.0, LightBeam.PANE_UP, 0.0);
        LightBeam.End fogged = LightBeam.trace(helper.getLevel(), singer, pane, singer, at.getY()).end();
        PrismBelfry.fog(helper.getLevel(), at, false);
        LightBeam.End clear = LightBeam.trace(helper.getLevel(), singer, pane, singer, at.getY()).end();
        helper.assertTrue(fogged == LightBeam.End.STOPPED, "a fogged pane did not absorb the beam: " + fogged);
        helper.assertTrue(clear == LightBeam.End.RETURNED, "a cleared pane did not return the beam: " + clear);
        helper.assertTrue(EchoBellEntity.caught(true, new Vec3(3.0, 0.0, 0.0)), "the toll missed a grounded player");
        helper.assertTrue(!EchoBellEntity.caught(false, new Vec3(1.0, 0.0, 0.0)), "the toll caught a jumper");
        helper.assertTrue(!EchoBellEntity.caught(true, new Vec3(4.5, 0.0, 0.0)), "the toll reached past its ring");
        helper.assertTrue(PrismChoirSong.bellCap(1) == 1 && PrismChoirSong.bellCap(4) == 3
                && PrismChoirSong.bellCap(8) == 5, "the echo bell cap is not 1, 3 and 5");
        helper.succeed();
    }

    private static LightBeam.End trace(GameTestHelper helper, BlockPos at, int bearing, Vec3 singer) {
        helper.getLevel().setBlock(at, PrismRegistry.CHOIR_MIRROR.get().defaultBlockState()
                .setValue(ChoirMirrorBlock.BEARING, bearing), 3);
        Vec3 pane = Vec3.atBottomCenterOf(at).add(0.0, LightBeam.PANE_UP, 0.0);
        return LightBeam.trace(helper.getLevel(), singer, pane, singer, at.getY()).end();
    }
}
