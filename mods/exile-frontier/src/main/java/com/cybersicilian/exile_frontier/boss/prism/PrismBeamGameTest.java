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

    private static LightBeam.End trace(GameTestHelper helper, BlockPos at, int bearing, Vec3 singer) {
        helper.getLevel().setBlock(at, PrismRegistry.CHOIR_MIRROR.get().defaultBlockState()
                .setValue(ChoirMirrorBlock.BEARING, bearing), 3);
        Vec3 pane = Vec3.atBottomCenterOf(at).add(0.0, LightBeam.PANE_UP, 0.0);
        return LightBeam.trace(helper.getLevel(), singer, pane, singer, at.getY()).end();
    }
}
