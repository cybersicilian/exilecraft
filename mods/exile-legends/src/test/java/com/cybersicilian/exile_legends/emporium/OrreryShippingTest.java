package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.Caravans.Caravan;
import com.cybersicilian.exile_commons.world.Caravans.Traffic;
import com.cybersicilian.exile_commons.world.FreightView;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class OrreryShippingTest {
    private static final UUID A=new UUID(0,1), B=new UUID(0,2);
    private static final Set<UUID> PORTS=Set.of(A,B);
    private static final Geo.Frame FRAME=new Geo.Frame(1000,64);
    private final Transport.Link lane=new Transport.Link(A,B,200);
    private final Caravan outward=new Caravan(1,A,B,"cloth",10,0,400);
    private final Traffic traffic=new Traffic(true,List.of(outward));

    OrreryShippingTest() {
        lane.surveyed=lane.sea=true;
        lane.route=Route.of(List.of(new int[]{0,100},new int[]{100,100},new int[]{100,200}));
    }
    private ListTag sample(Set<UUID> ports,Traffic freight,long dayTime) {
        return OrreryShipping.sample(FRAME,ports,List.of(lane),FreightView.fromTraffic(freight),dayTime,9000);
    }
    @Test void samplesTheBendInBothDirectionsAndSendsNoManifest() {
        var back=new Caravan(2,B,A,"iron",7,0,400);
        var ships=sample(PORTS,new Traffic(true,List.of(outward,back)),100);
        assertEquals(2,ships.size());
        var a=ships.getCompound(0);
        var b=ships.getCompound(1);
        assertEquals(Set.of("latitude","longitude","north","east","at","span"),a.getAllKeys());
        assertEquals(Geo.at(FRAME,50,64,100).longitude(),a.getDouble("longitude"),1e-6);
        assertEquals(Geo.at(FRAME,100,64,150).latitude(),b.getDouble("latitude"),1e-6);
        assertEquals(b.getDouble("latitude"),a.getDouble("latitude")+a.getDouble("north"),1e-6);
        assertEquals(-b.getDouble("east"),a.getDouble("east"),1e-6);
        assertEquals(.5,OrreryShipping.fraction(a,9100));
        assertEquals(-1,OrreryShipping.fraction(a,9200));
    }
    @Test void skipUndiscoveredStaleInlandAndUnsurveyedFreight() {
        assertTrue(sample(Set.of(A),traffic,1).isEmpty());
        assertTrue(sample(Set.of(B,new UUID(0,3)),traffic,1).isEmpty());
        assertTrue(sample(PORTS,new Traffic(false,traffic.loads()),1).isEmpty());
        lane.surveyed=false;
        assertTrue(sample(PORTS,traffic,1).isEmpty());
        lane.surveyed=true;
        lane.sea=false;
        assertTrue(sample(PORTS,traffic,1).isEmpty());
        lane.sea=true;
        lane.route=null;
        assertTrue(sample(PORTS,traffic,1).isEmpty());
    }
    @Test void disappearsOnArrivalAndCrossesTheMeridianTheShortWay() {
        lane.route=Route.straight(-10,-100,10,-100);
        var crossing=sample(PORTS,traffic,100).getCompound(0);
        assertTrue(Math.abs(crossing.getDouble("east"))<6);
        var last=sample(PORTS,traffic,390).getCompound(0);
        assertEquals(10,last.getInt("span"));
        assertEquals(.95,OrreryShipping.fraction(last,9009.5));
        assertEquals(-1,OrreryShipping.fraction(last,9010));
        assertTrue(sample(PORTS,traffic,400).isEmpty());
        assertTrue(sample(PORTS,traffic,-1).isEmpty());
    }
    @Test void oneShipPerManifestAndBoundedFleet() {
        var second=new Caravan(2,A,B,"tea",2,0,400);
        assertEquals(1,sample(PORTS,new Traffic(true,List.of(outward,second)),100).size());
        var fleet=LongStream.range(1,30).mapToObj(i->new Caravan(i,A,B,"tea",1,i,400)).toList();
        assertEquals(OrreryShipping.LIMIT,sample(PORTS,new Traffic(true,fleet),100).size());
    }
}
