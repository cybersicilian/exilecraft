package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TabRailTest {
    @Test void compactUsesTheUnusedHeightAndWideKeepsTheHinge() {
        assertTrue(TabRail.fit(7,320,240).horizontal());
        assertFalse(TabRail.fit(7,1280,720).horizontal());
        assertFalse(TabRail.fit(7,426,240).horizontal());
        assertFalse(TabRail.fit(0,320,240).horizontal());
        assertTrue(TabRail.fit(7,320,240).scale(320,240)>.59);
    }

    @Test void hitRegionsNeverCrossTheCastingOrEachOther() {
        for (int width:new int[]{320,352,384,426,480,528,600,854,1920})
            for (int height:new int[]{240,272,320,330,480,720,1024}) for (int keys=0;keys<=12;keys++) {
                var rail=TabRail.fit(keys,width,height);
                double scale=rail.scale(width,height);
                assertTrue(scale*(InstrumentBook.WIDTH+rail.extraX())<=width-3.99);
                assertTrue(scale*(InstrumentBook.HEIGHT+rail.extraY())<=height-3.99);
                for(int i=0;i<keys;i++) {
                    var a=rail.key(i);
                    assertTrue(a.w()*scale>=31 && a.h()*scale>=11.5);
                    assertTrue(a.end()<=0 || a.bottom()<=0);
                    assertTrue(a.x()>=-rail.extraX() && a.y()>=-rail.extraY());
                    assertTrue(a.end()<=InstrumentBook.WIDTH && a.bottom()<=InstrumentBook.HEIGHT);
                    for(int j=0;j<i;j++) {
                        var b=rail.key(j);
                        assertTrue(a.end()<=b.x() || a.x()>=b.end() || a.bottom()<=b.y() || a.y()>=b.bottom());
                    }
                }
            }
    }
}
