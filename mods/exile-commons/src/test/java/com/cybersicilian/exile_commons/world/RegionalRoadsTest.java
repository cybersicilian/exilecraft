package com.cybersicilian.exile_commons.world;

import static com.cybersicilian.exile_commons.town.RoadGrade.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.RoadGrade;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RegionalRoadsTest {
    private static Town town(int id, int population, boolean capital) {
        Settlement s = new Settlement(new UUID(0, id), "Town " + id, 0);
        for (int i = 0; i < population; i++) s.people.add(new Townsperson(new UUID(id, i), null));
        Town town = new Town(s, "minecraft:overworld", BlockPos.ZERO);
        town.capital = capital;
        return town;
    }

    @Test
    void evenACloserForeignChiefCannotBypassTheLocalOne() {
        Town seat = town(1, 2, true), large = town(2, 14, false);
        Town remote = town(100, 8, false), border = town(3, 5, false);
        var home = RegionalRoads.local(List.of(large, seat));
        var other = RegionalRoads.local(List.of(border, remote));
        var realm = RegionalRoads.join(List.of(other, home), Optional.of(home));
        assertSame(seat, realm.chief());
        var feeds = FeederTree.feeds(realm.group(), (a, b) -> Math.abs(a.getLeastSignificantBits() - b.getLeastSignificantBits()));
        assertEquals(3, feeds.size());
        assertTrue(feeds.contains(new FeederTree.Feed<>(border.settlement.id, remote.settlement.id)));
        assertTrue(feeds.contains(new FeederTree.Feed<>(remote.settlement.id, seat.settlement.id)));
        assertTrue(feeds.contains(new FeederTree.Feed<>(large.settlement.id, seat.settlement.id)));
        assertSame(seat, RegionalRoads.join(List.of(home, other), Optional.empty()).chief());
        assertSame(remote, RegionalRoads.join(List.of(home, other), Optional.of(other)).chief());
    }

    @Test
    void noSeatUsesPopulationThenStableId() {
        Town a = town(1, 9, false), b = town(2, 9, false);
        assertSame(a, RegionalRoads.local(List.of(b, a)).chief());
        assertSame(a, RegionalRoads.local(List.of(a, b)).chief());
        var smaller = RegionalRoads.local(List.of(town(3, 5, false)));
        assertSame(a, RegionalRoads.join(List.of(smaller, RegionalRoads.local(List.of(a))), Optional.empty()).chief());
    }

    @Test
    void unheldTownsJoinOnlyTheirOwnKnownRegionAndDimension() {
        Town a = town(1, 8, false), b = town(2, 3, false), c = town(3, 4, false), held = town(4, 12, true);
        Town pending = town(5, 10, false);
        Town far = new Town(new Settlement(new UUID(0, 6), "Far", 0), "other:world", BlockPos.ZERO);
        var groups = RegionalRoads.unheld(List.of(a, b, c, held, pending, far), java.util.Set.of(held.settlement.id),
                t -> t == pending ? Optional.empty() : Optional.of(t == c ? "north" : "south"));
        assertEquals(List.of(RegionalRoads.local(List.of(a, b)).group()), groups);
    }

    @Test
    void aVillageCanSponsorEitherEndOfAnOldFeeder() {
        Town a = town(1, 8, false), b = town(2, 1, false);
        a.settlement.tier = Tier.VILLAGE;
        Transport.Link link = Transport.trunk(b.settlement.id, a.settlement.id, 2000);
        assertEquals(Transport.Kind.ROAD, Transport.best(link, TownLinks.ends(a, b, b.settlement.id)));
        assertEquals(Transport.Kind.ROAD, Transport.best(link, TownLinks.ends(a, b, a.settlement.id)));
        assertEquals(Transport.Kind.TRAIL, Transport.best(link, TownLinks.ends(a, b, null)));
        link.sea = true;
        assertEquals(Transport.Kind.RIVER, Transport.best(link, TownLinks.ends(a, b, b.settlement.id)));
    }

    @Test
    void wealthReliefAndWatchEachChangeTheSurface() {
        assertEquals(PAVED, choose(10000, 10000, 50, 50, 1, false, true, false, true));
        assertEquals(GRAVEL, choose(0, 0, 50, 50, 1, false, true, false, false));
        assertEquals(PAVED, choose(1000, 1000, 50, 50, 1, false, true, false, false));
        assertEquals(FLAGSTONE, choose(10000, 10000, 50, 50, 1, false, true, false, false));
        assertEquals(PAVED, choose(10000, 10000, 50, 50, 1.6, false, true, false, false));
        assertEquals(PAVED, choose(10000, 10000, 50, 50, 1, true, true, false, false));
        assertEquals(GRAVEL, choose(1000, 1000, 20, 80, 1, false, true, false, false));
        assertEquals(FLAGSTONE, choose(1000, 1000, 65, 65, 1, false, true, false, false));
        assertEquals(FLAGSTONE, choose(1000, 1000, 50, 50, 1, false, true, true, false));
    }

    @Test
    void partialRoadKeepsItsGradeAcrossSavesAndPlayerChartsWin() {
        Transport.Link l = Transport.trunk(new UUID(0, 1), new UUID(0, 2), 80);
        l.route = Route.straight(0, 0, 80, 0);
        l.paved.set(0);
        l.grade = FLAGSTONE;
        String key = TownLinks.key(l.a, l.b);
        var saved = TownLinks.write(Map.of(key, l));
        Map<String, Transport.Link> read = new HashMap<>();
        TownLinks.read(saved, read);
        assertEquals(FLAGSTONE, read.get(key).grade);
        saved.getCompound(0).remove("roadGrade");
        TownLinks.read(saved, read);
        assertEquals(PAVED, read.get(key).grade);
        assertNull(RoadGrade.saved("", false));
        Transport.charted(l, l.route);
        assertEquals(PAVED, l.grade);
        assertEquals(l.route.size(), l.paved.cardinality());
    }
}
