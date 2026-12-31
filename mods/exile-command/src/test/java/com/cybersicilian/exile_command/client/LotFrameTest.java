package com.cybersicilian.exile_command.client;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LotFrameTest {
    @Test void entryTurnsAndMissingCornersDoNotProducePhantomDoors() {
        var colors = new ArrayList<Integer>();
        var centers = new ArrayList<double[]>();
        ZoneMesh.Quads sink = (ax,ay,bx,by,cx,cy,dx,dy,color) -> {
            colors.add(color);
            if (color==LotFrame.ENTRY) centers.add(new double[]{(ax+bx+cx+dx)/4,(ay+by+cy+dy)/4});
        };
        var f = new LotFrame(480,300,(x,y,z) -> new ZoneMesh.Point(x*8,z*8-y*3),sink);
        for (int turn=0; turn<4; turn++) {
            centers.clear();
            f.paint(1,0,1,5,7,turn,0xffababab,false,true);
            assertEquals(3,centers.size());
            assertArrayEquals(new double[][]{{28,8},{48,36},{28,64},{8,36}}[turn], centers.getFirst(),.001);
        }
        colors.clear();
        f.paint(1,0,1,5,7,1,0xffababab,true,true);
        assertTrue(colors.contains(LotFrame.INVALID));
        assertFalse(colors.contains(LotFrame.ENTRY));
        colors.clear();
        new LotFrame(400,210,(x,y,z)->x<2?null:new ZoneMesh.Point(x,z),sink).paint(1,12,5,7,7,0,1,false,true);
        assertTrue(colors.isEmpty());
        f.paint(1,0,1,5,7,-1,0xffababab,false,false);
        assertFalse(colors.contains(LotFrame.ENTRY));
        assertEquals(9,colors.size());
    }

    @Test void noCaptionsAcrossANearRoofOrAProposedStreet() {
        ZoneMesh.Quads ink=(ax,ay,bx,by,cx,cy,dx,dy,color)->{};
        var plan = new LotFrame(320,180,(x,y,z)->new ZoneMesh.Point(10*x-4*y,10*z-26*y),ink);
        for(boolean blocked : new boolean[]{false,true}) {
            var bounds=new MapCaptions(320,180);
            plan.paint(10,0,10,5,5,2,0xFFEAD7AE,blocked,true,bounds);
            assertFalse(bounds.exposed(92,30,0));   // roof
            assertFalse(bounds.exposed(110,87,0));  // between eave and base
            assertFalse(bounds.exposed(149,149,0)); // floor
            assertTrue(bounds.centred(90,95,38,14).isEmpty());
            assertTrue(bounds.centred(200,95,44,14).isPresent());
        }
        var seen=new MapCaptions(320,180);
        plan.paint(10,0,10,5,5,2,0xFFEAD7AE,false,false,seen);
        assertTrue(seen.exposed(92,30,0));
        assertFalse(seen.exposed(149,149,0));
        var hidden=new MapCaptions(320,180);
        new LotFrame(320,180,(x,y,z)->null,ink).paint(10,0,10,5,5,2,0xff,true,true,hidden);
        assertTrue(hidden.exposed(120,120,0));
    }

    @Test void unseenAndOverlongOrdersDoNotShareTheReadyState() {
        assertEquals(LotFrame.Warning.NONE,LotFrame.Warning.of(false,0));
        assertEquals(LotFrame.Warning.UNSEEN,LotFrame.Warning.of(false,1));
        assertEquals(LotFrame.Warning.TOO_LONG,LotFrame.Warning.of(true,2));
    }
}
