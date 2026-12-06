package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Cell;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Corridor;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Thing;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Emergent dungeons laid out (docs/emergent-dungeons.md § Calls 2): every planned delve gets a box a room, a corridor a
 * passage and a floor cell a content, all inside its plot, no room breaking into another's walls, and every room
 * walkable from the entrance. One world seed lays a site one way; another world lays it another.
 */
class StoryLayoutTest {
    private static final long[] SEEDS = {1, 2, 3};
    /** Added to a world seed for the other world a site is laid in. */
    private static final long OTHER = 7919;
    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    @Test
    void everyDelveLaysOutWholeAndWalkable() {
        Director.Config cfg = Director.Config.defaults();
        int delves = 0, boxes = 0, corridors = 0, cells = 0, things = 0, differ = 0;
        Map<String, Integer> shells = new TreeMap<>();
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Delve d : Delves.plan(w, cfg)) {
                DelveLayout l = Layouts.lay(d, seed);
                assertEquals(l, Layouts.lay(d, seed), "one world, one layout: " + d.site());
                check(d, l);
                if (!l.equals(Layouts.lay(d, seed + OTHER))) differ++;
                delves++;
                boxes += l.rooms().size();
                corridors += l.corridors().size();
                cells += l.corridors().stream().mapToInt(c -> c.path().size()).sum();
                things += l.things().size();
                shells.merge(d.shell().name(), 1, Integer::sum);
            }
        }
        System.out.println("Layouts over seeds 1-3: " + delves + " delves " + shells + ", " + boxes + " rooms, "
                + corridors + " corridors (" + cells + " cells), " + things + " things; " + differ
                + " laid differently in another world");
        assertTrue(delves > 0, "some delves to lay");
        assertTrue(differ * 2 > delves, "another world lays most sites another way: " + differ + " of " + delves);
    }

    private static void check(Delve d, DelveLayout l) {
        String at = d.site() + " (" + d.shell() + ")";
        assertEquals(d.site(), l.site(), at);
        assertEquals(d.rooms().size(), l.rooms().size(), "a box a room: " + at);
        for (int i = 0; i < d.rooms().size(); i++) {
            Box b = l.rooms().get(i);
            assertEquals(d.rooms().get(i).id(), b.room(), "boxes in room order: " + at);
            assertTrue(b.min().x() <= b.max().x() && b.min().y() <= b.max().y() && b.min().z() <= b.max().z(), at);
            assertTrue(inPlot(b.min()) && inPlot(b.max()), "box in the plot: " + b + " " + at);
            for (Box o : l.rooms().subList(i + 1, l.rooms().size())) {
                assertFalse(meets(b, shell(o)) || meets(o, shell(b)), "boxes apart: " + b + " " + o + " " + at);
            }
        }

        assertEquals(d.passages().size(), l.corridors().size(), "a corridor a passage: " + at);
        for (int k = 0; k < d.passages().size(); k++) {
            Delve.Passage p = d.passages().get(k);
            Corridor c = l.corridors().get(k);
            assertEquals(p.from(), c.from(), at);
            assertEquals(p.to(), c.to(), at);
            assertFalse(c.path().isEmpty(), at);
            Box from = l.box(c.from()).orElseThrow(), to = l.box(c.to()).orElseThrow();
            assertTrue(atWall(from, c.path().get(0)), "leaves through its outer room's wall: " + c + " " + at);
            assertTrue(atWall(to, c.path().get(c.path().size() - 1)), "comes in through the inner's: " + c + " " + at);
            for (int s = 0; s < c.path().size(); s++) {
                Cell x = c.path().get(s);
                assertTrue(inPlot(x) && x.y() + 1 <= DelveLayout.HEIGHT - 2, "corridor in the plot: " + x + " " + at);
                if (s > 0) {
                    Cell y = c.path().get(s - 1);
                    assertEquals(1, Math.abs(x.x() - y.x()) + Math.abs(x.z() - y.z()), "a step across: " + c);
                    assertTrue(Math.abs(x.y() - y.y()) <= 1, "a stair, not a climb: " + c);
                }
                for (Box b : l.rooms()) {
                    assertFalse(b.contains(x), "a corridor runs outside the rooms: " + x + " in " + b + " " + at);
                    if (b.room() != c.from() && b.room() != c.to()) {
                        assertFalse(shell(b).contains(x), "clear of other rooms' walls: " + x + " " + b + " " + at);
                    }
                }
            }
        }

        Set<String> placed = new HashSet<>();
        for (Thing t : l.things()) {
            Room r = d.room(t.room()).orElseThrow();
            Box b = l.box(t.room()).orElseThrow();
            assertTrue(t.index() >= 0 && t.index() < r.contents().size(), "a content of its room: " + t);
            assertTrue(placed.add(t.room() + ":" + t.index()), "each content once: " + t);
            assertTrue(b.contains(t.at()) && t.at().y() == b.min().y(), "on its room's floor: " + t + " " + b);
            switch (r.contents().get(t.index())) {
                case Content.Lair x -> assertTrue(2 * t.at().z() >= b.min().z() + b.max().z(), "lair far in: " + t);
                case Content.Telling x -> assertEquals(b.max().z(), t.at().z(), "telling on the far wall: " + t);
                default -> { }
            }
        }
        assertEquals(d.contents().size(), l.things().size(), "a thing a content: " + at);
        for (Room r : d.rooms()) {
            Set<Cell> cells = new HashSet<>();
            l.things().stream().filter(t -> t.room() == r.id()).forEach(t -> assertTrue(cells.add(t.at()),
                    "one thing a cell: " + t + " " + at));
        }

        Box threshold = l.box(d.rooms(Room.Kind.THRESHOLD).get(0).id()).orElseThrow();
        Cell e = l.entrance();
        assertTrue(threshold.contains(e) && e.y() == threshold.min().y() && e.z() == threshold.min().z(),
                "entrance on the threshold's near side: " + e + " " + threshold);
        Set<Cell> reached = walk(l);
        for (Box b : l.rooms()) assertTrue(reached.contains(b.min()), "room " + b.room() + " walkable: " + at);
    }

    /** Every open cell walkable from the entrance: a step across, up or down one, or straight up or down. */
    private static Set<Cell> walk(DelveLayout l) {
        Set<Cell> open = new HashSet<>();
        for (Box b : l.rooms()) {
            for (int x = b.min().x(); x <= b.max().x(); x++) {
                for (int y = b.min().y(); y <= b.max().y(); y++) {
                    for (int z = b.min().z(); z <= b.max().z(); z++) open.add(new Cell(x, y, z));
                }
            }
        }
        l.corridors().forEach(c -> open.addAll(c.path()));
        Set<Cell> seen = new HashSet<>(List.of(l.entrance()));
        Deque<Cell> todo = new ArrayDeque<>(seen);
        while (!todo.isEmpty()) {
            Cell c = todo.poll();
            for (int dy = -1; dy <= 1; dy++) {
                for (int[] s : STEPS) visit(new Cell(c.x() + s[0], c.y() + dy, c.z() + s[1]), open, seen, todo);
                if (dy != 0) visit(new Cell(c.x(), c.y() + dy, c.z()), open, seen, todo);
            }
        }
        return seen;
    }

    private static void visit(Cell c, Set<Cell> open, Set<Cell> seen, Deque<Cell> todo) {
        if (open.contains(c) && seen.add(c)) todo.add(c);
    }

    private static boolean inPlot(Cell c) {
        return c.x() >= 1 && c.x() <= DelveLayout.PLOT - 2 && c.z() >= 1 && c.z() <= DelveLayout.PLOT - 2
                && c.y() >= 1 && c.y() <= DelveLayout.HEIGHT - 2;
    }

    /** A box grown by its walls, floor and ceiling. */
    private static Box shell(Box b) {
        return new Box(b.room(), new Cell(b.min().x() - 1, b.min().y() - 1, b.min().z() - 1),
                new Cell(b.max().x() + 1, b.max().y() + 1, b.max().z() + 1));
    }

    private static boolean meets(Box a, Box b) {
        return a.min().x() <= b.max().x() && b.min().x() <= a.max().x() && a.min().y() <= b.max().y()
                && b.min().y() <= a.max().y() && a.min().z() <= b.max().z() && b.min().z() <= a.max().z();
    }

    /** A cell in a box's wall line, a step across from inside the box. */
    private static boolean atWall(Box b, Cell c) {
        if (b.contains(c)) return false;
        for (int[] s : STEPS) if (b.contains(new Cell(c.x() + s[0], c.y(), c.z() + s[1]))) return true;
        return false;
    }
}
