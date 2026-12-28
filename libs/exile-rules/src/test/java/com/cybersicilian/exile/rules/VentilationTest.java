package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.RoomClimate.Effects;
import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Reading;
import com.cybersicilian.exile.rules.Ventilation.Link;
import com.cybersicilian.exile.rules.Ventilation.Room;
import java.util.List;
import org.junit.jupiter.api.Test;

class VentilationTest {
    private static final Outdoor OUT = new Outdoor(10, .3);
    private static final Link AB = new Link(0, 1);
    private static Room room(int volume, int heat, int water, int outside, boolean draft) {
        return new Room(new Effects(true, volume, 9, heat, 0, water, 0, 0, 0, .5), outside, draft);
    }
    private static final Room HOT = room(32, 4, 8, 0, false);
    private static final Room COOL = room(32, 0, 0, 0, false);

    private static Reading read(List<Room> rooms, Link... links) {
        return RoomClimate.read(rooms.getFirst().sealed().ventilated(Ventilation.solve(rooms, List.of(links))), OUT, 0);
    }

    @Test void noOpeningIsExactlyTheOldClimate() {
        assertEquals(RoomClimate.read(HOT.sealed(), OUT, 0), read(List.of(HOT)));
        assertEquals(read(List.of(HOT)), read(List.of(HOT, COOL), new Link(0, 0)));
    }

    @Test void openDoorExchangesBothWaysWithoutCreatingHeatOrWater() {
        var a = read(List.of(HOT));
        var b = read(List.of(COOL));
        var x = read(List.of(HOT, COOL), AB, AB);
        var y = read(List.of(COOL, HOT), AB, AB);
        assertTrue(a.tempC() > x.tempC() && x.tempC() > y.tempC() && y.tempC() > b.tempC());
        assertTrue(a.humidity() > x.humidity() && x.humidity() > y.humidity() && y.humidity() > b.humidity());
        assertEquals(a.tempC() + b.tempC(), x.tempC() + y.tempC(), 1e-9);
        assertEquals(a.humidity() + b.humidity(), x.humidity() + y.humidity(), 1e-9);
    }

    @Test void largerRoomsChangeLessAndVolumeWeightedExchangeBalances() {
        Room large = room(128, 0, 0, 0, false);
        var x = read(List.of(HOT, large), AB);
        var y = read(List.of(large, HOT), AB);
        assertEquals(read(List.of(HOT)).tempC() - x.tempC(), 4 * (y.tempC() - read(List.of(large)).tempC()), 1e-9);
        assertEquals(read(List.of(HOT)).humidity() - x.humidity(), 4 * (y.humidity() - read(List.of(large)).humidity()), 1e-9);
    }

    @Test void moreAreaAndCrossDraftPullTowardOutdoorAir() {
        Reading before = read(List.of(HOT));
        for (Room r : List.of(room(32,4,8,1,false), room(32,4,8,2,false), room(32,4,8,2,true))) {
            var now = read(List.of(r));
            assertTrue(now.tempC() < before.tempC() && now.tempC() > OUT.tempC());
            assertTrue(now.humidity() < before.humidity() && now.humidity() > OUT.humidity());
            before = now;
        }
    }

    @Test void outsideCanAlsoWarmAndDampenWithoutRescanning() {
        var r = room(32,0,0,2,true);
        var fx = r.sealed().ventilated(Ventilation.solve(List.of(r),List.of()));
        var summer = new Outdoor(38, .94);
        var base = RoomClimate.read(r.sealed(), summer, 0);
        var aired = RoomClimate.read(fx, summer, 0);
        assertTrue(aired.tempC() > base.tempC() && aired.humidity() > base.humidity());
        assertTrue(RoomClimate.read(fx, new Outdoor(-10, .1), 0).tempC() < aired.tempC());
    }

    @Test void aChainCarriesSteamAndAnOutsideWindowChangesTheFarRoom() {
        var shut = read(List.of(COOL, COOL, HOT), AB);
        var linked = read(List.of(COOL, COOL, HOT), AB, new Link(1, 2));
        var open = read(List.of(COOL, COOL, room(32,4,8,3,true)), AB, new Link(1, 2));
        assertTrue(shut.tempC() < open.tempC() && open.tempC() < linked.tempC());
        assertTrue(shut.humidity() < open.humidity() && open.humidity() < linked.humidity());
    }

    @Test void cyclesAreBoundedAndOrderIndependent() {
        var rooms = List.of(HOT, COOL, room(32, 1, 2, 1, false));
        Link bc = new Link(1,2), ca = new Link(2,0);
        var mix = Ventilation.solve(rooms, List.of(AB,bc,ca));
        assertEquals(1, mix.local()+mix.outdoor()+mix.others().stream().mapToDouble(Ventilation.Share::weight).sum(),1e-9);
        assertEquals(read(rooms, AB,bc,ca), read(rooms, ca,bc,AB));
        assertTrue(mix.outdoor() > 0);
    }

    @Test void ventingSteamChangesMaterialRiskAndSaunaMode() {
        var sealed = read(List.of(HOT));
        var aired = read(List.of(room(32,4,8,4,true)));
        assertEquals(2, RoomExposure.of(true, sealed).progress(DampExposure.Material.TIMBER));
        assertEquals(0, RoomExposure.of(true, aired).progress(DampExposure.Material.TIMBER));
        assertEquals(IndoorClimate.Session.STEAM, IndoorClimate.sauna(true,true,true,true,sealed));
        assertEquals(IndoorClimate.Session.COLD, IndoorClimate.sauna(true,true,true,true,aired));
    }
}
