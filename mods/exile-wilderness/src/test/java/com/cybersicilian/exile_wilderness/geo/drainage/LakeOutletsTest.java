package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LakeOutletsTest {
    /**
     * Low ground round sea level (63) where a basin's way out steps over a rim cell and back into the same basin, as
     * seed 2027's real reading did (#1579): '#' ground at 66, 'r' a rim at 64, '.' low ground at 63, 'w' sea-level water
     * at 61, '~' the sea. Found by search; before the fix four cells drained round in a loop and the plan failed.
     */
    private static final String[] STEP_OUT_AND_BACK = {
            "~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~#r#.r#~~~~~~~",
            "~~~~~rrrw##r#r#~~~~~",
            "~~~~######.rrrrr~~~~",
            "~~~##w###.#w##rrr~~~",
            "~~~.w##w##r.r.#wr~~~",
            "~~ww.#r#wr.#rr.rrr~~",
            "~~w##rww###.w##wr#~~",
            "~~r###r##.#.w#r.#r~~",
            "~~wr##.#.ww#.#....~~",
            "~~rr###.r.##wrw###~~",
            "~~#w##r#r#rw#rrr#r~~",
            "~~~rrw####.r.rrrw~~~",
            "~~~##w#rrrr##r#..~~~",
            "~~~~wwr#.wr#.rw#~~~~",
            "~~~~~#wr##.w#.#~~~~~",
            "~~~~~~~w.r#wr~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~"};

    @Test
    void aWayOutThatStepsOutOfItsBasinAndBackStillReachesTheSea() {
        DrainageGrid g = DrainageGrid.around(128, 16, 63, 2);
        assertEquals(STEP_OUT_AND_BACK.length, g.size());
        for (int j = 0; j < g.size(); j++) {
            for (int i = 0; i < g.size(); i++) {
                int k = g.index(i, j);
                g.surface()[k] = g.sink(k) ? 40 : switch (STEP_OUT_AND_BACK[j].charAt(i)) {
                    case '#' -> 66;
                    case 'r' -> 64;
                    case '.' -> 63;
                    case 'w' -> 61;
                    default -> 40;
                };
            }
        }
        DrainagePlan plan = DrainagePlan.solve(g, null, DrainageTest.config(6, 4));
        for (int k = 0; k < g.cells(); k++) {
            int steps = 0;
            for (int c = k; c >= 0; c = plan.parent(c)) {
                assertTrue(++steps <= g.cells(), "cell " + k + " drains round in a loop");
            }
        }
    }
}
