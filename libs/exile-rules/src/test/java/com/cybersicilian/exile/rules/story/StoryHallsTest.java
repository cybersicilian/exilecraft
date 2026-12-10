package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Cell;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Corridor;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Halls;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.story.delve.Rising;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Skyrim-style halls (Ian, 2026-12-10: "skyrimesque and randomly generated"): over featured histories, burial niches
 * and dart traps cut only into their own passage's walls, the way back climbs from the deepest room over everything to
 * a hatch in the threshold's ceiling, each world dresses a site its own way, and the lord is the deepest fiercest dead.
 */
class StoryHallsTest {
    private static final long[] SEEDS = {1, 2, 3};
    private static final long OTHER = 7919;

    @Test
    void hallsCutOnlyTheirOwnWallsAndTheWayBackClearsEverything() {
        Director.Config cfg = Director.Config.defaults();
        int delves = 0, deep = 0, ways = 0, niches = 0, darts = 0, differ = 0;
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Delve d : Delves.plan(w, cfg)) {
                DelveLayout l = Layouts.lay(d, seed);
                Halls.Dress h = l.halls();
                assertEquals(h, Layouts.lay(d, seed).halls(), "one world, one dress: " + d.site());
                if (!h.equals(Layouts.lay(d, seed + OTHER).halls())) differ++;
                Set<Cell> air = air(l), walls = walls(l);
                for (Halls.Niche n : h.niches()) {
                    Corridor c = l.corridors().get(n.corridor());
                    assertTrue(c.path().contains(n.before()), "beside its passage: " + n);
                    assertEquals(new Cell(n.before().x() + n.dx(), n.before().y() + 1, n.before().z() + n.dz()), n.at(), "" + n);
                    assertFalse(air.contains(n.at()) || inRoom(l, n.at()), "cut into a wall, no room's: " + n);
                    Cell back = new Cell(n.at().x() + n.dx(), n.at().y(), n.at().z() + n.dz());
                    assertFalse(air.contains(back) || inRoom(l, back), "its back blocks nobody's way: " + n);
                    niches++;
                }
                for (Halls.Dart t : h.darts()) {
                    assertTrue(l.corridors().get(t.corridor()).path().contains(t.plate()), "plate on its passage: " + t);
                    assertEquals(1, Math.abs(t.dx()) + Math.abs(t.dz()), "dispenser beside the plate: " + t);
                    assertEquals(t.plate().y(), t.dispenser().y(), "" + t);
                    assertFalse(air.contains(t.dispenser()) || inRoom(l, t.dispenser()), "dispenser in a wall: " + t);
                    darts++;
                }
                boolean goesIn = d.rooms().stream().anyMatch(r -> r.depth() > 0);
                if (goesIn) deep++;
                if (h.shortcut().isPresent()) {
                    ways++;
                    check(d, l, h.shortcut().get(), walls);
                }
                delves++;
            }
        }
        System.out.println("Halls over seeds 1-3: " + delves + " delves, " + niches + " niches, " + darts + " darts, "
                + ways + " ways back of " + deep + " deep delves; " + differ + " dressed differently in another world");
        assertTrue(niches > delves, "catacombs lined with niches: " + niches);
        assertTrue(darts > 0, "some passages trapped");
        assertTrue(ways * 10 >= deep * 9, "nearly every deep delve has its way back: " + ways + " of " + deep);
        assertTrue(differ * 2 > delves, "another world dresses most sites another way: " + differ + " of " + delves);
    }

    private static void check(Delve d, DelveLayout l, Halls.Shortcut s, Set<Cell> walls) {
        int deepest = d.rooms().stream().mapToInt(Delve.Room::depth).max().orElseThrow();
        Box foot = l.rooms().stream().filter(b -> b.contains(s.foot())).findFirst().orElseThrow();
        assertEquals(deepest, d.room(foot.room()).orElseThrow().depth(), "climbs from the deepest room: " + s);
        assertEquals(foot.min().y(), s.foot().y(), "from its floor: " + s);
        assertFalse(foot.contains(new Cell(s.foot().x() + s.footSide(), s.foot().y(), s.foot().z())), "ladder on a wall");
        Box th = l.box(d.rooms(Delve.Room.Kind.THRESHOLD).get(0).id()).orElseThrow();
        assertEquals(th.max().y() + 1, s.hatch().y(), "the hatch is in the threshold's ceiling: " + s);
        assertTrue(th.contains(new Cell(s.hatch().x(), th.min().y(), s.hatch().z())), "over the threshold: " + s);
        assertFalse(th.contains(new Cell(s.hatch().x() + s.hatchSide(), th.min().y(), s.hatch().z())), "ladder on a wall");
        assertEquals(new Cell(s.foot().x(), s.top(), s.foot().z()), s.run().get(0), "starts over the foot");
        Cell last = s.run().get(s.run().size() - 1);
        assertEquals(new Cell(s.hatch().x(), s.top(), s.hatch().z()), last, "ends over the hatch");
        for (int i = 0; i < s.run().size(); i++) {
            Cell c = s.run().get(i);
            assertEquals(s.top(), c.y());
            if (i > 0) {
                Cell p = s.run().get(i - 1);
                assertEquals(1, Math.abs(c.x() - p.x()) + Math.abs(c.z() - p.z()), "a step at a time");
            }
        }
        for (Cell wall : walls) assertTrue(wall.y() < s.top() - 1, "the tunnel's floor over everything: " + wall);
        assertTrue(s.top() + 2 <= DelveLayout.HEIGHT - 1, "in the plot: " + s);
    }

    @Test
    void theLordIsTheDeepestFiercestDead() {
        Director.Config cfg = Director.Config.defaults();
        int lords = 0;
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Delve d : Delves.plan(w, cfg)) {
                List<Restless.Risen> risen = Restless.of(d, w);
                Optional<Restless.Risen> lord = Rising.lord(d, risen);
                assertEquals(risen.isEmpty(), lord.isEmpty(), "a lord where the dead rise: " + d.site());
                if (lord.isEmpty()) continue;
                lords++;
                int depth = d.room(lord.get().room()).orElseThrow().depth();
                for (Restless.Risen r : risen) {
                    int rd = d.room(r.room()).orElseThrow().depth();
                    assertTrue(rd <= depth, "none deeper: " + r);
                    if (rd == depth) assertTrue(r.wrath().ordinal() <= lord.get().wrath().ordinal(), "none fiercer: " + r);
                }
            }
        }
        assertTrue(lords > 0, "some delves have a lord");
    }

    /** Every cell walked: rooms' boxes and passages two high (three over a stair). */
    private static Set<Cell> air(DelveLayout l) {
        Set<Cell> out = new HashSet<>();
        for (Box b : l.rooms()) {
            for (int x = b.min().x(); x <= b.max().x(); x++) {
                for (int y = b.min().y(); y <= b.max().y(); y++) {
                    for (int z = b.min().z(); z <= b.max().z(); z++) out.add(new Cell(x, y, z));
                }
            }
        }
        for (Corridor c : l.corridors()) {
            for (Cell p : c.path()) for (int y = p.y(); y <= p.y() + 2; y++) out.add(new Cell(p.x(), y, p.z()));
        }
        return out;
    }

    /** The highest blocks of every room and passage: their ceilings. */
    private static Set<Cell> walls(DelveLayout l) {
        Set<Cell> out = new HashSet<>();
        for (Box b : l.rooms()) out.add(new Cell(b.min().x(), b.max().y() + 1, b.min().z()));
        for (Corridor c : l.corridors()) for (Cell p : c.path()) out.add(new Cell(p.x(), p.y() + 3, p.z()));
        return out;
    }

    /** Inside a room or its walls. */
    private static boolean inRoom(DelveLayout l, Cell c) {
        for (Box b : l.rooms()) {
            if (c.x() >= b.min().x() - 1 && c.x() <= b.max().x() + 1 && c.y() >= b.min().y() - 1
                    && c.y() <= b.max().y() + 1 && c.z() >= b.min().z() - 1 && c.z() <= b.max().z() + 1) return true;
        }
        return false;
    }
}
