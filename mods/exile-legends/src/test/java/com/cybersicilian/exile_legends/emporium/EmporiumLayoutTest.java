package com.cybersicilian.exile_legends.emporium;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmporiumLayoutTest {
    @Test
    void everyTrayMapsBackToItsOwnOfferAcrossItsEntireBrassRim() {
        var centres = new HashSet<String>();
        for (int i = 0; i < EmporiumLayout.PADS; i++) {
            double x = EmporiumLayout.x(i), z = EmporiumLayout.z(i);
            assertTrue(centres.add(x + "," + z));
            for (double dx : new double[]{-.62,0,.62}) {
                if (i < EmporiumLayout.FRONT) assertEquals(i, EmporiumLayout.nearest(x+dx,z));
                else assertEquals(i, EmporiumLayout.nearest(x,z+dx));
            }
        }
        for (int x = 0; x < 2; x++) assertEquals(-1, EmporiumLayout.nearest(x,-1));
        assertEquals(-1, EmporiumLayout.nearest(.5,-1));
        assertEquals(-1, EmporiumLayout.nearest(11,5.2));
    }

    @Test
    void theCrownIsCentredAndTheMountsDoNotOverlap() {
        assertEquals(.5, EmporiumLayout.frame(2));
        for (int i = 1; i < EmporiumLayout.CASES; i++)
            assertTrue(EmporiumLayout.frame(i) - EmporiumLayout.frame(i - 1) > 1.6);
    }
}
