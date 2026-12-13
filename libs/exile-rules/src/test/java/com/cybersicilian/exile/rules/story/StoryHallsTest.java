package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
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
 * The puzzle gate (Ian, 2026-12-11, #3158): a hoard down a passage is shut by one gate, its dials on walls before it,
 * its answer on the threshold's wall and seeded by world and site.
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

    @Test
    void aGateShutsTheHoardAndItsAnswerHangsAtTheThreshold() {
        Director.Config cfg = Director.Config.defaults();
        int hoards = 0, gates = 0, differ = 0;
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            for (Delve d : Delves.plan(w, cfg)) {
                DelveLayout l = Layouts.lay(d, seed);
                Optional<Halls.Gate> g = l.halls().gate();
                boolean hoarded = d.rooms(Delve.Room.Kind.HOARD).stream().anyMatch(r -> r.depth() > 0);
                if (!hoarded) {
                    assertTrue(g.isEmpty(), "no gate without a hoard down a passage: " + d.site());
                    continue;
                }
                hoards++;
                if (g.isEmpty()) continue;
                gates++;
                check(d, l, g.get());
                Optional<Halls.Gate> other = Layouts.lay(d, seed + OTHER).halls().gate();
                if (other.isPresent() && !other.get().answer().equals(g.get().answer())) differ++;
            }
        }
        System.out.println("Gates over seeds 1-3: " + gates + " of " + hoards + " hoards down a passage; " + differ
                + " with another answer in another world");
        assertTrue(gates * 10 >= hoards * 9, "nearly every hoard down a passage has its gate: " + gates + " of " + hoards);
    }

    @Test
    void aMadeUpTombsGateIsSeededByWorldAndSite() {
        Set<List<Integer>> answers = new HashSet<>();
        for (long seed = 1; seed <= 40; seed++) {
            Delve d = tomb(3158);
            DelveLayout l = Layouts.lay(d, seed);
            Optional<Halls.Gate> g = l.halls().gate();
            assertTrue(g.isPresent(), "a tomb with a hoard two rooms down has its gate, seed " + seed);
            check(d, l, g.get());
            assertEquals(g, Layouts.lay(d, seed).halls().gate(), "one world, one gate");
            answers.add(g.get().answer());
        }
        assertTrue(answers.size() > 20, "worlds differ in their answer: " + answers.size() + " answers in 40 worlds");
        Set<List<Integer>> bySite = new HashSet<>();
        for (int site = 1; site <= 40; site++) {
            bySite.add(Layouts.lay(tomb(site), 7L).halls().gate().orElseThrow().answer());
        }
        assertTrue(bySite.size() > 20, "sites differ in their answer: " + bySite.size() + " answers at 40 sites");
    }

    /** A threshold, a burial room below it and a hoard below that. */
    private static Delve tomb(int site) {
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.ABANDONED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.BURIAL, 1, Delve.Room.Size.MEDIUM, List.of()),
                new Delve.Room(2, Delve.Room.Kind.HOARD, 2, Delve.Room.Size.SMALL, List.of()));
        return new Delve(new Ref.SiteRef(new Ids.SiteId(site)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 60, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1), new Delve.Passage(1, 2)));
    }

    private static void check(Delve d, DelveLayout l, Halls.Gate g) {
        Corridor c = l.corridors().get(g.corridor());
        Delve.Room hoard = d.room(c.to()).orElseThrow();
        assertEquals(Delve.Room.Kind.HOARD, hoard.kind(), "the gate's passage leads into a hoard: " + g);
        assertEquals(c.path().get(c.path().size() - 1), g.at(), "the bars stand in the hoard's doorway: " + g);
        Cell before = c.path().get(c.path().size() - 2);
        assertEquals(g.at().x(), before.x(), "the passage runs along z into the hoard, so the bars span x: " + g);
        Set<Cell> air = air(l);
        assertEquals(Halls.Gate.DIALS, g.dials().size(), "three dials: " + g);
        assertEquals(Halls.Gate.DIALS, g.clue().size(), "three signs: " + g);
        assertEquals(Halls.Gate.DIALS, g.answer().size(), "a bearing for each: " + g);
        Set<Halls.Dial> hung = new HashSet<>(g.dials());
        hung.addAll(g.clue());
        assertEquals(2 * Halls.Gate.DIALS, hung.size(), "each on a place of its own: " + g);
        Box hb = l.box(hoard.id()).orElseThrow();
        for (Halls.Dial dial : g.dials()) {
            assertEquals(1, Math.abs(dial.dx()) + Math.abs(dial.dz()), "faces one way: " + dial);
            assertTrue(air.contains(dial.at()), "a dial hangs where someone can stand: " + dial);
            assertFalse(air.contains(dial.wall()), "on a wall nobody walks through: " + dial);
            assertFalse(hb.contains(dial.at()), "outside the hoard it shuts: " + dial);
            assertFalse(dial.at().equals(new Cell(g.at().x(), g.at().y() + 1, g.at().z())), "not in the gate: " + dial);
        }
        for (Halls.Niche n : l.halls().niches()) {
            for (Halls.Dial dial : g.dials()) assertFalse(n.at().equals(dial.wall()), "no niche cut behind a dial: " + n);
        }
        Box th = l.box(d.rooms(Delve.Room.Kind.THRESHOLD).get(0).id()).orElseThrow();
        for (int i = 0; i < g.clue().size(); i++) {
            Halls.Dial sign = g.clue().get(i);
            assertTrue(th.contains(sign.at()), "the answer hangs in the threshold: " + sign);
            assertFalse(th.contains(sign.wall()) || air.contains(sign.wall()), "on its wall: " + sign);
            assertTrue(sign.at().y() > th.min().y(), "off the floor: " + sign);
            if (i > 0) {
                Halls.Dial last = g.clue().get(i - 1);
                assertEquals(1, Math.abs(sign.at().x() - last.at().x()) + Math.abs(sign.at().z() - last.at().z()),
                        "the signs stand in a row: " + g.clue());
                assertEquals(last.at().y(), sign.at().y(), "at one height: " + g.clue());
            }
        }
        for (int bearing : g.answer()) {
            assertTrue(bearing >= 1 && bearing < Halls.Gate.SIGNS, "a bearing a dial can show, never where it starts: " + bearing);
        }
        assertTrue(g.opens(g.answer()), "the answer opens it");
        assertFalse(g.opens(List.of(0, 0, 0)), "untouched dials do not");
        List<Integer> off = new java.util.ArrayList<>(g.answer());
        off.set(0, (off.get(0) + 1) % Halls.Gate.SIGNS);
        assertFalse(g.opens(off), "one dial off does not");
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
