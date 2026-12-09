package com.cybersicilian.exile.rules.realm;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Land.Crossing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Hops over land and the way a road walks (#1949): roads never take a sea lane, and the way is the same every time. */
class RealmGeoTest {
    private static LandId id(int v) {
        return new LandId(v);
    }

    /** Lands joined both ways by these links: {a, b, crossing ordinal}. */
    private static Geo geo(int count, int[][] links) {
        Map<Integer, List<Land.Link>> by = new java.util.HashMap<>();
        for (int[] l : links) {
            Crossing c = Crossing.values()[l[2]];
            by.computeIfAbsent(l[0], k -> new ArrayList<>()).add(new Land.Link(id(l[1]), c, Optional.empty()));
            by.computeIfAbsent(l[1], k -> new ArrayList<>()).add(new Land.Link(id(l[0]), c, Optional.empty()));
        }
        List<Land> lands = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            lands.add(new Land(id(i), "r" + i, "Land " + i, 1, "plains", 100, by.getOrDefault(i, List.of()), List.of(),
                    List.of()));
        }
        return Geo.of(lands);
    }

    @Test
    void aRoadGoesRoundTheSeaAndTakesTheLowerLandBetweenEquals() {
        int open = Crossing.OPEN.ordinal(), sea = Crossing.SEA.ordinal(), ford = Crossing.FORD.ordinal();
        // 0 -sea- 4 directly; over land 0-2-4 and 0-1-3-4 (the long way), and 0-3 is a ford: 0-3-4 ties 0-2-4.
        Geo g = geo(5, new int[][]{{0, 4, sea}, {0, 2, open}, {2, 4, open}, {0, 1, open}, {1, 3, open}, {3, 4, open},
                {0, 3, ford}});
        assertEquals(1, g.hops(id(0), id(4)), "the sea lane is one hop");
        assertEquals(2, g.roadHops(id(0), id(4)), "over land it is two");
        assertEquals(List.of(id(0), id(2), id(4)), g.way(id(0), id(4)), "of 2 and 3, the lower");
        assertEquals(List.of(id(4), id(2), id(0)), g.way(id(4), id(0)));
        assertEquals(List.of(id(1)), g.way(id(1), id(1)), "a land is its own way");
    }

    @Test
    void landsOnlyTheSeaJoinsHaveNoRoad() {
        int open = Crossing.OPEN.ordinal(), sea = Crossing.SEA.ordinal();
        Geo g = geo(4, new int[][]{{0, 1, open}, {1, 2, sea}, {2, 3, open}});
        assertEquals(2, g.hops(id(0), id(2)));
        assertEquals(Geo.FAR, g.roadHops(id(0), id(2)));
        assertEquals(List.of(), g.way(id(0), id(3)));
        assertEquals(List.of(id(2), id(3)), g.way(id(2), id(3)));
    }
}
