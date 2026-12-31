package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.List;
import org.junit.jupiter.api.Test;

final class DistrictMapTest {
    static ZoneShape plot(int x, int z, int endX, int endZ) {
        var cells = new Cells();
        for (int i=x; i<=endX; i++) for (int j=z; j<=endZ; j++) cells.add(i, j);
        return ZoneShape.of(cells, DistrictKind.WOODLOT, 1, List.of());
    }

    @Test void everyCellFitsAndRoundTripsAtTheSeamsAndWorldEdge() {
        for (int offset : new int[]{0, -700, 29_999_000}) {
            var plots = List.of(plot(54+offset, 517, 74+offset, 542), plot(63+offset,543,80+offset,558),
                    plot(75+offset,526,85+offset,534), plot(98+offset,579,110+offset,588));
            for (int w : new int[]{320,480,579,593,624,800,960,1200}) for (int h : new int[]{180,230,295,500,686}) {
                var box = DistrictMap.Frame.fit(w,h);
                var map = DistrictMap.fit(box, plots, 84+offset,563);
                assertTrue(box.folded() || box.right() < TownGrid.fit(w).left(w));
                assertTrue(box.width()>=250 && box.height()>61);
                assertTrue(map.x(1)>map.x(0) && map.y(1)>map.y(0));
                assertFalse(map.zoomed());
                assertTrue(map.interval()*map.step() >= 13);
                for (var p : plots) p.cells().forEach((x,z)-> {
                    double a=map.x(x+.5), b=map.y(z+.5);
                    assertTrue(box.land(a,b));
                    assertEquals(x,(int)Math.floor(map.worldX(a)));
                    assertEquals(z,(int)Math.floor(map.worldZ(b)));
                });
                assertEquals(74+offset,(int)Math.floor(map.worldX(map.x(75+offset)-.001)));
                assertEquals(75+offset,(int)Math.floor(map.worldX(map.x(75+offset)+.001)));
                assertEquals(542,(int)Math.floor(map.worldZ(map.y(543)-.001)));
                assertEquals(543,(int)Math.floor(map.worldZ(map.y(543)+.001)));
            }
        }
    }

    @Test void zoomIsAnchoredCanBePannedAndReturnsToExactFit() {
        var f=DistrictMap.Frame.fit(800,414);
        var whole=DistrictMap.fit(f, List.of(plot(-79,-30,-47,35)), -70, 5);
        double x=whole.x(-50.25), y=whole.y(14.75);
        assertSame(whole, whole.zoom(f.world(),f.top()+4,1,whole));
        var zoom=whole;
        for(int n=0;n<20;n++) {
            zoom=zoom.zoom(x,y,1,whole);
            assertEquals(-50.25, zoom.worldX(x),.001);
            assertEquals(14.75, zoom.worldZ(y),.001);
        }
        assertTrue(zoom.zoomed());
        assertTrue(zoom.step()<=36);
        var drag=zoom.drag(10,20,whole);
        assertEquals(x+10,drag.x(-50.25),.01);
        assertEquals(y+20,drag.y(14.75),.01);
        var bounded=drag.drag(1000000,-1000000,whole);
        assertTrue(bounded.cx() > whole.worldX(f.left()));
        assertTrue(bounded.cz() < whole.worldZ(f.south()));
        for(int n=0;n<20;n++) zoom=zoom.zoom(x,y,-1,whole);
        assertEquals(whole,zoom);
    }

    @Test void chartWorksWithoutParcelsAndKeepsControlsOffTheLand() {
        var box=DistrictMap.Frame.fit(320,180);
        var empty=DistrictMap.fit(box,List.of(),-16,65);
        assertTrue(box.land(empty.x(-15.5),empty.y(65.5)));
        assertTrue(box.folded());
        for (int y=0;y<180;y++)for(int x=0;x<320;x++) {
            int hits=(box.world(x,y)?1:0)+(box.fitButton(x,y)?1:0)+(box.find(x,y)?1:0)+(box.land(x,y)?1:0);
            assertTrue(hits<=1);
            if(hits>0)assertTrue(box.contains(x,y));
        }
    }

    @Test void northUpCharterKeepsDistrictsOffTheInspector() {
        var plots=List.of(plot(54,517,74,542),plot(75,526,85,534),plot(89,560,108,588));
        for (int width:new int[]{320,480,800,980,1280}) for (int height:new int[]{180,270,480,550}) {
            var b=new TownFrame(width,height);
            double projection=1/Math.tan(Math.toRadians(35));
            var f=ZoneFrame.charter(plots,b,projection);
            assertNotNull(f);
            assertEquals(180,f.yaw());
            assertTrue(f.lift()>=8 && f.lift()<=96);
            assertTrue(b.fitButton(b.pad(),b.top()+b.pad()));
            assertFalse(b.fitButton(b.pad()+b.fitWidth(),b.top()+b.pad()));
            var view=TownCameraTest.lens(f,b,64);
            assertEquals(81.5,f.x(),.001,"focus is the plot centre before panel compensation");
            if (f.lift()<96) for (var p:plots) for (var corner:p.sides()) {
                var point=view.project(new net.minecraft.world.phys.Vec3(corner.x(),64,corner.z()),width,height,false);
                assertNotNull(point);
                assertTrue(point[0]>0 && point[0]<b.map(),width+" by "+height+" at "+point[0]);
                assertTrue(point[1]>b.top() && point[1]<b.bottom(),width+" by "+height+" at "+point[1]);
            }
        }
        assertNull(ZoneFrame.charter(List.of(),new TownFrame(800,480),1.3));
        assertNull(ZoneFrame.charter(plots,new TownFrame(800,480),Double.NaN));
    }

    @Test void mapCaptionCanSlideAlongOneSideButCannotCoverANeighbor() {
        var space=new MapCaptions(220,140);
        var side=new MapCaptions.Bounds(49,24,44,60);
        var b=space.anchored(111,55,83,16,box->!box.hits(side)).orElseThrow();
        assertTrue(b.contains(111,55));
        assertEquals(55,b.mid());
        assertFalse(b.hits(side));
        assertTrue(space.anchored(111,55,32,16,box->true).isEmpty());
        assertEquals("NW",ZoneNames.direction("Northwest"));
        assertEquals("",ZoneNames.direction("Forester's Hill"));
    }
}
