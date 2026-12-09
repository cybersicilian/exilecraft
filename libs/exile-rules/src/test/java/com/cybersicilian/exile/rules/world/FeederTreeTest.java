package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.FeederTree.Feed;
import com.cybersicilian.exile.rules.world.FeederTree.Group;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleBiFunction;
import org.junit.jupiter.api.Test;

class FeederTreeTest {
    /** Places on a flat map, by name. */
    private static ToDoubleBiFunction<String, String> map(Map<String, double[]> at) {
        return (a, b) -> SurfaceMetric.FLAT.distance(at.get(a)[0], at.get(a)[1], at.get(b)[0], at.get(b)[1]);
    }

    private static Map<String, String> parents(List<Feed<String>> feeds) {
        Map<String, String> p = new HashMap<>();
        for (Feed<String> f : feeds) assertNull(p.put(f.from(), f.to()), f.from() + " feeds once");
        return p;
    }

    /** Follows feeds from a place to the end of its chain, failing on a circle. */
    private static String end(Map<String, String> parents, String from) {
        String at = from;
        for (int i = 0; i <= parents.size(); i++) {
            String next = parents.get(at);
            if (next == null) return at;
            at = next;
        }
        return fail("feeds from " + from + " run in a circle");
    }

    @Test
    void townsAlongARoadChainToTheCapitalInsteadOfEachLayingItsOwn() {
        Map<String, double[]> at = Map.of("seat", new double[]{0, 0}, "near", new double[]{300, 0},
                "mid", new double[]{600, 20}, "far", new double[]{900, -20});
        Map<String, String> p = parents(FeederTree.feeds(Group.of("seat", List.of("seat", "near", "mid", "far")), map(at)));
        assertEquals(Map.of("near", "seat", "mid", "near", "far", "mid"), p);
    }

    @Test
    void aPlaceOutOnItsOwnGoesStraightToTheCapital() {
        Map<String, double[]> at = Map.of("seat", new double[]{0, 0}, "east", new double[]{1000, 0},
                "north", new double[]{0, 900});
        Map<String, String> p = parents(FeederTree.feeds(Group.of("seat", List.of("seat", "east", "north")), map(at)));
        assertEquals("seat", p.get("east"), "north is nearer the seat but far off east's way");
        assertEquals("seat", p.get("north"));
    }

    @Test
    void neighboursTheSameDistanceOutJoinEachOtherThenTheCapital() {
        Map<String, double[]> at = Map.of("seat", new double[]{0, 0}, "a", new double[]{500, 100},
                "b", new double[]{500, -100});
        Map<String, String> p = parents(FeederTree.feeds(Group.of("seat", List.of("seat", "a", "b")), map(at)));
        assertEquals(Map.of("a", "seat", "b", "a"), p, "the tie goes by id, so one leads and they never circle");
    }

    /** Ian's rule: each barony's towns join at its seat, and the seats feed the duchy's capital, up to the crown. */
    @Test
    void baroniesFeedTheirSeatsAndTheSeatsFeedTheCapitalAbove() {
        Map<String, double[]> at = new HashMap<>();
        at.put("crown", new double[]{0, 0});
        at.put("crown-mill", new double[]{200, 0});
        at.put("west-seat", new double[]{-1000, 0});
        at.put("west-farm", new double[]{-1300, 50});
        at.put("west-mine", new double[]{-1000, 300});
        at.put("far-seat", new double[]{-2000, 0});
        at.put("far-croft", new double[]{-2200, 0});
        at.put("east-seat", new double[]{1000, 0});
        Group<String> crownLand = Group.of("crown", List.of("crown", "crown-mill"));
        Group<String> west = Group.of("west-seat", List.of("west-seat", "west-farm", "west-mine"));
        Group<String> far = Group.of("far-seat", List.of("far-seat", "far-croft"));
        Group<String> duchy = new Group<>("crown", List.of(), List.of(crownLand, west, far));
        Group<String> east = Group.of("east-seat", List.of("east-seat"));
        Group<String> kingdom = new Group<>("crown", List.of(), List.of(duchy, east));
        Map<String, String> p = parents(FeederTree.feeds(kingdom, map(at)));

        assertEquals("west-seat", p.get("west-farm"));
        assertEquals("west-seat", p.get("west-mine"));
        assertEquals("far-seat", p.get("far-croft"));
        assertEquals("west-seat", p.get("far-seat"), "the far barony's road joins the west's on its way in");
        assertEquals("crown", p.get("west-seat"));
        assertEquals("crown", p.get("east-seat"));
        assertFalse(p.containsKey("crown"), "the capital feeds nothing");
        for (String place : at.keySet()) assertEquals("crown", end(p, place), place + " reaches the crown");
        assertEquals(at.size() - 1, p.size(), "a tree: one road fewer than places");
    }

    @Test
    void anyScatterOfNestedGroupsMakesOneTreeToTheTopCapital() {
        Random r = new Random(2027);
        for (int round = 0; round < 50; round++) {
            Map<String, double[]> at = new HashMap<>();
            List<Group<String>> duchies = new java.util.ArrayList<>();
            for (int d = 0, nd = 1 + r.nextInt(3); d < nd; d++) {
                List<Group<String>> baronies = new java.util.ArrayList<>();
                for (int b = 0, nb = 1 + r.nextInt(4); b < nb; b++) {
                    List<String> towns = new java.util.ArrayList<>();
                    double cx = r.nextDouble() * 4000, cz = r.nextDouble() * 4000;
                    for (int t = 0, nt = 1 + r.nextInt(5); t < nt; t++) {
                        String id = d + "." + b + "." + t;
                        at.put(id, new double[]{cx + r.nextGaussian() * 300, cz + r.nextGaussian() * 300});
                        towns.add(id);
                    }
                    baronies.add(Group.of(towns.get(r.nextInt(towns.size())), towns));
                }
                duchies.add(new Group<>(baronies.get(r.nextInt(baronies.size())).capital(), List.of(), baronies));
            }
            Group<String> top = new Group<>(duchies.get(0).capital(), List.of(), duchies);
            List<Feed<String>> feeds = FeederTree.feeds(top, map(at));
            Map<String, String> p = parents(feeds);
            assertEquals(at.size() - 1, p.size());
            for (String place : at.keySet()) assertEquals(top.capital(), end(p, place));
            assertEquals(feeds, FeederTree.feeds(top, map(at)), "the same groups give the same feeds");
        }
    }

    @Test
    void aCapitalThatIsNoMemberIsRefused() {
        Group<String> g = Group.of("elsewhere", List.of("a", "b"));
        assertThrows(IllegalArgumentException.class, () -> FeederTree.feeds(g, (a, b) -> 1));
    }

    @Test
    void aPlaceInTwoGroupsIsRefused() {
        Group<String> one = Group.of("a", List.of("a", "shared"));
        Group<String> two = Group.of("b", List.of("b", "shared"));
        Group<String> top = new Group<>("a", List.of(), List.of(one, two));
        assertThrows(IllegalArgumentException.class, () -> FeederTree.feeds(top, (a, b) -> 1));
    }
}
