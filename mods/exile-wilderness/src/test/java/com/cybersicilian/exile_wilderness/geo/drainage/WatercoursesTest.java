package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.WaterBody;
import org.junit.jupiter.api.Test;

class WatercoursesTest {
    private static Channel cone() {
        return new Channel(DrainagePlan.solve(DrainageTest.grid(400, 16, DrainageTest::cone), null,
                DrainageTest.config(6, 12)), 42);
    }

    @Test
    void everyStreamCellIsOnOneCourseThatTheBiggerBranchKeeps() {
        Channel ch = cone();
        DrainagePlan plan = ch.plan();
        Watercourses w = Watercourses.of(ch, 1e9);
        int streams = 0;
        for (int c = 0; c < plan.grid().cells(); c++) {
            if (!plan.wet(c)) {
                continue;
            }
            streams++;
            Watercourses.Ref r = w.of(c);
            assertNotNull(r, "a stream cell with no course: " + c);
            assertEquals(WaterBody.Kind.STREAM, r.kind());
            int[] cells = w.cells(r.id());
            assertEquals(r.id(), cells[0], "a course is listed from its end");
            for (int k = 1; k < cells.length; k++) {
                assertEquals(cells[k - 1], plan.parent(cells[k]), "a course runs cell to cell downstream");
            }
            // Where it joins another course, it is the smaller branch.
            int p = plan.parent(r.id());
            Watercourses.Ref down = p >= 0 ? w.of(p) : null;
            if (down != null) {
                assertTrue(down.id() != r.id(), "a course ends where it joins another");
                for (int k : w.cells(down.id())) {
                    if (plan.parent(k) == p) {
                        assertTrue(plan.catchment(k) >= plan.catchment(r.id()), "the bigger branch keeps the course");
                    }
                }
            }
        }
        assertTrue(streams > 0);
    }

    @Test
    void aCourseThatGathersEnoughIsARiver() {
        Channel ch = cone();
        float biggest = 0;
        Watercourses all = Watercourses.of(ch, 1e9);
        for (int c = 0; c < ch.plan().grid().cells(); c++) {
            if (all.of(c) != null) {
                biggest = Math.max(biggest, ch.plan().catchment(all.of(c).id()));
            }
        }
        Watercourses w = Watercourses.of(ch, biggest);
        boolean river = false;
        boolean stream = false;
        for (int c = 0; c < ch.plan().grid().cells(); c++) {
            Watercourses.Ref r = w.of(c);
            if (r != null) {
                boolean big = ch.plan().catchment(r.id()) >= biggest;
                assertEquals(big ? WaterBody.Kind.RIVER : WaterBody.Kind.STREAM, r.kind());
                river |= big;
                stream |= !big;
            }
        }
        assertTrue(river && stream, "the cone has both");
    }

    @Test
    void aStreamColumnNamesItsCourseAndRunsDownstream() {
        Channel ch = cone();
        Watercourses w = Watercourses.of(ch, 1e9);
        Channel.Columns cols = ch.paint(-300, -300, 600, 600);
        int stream = 0;
        int outward = 0;
        for (int k = 0; k < cols.level.length; k++) {
            if (cols.level[k] == DrainagePlan.DRY || cols.flow[k] < 0) {
                continue;
            }
            int x = cols.x0 + k % cols.w;
            int z = cols.z0 + k / cols.w;
            stream++;
            double a = cols.flow[k] * 2 * Math.PI / Channel.HEADINGS;
            if (Math.cos(a) * x + Math.sin(a) * z > 0) {
                outward++; // a cone's streams run outward, down to the sea
            }
            if (stream % 97 == 0) {
                Watercourses.Ref r = w.at(x, z, 0);
                assertNotNull(r, "stream water with no course at " + x + " " + z);
                assertEquals(w.of(cols.owner[k]), r);
            }
        }
        assertTrue(stream > 100);
        assertTrue(outward > stream * 0.9, outward + " of " + stream + " stream columns run outward");
        assertNull(w.at(0, 0, 2), "the cone's top is dry");
    }

    @Test
    void aCraterLakeIsOneBodyAndItsOutflowAnother() {
        Channel ch = new Channel(DrainagePlan.solve(DrainageTest.grid(400, 16, DrainageTest::crater), null,
                DrainageTest.config(4, 40)), 42);
        Watercourses w = Watercourses.of(ch, 1e9);
        DrainageGrid g = ch.plan().grid();
        Watercourses.Ref middle = w.of(g.index(g.cellOf(0), g.cellOf(0)));
        assertNotNull(middle);
        assertEquals(WaterBody.Kind.LAKE, middle.kind());
        assertEquals(middle, w.of(g.index(g.cellOf(40), g.cellOf(-40))), "one lake across the bowl");
        Watercourses.Shape lake = w.shape(middle);
        assertTrue(lake.length() > 100);
        boolean outflow = false;
        for (int c = 0; c < g.cells(); c++) {
            Watercourses.Ref r = w.of(c);
            if (r != null && r.kind() != WaterBody.Kind.LAKE) {
                outflow = true;
                Watercourses.Shape s = w.shape(r);
                assertTrue(s.length() > 0);
                for (int k = 1; k < s.xs().length; k++) {
                    double d = Math.hypot(s.xs()[k] - s.xs()[k - 1], s.zs()[k] - s.zs()[k - 1]);
                    assertTrue(d <= Watercourses.STEP + 2, "points along a course are a step apart, not " + d);
                }
            }
        }
        assertTrue(outflow, "the lake spills out over its rim");
    }
}
