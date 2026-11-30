package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.leads.Chapter;
import com.cybersicilian.exile.rules.leads.Lead;
import com.cybersicilian.exile.rules.leads.LeadBook;
import com.cybersicilian.exile.rules.leads.LeadBook.Event;
import com.cybersicilian.exile.rules.leads.LeadBook.Type;
import com.cybersicilian.exile.rules.leads.LeadProgress;
import com.cybersicilian.exile.rules.leads.Step;
import com.cybersicilian.exile.rules.leads.Step.Kind;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class LeadsTest {
    private static final Chapter LANDFALL = new Chapter("c:landfall", 0, "t.landfall", "t.landfall.closing");
    private static final Chapter TOLLING = new Chapter("c:tolling", 1, "t.tolling", null);

    private static Step trig(String trigger, String match, int count) { return new Step(Kind.TRIGGER, trigger, match, count, null, null); }

    private static Step have(String match, int count) { return new Step(Kind.HAVE, null, match, count, null, null); }

    private static Lead lead(String id, String chapter, List<String> after, Step early, boolean ordered, Step... steps) {
        return new Lead(id, chapter, 0, "t." + id, "b." + id, null, List.of(steps), ordered, after, early,
                List.of("c:note_" + id), List.of("c:knows_" + id), List.of());
    }

    private static Predicate<String> is(String id) { return m -> HintBook.glob(m, id); }

    private static long count(List<Event> evs, Type t) { return evs.stream().filter(e -> e.type() == t).count(); }

    @Test
    void rootsOpenAtStartAndOthersWait() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:wake", "c:landfall", List.of(), null, false, trig("exile_frontier:wake", null, 1)),
                lead("c:hands", "c:landfall", List.of("c:wake"), null, false, have("minecraft:oak_log", 3))));
        LeadProgress p = new LeadProgress();
        List<Event> evs = book.settle(p);
        assertEquals(1, count(evs, Type.OPENED));
        assertTrue(p.isOpen("c:wake"));
        assertFalse(p.isOpen("c:hands"));
        evs = book.tally(p, Kind.TRIGGER, "exile_frontier:wake", m -> true, 1);
        assertTrue(p.isClosed("c:wake"));
        assertTrue(p.isOpen("c:hands"));
        assertEquals(1, count(evs, Type.STEP));
        assertEquals(1, count(evs, Type.CLOSED));
        assertEquals(1, count(evs, Type.OPENED));
    }

    @Test
    void stepsDoneEarlyAreTickedWhenTheLeadOpens() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:stump", "c:landfall", List.of(), null, false, trig("place", "*:*_crafting_stump", 1)),
                lead("c:twist", "c:landfall", List.of("c:stump"), null, false, trig("craft", "exile_tinkers:cordage", 2))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        // cordage twisted twice before the stump was ever placed
        List<Event> evs = book.tally(p, Kind.TRIGGER, "craft", is("exile_tinkers:cordage"), 1);
        assertTrue(evs.isEmpty(), "nothing shows for a lead not yet written in");
        book.tally(p, Kind.TRIGGER, "craft", is("exile_tinkers:cordage"), 1);
        assertFalse(p.isOpen("c:twist"));
        evs = book.tally(p, Kind.TRIGGER, "place", is("exile_core:oak_crafting_stump"), 1);
        assertTrue(p.isClosed("c:stump"));
        assertTrue(p.isClosed("c:twist"), "the ticked lead closes the moment it is written");
        assertEquals(2, count(evs, Type.CLOSED));
        assertEquals(1, count(evs, Type.CHAPTER_CLOSED));
    }

    @Test
    void earlyStepOpensAheadOfOrder() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:fire", "c:landfall", List.of(), null, false, trig("place", "#minecraft:campfires", 1)),
                lead("c:copper", "c:landfall", List.of("c:fire"), trig("pickup", "*:*native_copper*", 1), false,
                        have("exile_core:crucible", 1))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        assertFalse(p.isOpen("c:copper"));
        List<Event> evs = book.tally(p, Kind.TRIGGER, "pickup", is("exile_tinkers:native_copper"), 1);
        assertTrue(p.isOpen("c:copper"));
        assertEquals(1, count(evs, Type.OPENED));
        assertFalse(p.isClosed("c:fire"));
    }

    @Test
    void earlyOnlyLeadIsHiddenUntilFound() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:hide", "c:landfall", List.of(), trig("pickup", "minecraft:leather", 1), false, have("exile_core:hide_sack", 1))));
        LeadProgress p = new LeadProgress();
        assertTrue(book.settle(p).isEmpty());
        book.tally(p, Kind.TRIGGER, "pickup", is("minecraft:leather"), 1);
        assertTrue(p.isOpen("c:hide"));
    }

    @Test
    void stateStepsKeepTheirBestAndNeverComeUndone() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:logs", "c:landfall", List.of(), null, false, have("#minecraft:logs", 3), have("minecraft:stick", 4))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        book.read(p, Kind.HAVE, s -> s.match().equals("#minecraft:logs") ? 2 : 0);
        assertEquals(2, p.count("c:logs", 0));
        book.read(p, Kind.HAVE, s -> 0);   // dropped them
        assertEquals(2, p.count("c:logs", 0));
        List<Event> evs = book.read(p, Kind.HAVE, s -> s.match().equals("#minecraft:logs") ? 9 : 0);
        assertEquals(3, p.count("c:logs", 0), "capped at the step's count");
        assertEquals(1, count(evs, Type.STEP));
        assertFalse(p.isClosed("c:logs"));
        evs = book.read(p, Kind.HAVE, s -> 4);
        assertTrue(p.isClosed("c:logs"));
        assertEquals(1, count(evs, Type.CLOSED));
    }

    @Test
    void orderedStepsCountOnlyInTurn() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:kiln", "c:landfall", List.of(), null, true,
                        trig("place", "exile_core:pit_kiln", 1), have("exile_core:crock", 1))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        book.read(p, Kind.HAVE, s -> 1);
        assertEquals(0, p.count("c:kiln", 1), "the crock doesn't count before the kiln");
        book.tally(p, Kind.TRIGGER, "place", is("exile_core:pit_kiln"), 1);
        book.read(p, Kind.HAVE, s -> 1);
        assertTrue(p.isClosed("c:kiln"));
    }

    @Test
    void tallyCountsAmountAndSkipsOtherTriggers() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:fibre", "c:landfall", List.of(), null, false, trig("pickup", "exile_tinkers:plant_fibre", 6))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        book.tally(p, Kind.TRIGGER, "craft", is("exile_tinkers:plant_fibre"), 5);
        assertEquals(0, p.count("c:fibre", 0));
        book.tally(p, Kind.TRIGGER, "pickup", is("exile_tinkers:plant_fibre"), 4);
        assertEquals(4, p.count("c:fibre", 0));
        book.tally(p, Kind.TRIGGER, "pickup", is("exile_tinkers:plant_fibre"), 4);
        assertTrue(p.isClosed("c:fibre"));
    }

    @Test
    void kindKillListensWithoutTrigger() {
        LeadBook book = new LeadBook(List.of(TOLLING), List.of(
                lead("c:ring", "c:tolling", List.of(), null, false, new Step(Kind.KILL, null, "exile_frontier:tolling_ring", 1, null, null))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        assertTrue(book.listens(p, Kind.KILL, null));
        assertFalse(book.listens(p, Kind.TRIGGER, "pickup"));
        book.tally(p, Kind.KILL, null, is("exile_frontier:tolling_ring"), 1);
        assertTrue(p.isClosed("c:ring"));
        assertFalse(book.listens(p, Kind.KILL, null), "a closed lead listens to nothing");
    }

    @Test
    void chaptersCloseOnceAndOrderByAct() {
        LeadBook book = new LeadBook(List.of(TOLLING, LANDFALL), List.of(
                lead("c:a", "c:landfall", List.of(), null, false, trig("night", null, 1)),
                lead("c:b", "c:tolling", List.of("c:a"), null, false, trig("night", null, 1))));
        assertEquals("c:landfall", book.chapters().iterator().next().id());
        LeadProgress p = new LeadProgress();
        book.settle(p);
        List<Event> evs = book.tally(p, Kind.TRIGGER, "night", m -> true, 1);
        // b's step is counted while b is still unwritten, so the one night closes both, each chapter once
        assertTrue(p.isClosed("c:a"));
        assertTrue(p.isClosed("c:b"));
        assertEquals(2, count(evs, Type.CHAPTER_CLOSED));
        assertTrue(book.tally(p, Kind.TRIGGER, "night", m -> true, 1).isEmpty());
        assertTrue(p.chaptersClosed().contains("c:landfall"));
    }

    @Test
    void missingLeadsNeverBlockAndUnknownChaptersAreReported() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:x", "c:landfall", List.of("other_mod:gone"), null, false, trig("night", null, 1)),
                lead("c:y", "c:nowhere", List.of(), null, false, trig("night", null, 1))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        assertTrue(p.isOpen("c:x"));
        assertNull(book.lead("c:y"));
        assertEquals(2, book.problems().size());
    }

    @Test
    void pinningOnlyOpenLeadsAndUnpinOnClose() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:a", "c:landfall", List.of(), null, false, trig("night", null, 1)),
                lead("c:b", "c:landfall", List.of("c:a"), null, false, trig("eat", null, 1))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        assertFalse(p.pin("c:b"));
        assertTrue(p.pin("c:a"));
        book.tally(p, Kind.TRIGGER, "night", m -> true, 1);
        assertNull(p.pinned());
    }

    @Test
    void watchingListsUndoneStateSteps() {
        LeadBook book = new LeadBook(List.of(LANDFALL), List.of(
                lead("c:a", "c:landfall", List.of(), have("minecraft:clay_ball", 1), false, have("exile_core:crock", 1)),
                lead("c:b", "c:landfall", List.of(), null, false, have("minecraft:stick", 2), trig("eat", null, 1))));
        LeadProgress p = new LeadProgress();
        book.settle(p);
        assertEquals(3, book.watching(p, Kind.HAVE).size(), "steps of unopened leads and early steps are watched");
        book.read(p, Kind.HAVE, s -> s.match().equals("minecraft:stick") ? 2 : 0);
        assertEquals(2, book.watching(p, Kind.HAVE).size());
    }

    @Test
    void badDataIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Step(Kind.TRIGGER, null, null, 1, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Step(Kind.HAVE, null, null, 1, null, null));
        assertThrows(IllegalArgumentException.class, () -> Kind.of("teleport"));
        assertThrows(IllegalArgumentException.class, () -> lead("c:a", "c:landfall", List.of("c:a"), null, false, trig("night", null, 1)));
        assertEquals(Kind.HAVE, Kind.of("obtain"));
        assertEquals("minecraft:stick", have("minecraft:stick", 1).sketch());
        assertNull(have("#minecraft:logs", 1).sketch());
    }

    @Test
    void theActIsOnePastTheLatestClosedChapter() {
        LeadBook book = new LeadBook(List.of(LANDFALL, TOLLING), List.of());
        LeadProgress p = new LeadProgress();
        assertEquals(0, book.act(p));
        p.restoreChapterClosed("c:landfall");
        assertEquals(1, book.act(p));
        p.restoreChapterClosed("c:tolling");
        assertEquals(2, book.act(p));
        p.restoreChapterClosed("c:gone");
        assertEquals(2, book.act(p), "a chapter no longer in the book counts for nothing");
    }
}
