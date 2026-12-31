package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.ZoneMesh.Point;
import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ZonePickTest {
    @Test void theVisibleHillWinsAndAHoleIsNotClickable() {
        var p = new ZonePick();
        p.tile(6, false, new Point(0, 0, .1), new Point(10, 0, .3),
                new Point(10, 10, .3), new Point(0, 10, .1));
        p.tile(4, false, new Point(0, 0, .2), new Point(10, 0, .2),
                new Point(10, 10, .2), new Point(0, 10, .2));
        for (int y = 0; y < 10; y++) {
            assertEquals(4, p.at(4.9,y));
            assertEquals(6, p.at(5.1,y));
        }
        p.clear();
        assertEquals(-1, p.at(5.1,9));
        var plot = new Cells();
        for (int x=0;x<3;x++) for (int z=0;z<3;z++) if (x!=1 || z!=1) plot.add(x,z);
        var mesh=new ZoneMesh(80,80,(x,z)->new Point(x*10+z*3,z*9+x*2),(a,b,c,d,e,f,g,h,i)->{});
        mesh.district(ZoneShape.of(plot,DistrictKind.MINE,1,List.of()), false,false,false,p,2,false);
        assertEquals(-1,p.at(19.5,16.5));
        assertEquals(2,p.at(9.5,14.5));
        assertEquals(-1,p.at(.5,20));
    }

    @Test void crossingRoadAndAdjacentPlotsDoNotSwapWhenFocusFlips() {
        var p = new ZonePick();
        for (int first : new int[]{0,1,2}) {
            p.clear();
            for (int i=0;i<3;i++) {
                int index=(first+i)%3;
                int x=index==2?10:0;
                p.tile(index,index==0,new Point(x,0),new Point(x+10,0),new Point(x+10,10),new Point(x,10));
            }
            assertEquals(1,p.at(5,5));
            assertEquals(1,p.at(10,5));
            assertEquals(2,p.at(10.01,5));
            assertEquals(-1,p.at(-.1,5));
        }
    }
}
