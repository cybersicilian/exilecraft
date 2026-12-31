package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.WorkPriority;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.district.DistrictKind.*;

class ZoneStrokeTest {
    private static ZoneStroke drag(DistrictKind kind,int width,int depth,boolean erase,boolean seen) {
        var mask=ZoneDraft.trace(12,34,13-width,35-depth,kind,erase,seen,(x,z)->true,List.of());
        return ZoneStroke.of(kind,12,34,13-width,35-depth,mask,List.of());
    }

    @Test void aNewYardNeedsBothSpansEvenWhenItHasEnoughCells() {
        assertEquals("6 × 6",ZoneStroke.yard());
        assertEquals("yard_small",drag(STOCKPILE,4,9,false,true).status());
        assertEquals("yard_small",drag(STOCKPILE,13,5,false,true).status());
        var full=drag(STOCKPILE,15,9,false,true);
        assertEquals(135,full.mask().count());
        assertEquals("sweep",full.status());
        assertFalse(drag(FIELD,4,9,false,true).narrow());
        assertFalse(drag(STOCKPILE,4,9,true,true).narrow());
    }

    @Test void reachSightAndDragLimitsRemainIndependentOfFlatGround() {
        var mask=ZoneDraft.trace(54,517,74,542,WOODLOT,false,true,
                (x,z)->(x-84)*(x-84)+(z-564)*(z-564)<=48*48,List.of());
        var draft=ZoneStroke.of(WOODLOT,54,517,74,542,mask,List.of());
        assertEquals("edge",draft.status());
        assertEquals(453,mask.count());
        assertEquals(93,mask.distant());
        assertEquals(546,mask.total());
        assertEquals("oversize",drag(STOCKPILE,65,3,false,true).status());
        assertEquals("unseen",drag(STOCKPILE,4,9,false,false).status());
        assertEquals("no_cells",drag(WOODLOT,5,6,true,true).status());
    }

    private record Plot(DistrictKind kind,com.cybersicilian.exile.rules.district.Cells cells) implements ZoneDraft.Area {}

    @Test void theCrewAndInspectorAgreeOnOddShapesAndRoads() {
        var map=new com.cybersicilian.exile.rules.district.Districts();
        var yard=map.paint(STOCKPILE,-3,-4,6,3,(x,z)->true,0,0).orElseThrow().cells;
        var street=map.paint(FIELD,30,30,37,37,(x,z)->true,0,0).orElseThrow().cells;
        assertTrue(ZoneStroke.fits(yard,List.of(street)));
        var road=new com.cybersicilian.exile.rules.district.Cells();
        for(int z=-4;z<=3;z++) road.add(1,z);
        assertFalse(ZoneStroke.fits(yard,List.of(road)));
        yard.remove(1,0);
        assertTrue(yard.size()>36);
        assertFalse(ZoneStroke.fits(yard,List.of()));
        var plots=List.of(new Plot(STOCKPILE,yard),new Plot(ROAD,road));
        var mask=ZoneDraft.trace(5,-4,7,1,STOCKPILE,false,true,(x,z)->true,plots);
        assertFalse(ZoneStroke.of(STOCKPILE,5,-4,7,1,mask,plots).narrow());
        assertEquals(79,yard.size());
        assertEquals(18,mask.count());
        assertFalse(ZoneStroke.fits(yard,List.of(road)));
    }

    @Test void priorityButtonsKeepExactHalfOpenBounds() {
        int[] ranks={1,2,3,0};
        for (int w=320;w<=1280;w+=3) for (int h:new int[]{180,223,224,270,480,550}) {
            var b=new TownFrame(w,h);
            assertTrue(ZoneRank.edge(b,0)-b.map()-b.pad()>=42);
            assertNull(ZoneRank.at(b,ZoneRank.edge(b,0)-.001));
            for (int i=0;i<ranks.length;i++) {
                int x=ZoneRank.edge(b,i),end=ZoneRank.edge(b,i+1);
                assertTrue(end-x>=14);
                assertEquals(WorkPriority.fromNumber(ranks[i]),ZoneRank.at(b,x));
                assertEquals(ZoneRank.at(b,x),ZoneRank.at(b,end-.001));
            }
            assertEquals(w-b.pad(),ZoneRank.edge(b,4));
            assertNull(ZoneRank.at(b,w-b.pad()));
        }
    }
}
