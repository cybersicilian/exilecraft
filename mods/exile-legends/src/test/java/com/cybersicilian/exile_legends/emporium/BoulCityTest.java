package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.world.Geo;
import java.util.HashSet;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class BoulCityTest {
    @Test void ringConnectsAllWardsAndLensesToTheBalcony() {
        var visited=new HashSet<BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        queue.add(BoulCity.ARRIVAL);
        while (!queue.isEmpty()) {
            var p=queue.remove();
            var r=p.subtract(BoulCity.CENTRE);
            if (!BoulCity.road(r.getX(),r.getZ()) || !visited.add(p)) continue;
            for (var dir:Direction.Plane.HORIZONTAL) queue.add(p.relative(dir));
        }
        for (var w:BoulCity.Ward.values()) assertTrue(visited.contains(w.local(0,1,0)),w.name);
        for (var p:BoulCity.SCOPES) assertTrue(visited.contains(p));
        assertTrue(visited.contains(BoulCity.REGISTER));
        assertTrue(visited.contains(BoulCity.ARCH));
        assertTrue(visited.size()<2400);
        for (var p:visited) assertTrue(BoulCity.inside(p));
        assertFalse(BoulCity.inside(HouseRooms.ARCHIVE));
        assertTrue(BoulCity.inWarehouse(BoulCity.WAREHOUSE.above()));
        assertFalse(BoulCity.inWarehouse(BoulCity.ARRIVAL));
        assertFalse(BoulCity.inside(HouseRooms.CHAMBER));
        for (int i=0;i<11;i++) {
            assertFalse(BoulCity.inside(HouseStages.base(i,false)));
            assertNotNull(BoulCity.ward(i));
        }
    }
    @Test void thirteenStrikesAndAnUnoccupiedArrivalSightline() {
        assertEquals(13,java.util.stream.LongStream.range(-10,3000).filter(BoulCity::strike).count());
        assertEquals(31,BoulCity.ARRIVAL.getZ()-BoulCity.CENTRE.getZ());
        assertEquals(0,BoulCity.ARRIVAL.getX()-BoulCity.CENTRE.getX());
        for (var ward:BoulCity.Ward.values())
            assertTrue(Math.abs(ward.x)>6 || ward.z<0);
        assertTrue(BoulCity.road(0,31));
        assertFalse(BoulCity.road(0,0));
    }
    @Test void projectionRoundTripsTheWorldFrame() {
        var frame=new Geo.Frame(100000,64);
        for (int u=0;u<64;u++) for (int v=0;v<32;v++) {
            var p=WorldOrrery.spot(frame.pole(),u,v);
            var g=Geo.at(frame,p.getX(),64,p.getZ());
            assertEquals(90-180*(v+.5)/32,g.latitude(),.01);
            assertEquals(0,Math.IEEEremainder(g.longitude()-360*(u+.5)/64,360),.07);
        }
    }
}
