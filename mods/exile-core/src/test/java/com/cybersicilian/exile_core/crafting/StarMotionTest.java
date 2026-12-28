package com.cybersicilian.exile_core.crafting;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class StarMotionTest {
    private record Light(double x, double y, double z, double size) {}

    private static List<Light> pose(StarMotion motion, double seconds) {
        List<Light> lights = new ArrayList<>();
        motion.draw(seconds,(x,y,z,s) -> lights.add(new Light(x,y,z,s)));
        return lights;
    }

    @Test void everyStarHasItsOwnColorAndMotion() {
        var colors = new HashSet<Integer>();
        var shapes = new HashSet<List<Light>>();
        for (var motion : StarMotion.values()) {
            assertEquals(255,motion.color>>>24);
            assertTrue(colors.add(motion.color));
            var first = pose(motion,0);
            if (motion==StarMotion.GOLD) {
                assertTrue(first.isEmpty());
                continue;
            }
            assertTrue(shapes.add(first));
            assertNotEquals(first,pose(motion,.071));
            for (int i=0; i<240; i++) {
                var frame = pose(motion,i/20.);
                assertTrue(frame.size()<=120);
                assertTrue(frame.stream().anyMatch(p -> p.size>.01));
                for (var p : frame) {
                    assertTrue(Math.hypot(p.x,p.z)<=1.35 && p.y>=0 && p.y<=2 && p.size>=0 && p.size<=.12);
                }
            }
        }
        assertEquals(6,shapes.size());
    }
}
