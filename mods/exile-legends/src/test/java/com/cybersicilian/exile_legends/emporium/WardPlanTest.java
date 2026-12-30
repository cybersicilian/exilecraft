package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile_legends.emporium.BoulCity.Ward;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class WardPlanTest {
    private static boolean walk(WardPlan w,BlockPos foot) {
        return w.blocks.containsKey(foot.below()) && !w.blocks.containsKey(foot) && !w.blocks.containsKey(foot.above());
    }
    private static Set<BlockPos> reach(WardPlan w,BlockPos start) {
        var seen=new HashSet<BlockPos>();
        var todo=new ArrayDeque<BlockPos>();
        todo.add(start);
        while (!todo.isEmpty()) {
            var pos=todo.remove();
            if (!walk(w,pos) || !seen.add(pos)) continue;
            for (var dir:Direction.Plane.HORIZONTAL) for (int h=-1;h<=1;h++) {
                var next=pos.relative(dir).above(h);
                if (h>0 && w.blocks.containsKey(pos.above(2)) || h<0 && w.blocks.containsKey(next.above(2))) continue;
                // No jumping over furniture. Only stairs may change the elevation.
                if (h>0 && w.blocks.get(next.below())!=WardPlan.Piece.valueOf(dir.name())) continue;
                if (h<0 && w.blocks.get(pos.below())!=WardPlan.Piece.valueOf(dir.getOpposite().name())) continue;
                todo.add(next);
            }
        }
        return seen;
    }
    @Test void everyInteractionHasAReachableStandingPlaceAndRouteBack() {
        for (var ward:Ward.values()) {
            var w=WardRooms.plan(ward);
            var entry=w.entry.subtract(w.base);
            var seen=reach(w,entry);
            assertTrue(seen.size()>100,ward.name);
            assertEquals(w.exit.subtract(w.base),w.blocks.keySet().stream().reduce((a,b)->b).orElseThrow());
            assertEquals(1,w.stops.stream().filter(s->s.use()==WardPlan.Use.STREET).count());
            assertEquals(1,w.stops.stream().filter(s->s.use()==WardPlan.Use.CASES).count());
            for (var stop:w.stops) {
                var at=stop.at();
                assertTrue(seen.stream().anyMatch(p->p.distManhattan(at)==1 && p.getY()==at.getY()),
                        ward.name+" "+stop);
                assertNotNull(w.blocks.get(at));
            }
            if (ward==Ward.LIBRARY) assertTrue(seen.stream().anyMatch(p->p.getY()==13));
            if (ward==Ward.DEPTHS) assertTrue(seen.contains(new BlockPos(0,1,-7)));
            if (ward==Ward.MARKET) assertTrue(seen.contains(new BlockPos(0,1,-8)));
        }
    }
    @Test void roomsDoNotIntersectEarlierPlotsOrOneAnother() {
        for (var ward:Ward.values()) {
            var w=WardRooms.plan(ward);
            for (var local:w.blocks.keySet()) {
                var pos=w.base.offset(local);
                assertSame(w,WardRooms.at(pos));
                assertFalse(BoulCity.inside(pos) || BoulCity.inWarehouse(pos));
            }
            assertNull(WardRooms.at(w.entry.offset(0,-11,0)));
            assertNull(WardRooms.at(ward.desk()));
        }
        assertNull(WardRooms.at(HouseRooms.GALLERY));
        assertNull(WardRooms.at(HouseRooms.EXIT));
        for (int i=0;i<11;i++) assertNull(WardRooms.at(HouseStages.base(i,false)));
    }
    @Test void onlyOneRegisterOffersEachCaseAndAnOldSaveHasNoWard() {
        var d=new Docket();
        for (int q=0;q<11;q++) {
            d.q=q;
            int active=0;
            for (var ward:Ward.values()) if (WardRooms.active(d,ward)) active++;
            assertEquals(1,active);
        }
        assertNull(WardRooms.saved("unknown"));
        var house=new HouseData();
        var player=UUID.randomUUID();
        var character=UUID.randomUUID();
        var other=UUID.randomUUID();
        var trip=new HouseData.Journey("minecraft:overworld",new BlockPos(17,84,916),90,null);
        house.visits.put(player,trip);
        house.files.put(other,new HouseData.File());
        for (var w:Ward.values()) {
            house.files.put(character,new HouseData.File());
            house.files.get(character).origin=w;
            house.files.get(character).fromStreet=w==Ward.MARKET;
            house=HouseData.load(house.save(new CompoundTag(),null),null);
            assertSame(w,house.files.get(character).origin);
            assertEquals(w==Ward.MARKET,house.files.get(character).fromStreet);
            assertNull(house.files.get(other).origin);
            assertFalse(house.files.get(other).fromStreet);
            assertEquals(trip,house.visits.get(player));
        }
    }
    @Test void noRollNoPrivateFunctionAndNoEmptyShopExtension() {
        var id=UUID.randomUUID();
        var other=UUID.randomUUID();
        var door=new DoorRules.Door("minecraft:overworld",19,60,14);
        var v=new EmporiumData.Visit(door,id,500,71,3);
        assertFalse(EmporiumVisits.exchangeAllowed(null,id,501,false,false));
        assertFalse(EmporiumVisits.exchangeAllowed(v,id,501,false,true));
        assertFalse(EmporiumVisits.exchangeAllowed(v,other,501,false,false));
        assertTrue(EmporiumVisits.exchangeAllowed(v,id,24500,false,false));
        assertFalse(EmporiumVisits.exchangeAllowed(v,id,24501,false,false));
        assertFalse(v.entered);
        v.entered=true;
        assertFalse(EmporiumVisits.exchangeAllowed(v,id,501,false,false));
        assertTrue(EmporiumVisits.exchangeAllowed(v,other,501,true,false));
        assertEquals(71,v.seed);
        assertEquals(3,v.act);
    }
    @Test void shopAndArchReturnsRoundTripIndependentlyForTwoPlayers() {
        var house=new HouseData();
        var shop=new EmporiumData();
        var a=UUID.randomUUID();
        var b=UUID.randomUUID();
        var home=new HouseData.Journey("minecraft:overworld",new BlockPos(-123,77,987),35,null);
        house.visits.put(a,home);
        var at=WardRooms.plan(Ward.MARKET).base.offset(0,1,-8);
        var counter=new EmporiumData.Return("exile_legends:house_of_boul",at.getX()+.5,at.getY(),at.getZ()+.5,0);
        var street=new EmporiumData.Return("minecraft:overworld",4.5,80,-22.2,180);
        shop.returns.put(a,counter);
        shop.returns.put(b,street);
        shop=EmporiumData.load(shop.save(new CompoundTag(),null),null);
        house=HouseData.load(house.save(new CompoundTag(),null),null);
        assertEquals(counter,shop.returns.remove(a));
        assertEquals(street,shop.returns.get(b));
        assertEquals(home,house.visits.get(a));
        assertNull(house.visits.get(b));
    }
}
