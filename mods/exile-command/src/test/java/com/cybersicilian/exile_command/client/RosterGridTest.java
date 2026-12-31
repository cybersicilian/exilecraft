package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile_command.client.RosterGrid.*;
import org.junit.jupiter.api.Test;

final class RosterGridTest {
    @Test void everyPixelHasOneColumnAndEveryScreenLeavesTheCommandStripFree() {
        for (int width = 320; width <= 1280; width++) {
            var g = RosterGrid.fit(width, 180, true, 10);
            assertTrue(g.width() + 2*(X+PAD) <= width);
            for(boolean squads : new boolean[]{true,false}) {
                assertEquals(-1, g.at(squads,-1));
                int next = 0;
                for (int i=0;i<7;i++) {
                    assertEquals(next, g.edge(squads,i));
                    assertTrue(g.edge(squads,i+1)-next >= 16);
                    for(;next<g.edge(squads,i+1);next++) assertEquals(i,g.at(squads,next+.5));
                }
                assertEquals(g.width(), next);
                assertEquals(-1,g.at(squads,next));
            }
            assertEquals(g.width()+PAD*2,g.tab(4));
        }
        for (int h=180;h<=1080;h++) for (boolean lack:new boolean[]{false,true}) for (int n=0;n<=10;n++) {
            var g=RosterGrid.fit(320,h,lack,n);
            assertTrue(g.bottom(1200)<=h-TableWindow.STRIP);
            assertTrue(g.squadRows()<=n);
            assertEquals(n==0, g.squadRows()==0);
            assertTrue(g.unitRows()>0);
            assertTrue(g.squadY()>=Y+ROW);
            assertTrue(g.unitsY()>=g.squadY()+g.squadRows()*ROW);
        }
    }

    @Test void toolHealthNeverCrowdsOutTheBlockerOrLocateButton() {
        for (int width=320; width<=1920; width++) {
            TownGrid g=TownGrid.fit(width);
            assertEquals(g.tool()+g.toolWidth(), g.reason());
            assertTrue(g.locate()-g.reason()>=33);
            assertTrue(g.tool()-g.yieldAt()>=30);
        }
    }
}
