package com.cybersicilian.exile.rules.sky;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.Geo;
import org.junit.jupiter.api.Test;

/** Moss keeps to the side the noon sun is not on (#1785), by the same sky the game draws. */
class ShadedSideTest {
    private static final Geo.Frame FRAME = new Geo.Frame(10_019, 63);

    /** The sun at its highest over a day at an equinox stands opposite the shaded side, in both hemispheres. */
    @Test
    void theNoonSunStandsOppositeTheShadedSide() {
        SkyCalibration c = SkyCalibration.FALL;
        for (double[] at : new double[][] {{0, 2500}, {1800, -1500}, {-2400, 300}, {7000, 2000}, {-500, -7600}}) {
            Geo.Position p = Geo.at(FRAME, at[0], 0, at[1]);
            Dir best = null;
            for (int t = 0; t < 24000; t += 20) {
                Dir sun = Sky.view(c, t, c.springEquinox(), p.latitude(), p.longitude()).sun();
                if (best == null || sun.y() > best.y()) best = sun;
            }
            ShadedSide side = ShadedSide.at(c, FRAME, at[0], at[1]);
            assertTrue(best.horizontal().dot(side.dir()) < -0.97, at[0] + " " + at[1] + ": noon sun " + best + " shade " + side);
        }
    }

    @Test
    void theSidesDifferLessTowardTheEquator() {
        assertEquals(1, ShadedSide.at(SkyCalibration.FALL, FRAME, 0, 1500).weight(), 1e-9);
        assertEquals(0, ShadedSide.at(SkyCalibration.FALL, FRAME, 0, 10_019 / 2.0).weight(), 1e-6);
    }
}
