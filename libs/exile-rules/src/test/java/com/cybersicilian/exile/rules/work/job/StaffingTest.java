package com.cybersicilian.exile.rules.work.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StaffingTest {
    private static final Map<String, String> ROOMS = Map.of("farmer", "farmhouse", "fisher", "farmhouse",
            "woodcutter", "workshop", "smith", "workshop");

    private static UUID id(int n) {
        return new UUID(0, n);
    }

    private static Staffing.Worker worker(int n, String trade) {
        return new Staffing.Worker(id(n), trade, true, t -> 1);
    }

    private static Staffing.Worker skilled(int n, String trade, String at, int level) {
        return new Staffing.Worker(id(n), trade, true, t -> t.equals(at) ? level : 1);
    }

    private static Map<String, Integer> free(int farmhouse, int workshop) {
        Map<String, Integer> free = new HashMap<>();
        free.put("farmhouse", farmhouse);
        free.put("workshop", workshop);
        return free;
    }

    @Test
    void aPostDraftsTheJoblessBeforeAnyoneAtWork() {
        JobBook book = new JobBook();
        book.posts("woodcutter", 1);
        var changes = Staffing.plan(List.of(worker(1, "farmer"), worker(2, null)), book, ROOMS::get, free(2, 2));
        assertEquals(Map.of(id(2), Optional.of("woodcutter")), changes);
    }

    @Test
    void amongTheWorkingTheBestAtTheTradeIsDrafted() {
        JobBook book = new JobBook();
        book.posts("smith", 1);
        var changes = Staffing.plan(List.of(worker(1, "farmer"), skilled(2, "farmer", "smith", 30)), book, ROOMS::get, free(0, 1));
        assertEquals(Map.of(id(2), Optional.of("smith")), changes);
    }

    @Test
    void aPostIsNotFilledFromATradeAtItsOwnPosts() {
        JobBook book = new JobBook();
        book.posts("farmer", 1);
        book.posts("woodcutter", 1);
        var changes = Staffing.plan(List.of(worker(1, "farmer")), book, ROOMS::get, free(1, 2));
        assertTrue(changes.isEmpty(), "the only farmer holds the farmer's post");
    }

    @Test
    void aPostWaitsForARoom() {
        JobBook book = new JobBook();
        book.posts("woodcutter", 2);
        Map<String, Integer> free = free(2, 1);
        var changes = Staffing.plan(List.of(worker(1, null), worker(2, null)), book, ROOMS::get, free);
        assertEquals(1, changes.size());
        assertEquals(0, free.get("workshop"));
    }

    @Test
    void aClosedTradeLetsItsPeopleGoButNotAFounder() {
        JobBook book = new JobBook();
        book.close("fisher", true);
        Staffing.Worker founder = new Staffing.Worker(id(2), "fisher", false, t -> 1);
        Map<String, Integer> free = free(0, 0);
        var changes = Staffing.plan(List.of(worker(1, "fisher"), founder), book, ROOMS::get, free);
        assertEquals(Map.of(id(1), Optional.empty()), changes);
        assertEquals(1, free.get("farmhouse"));
    }

    @Test
    void aPinMovesAPersonAndHoldsThem() {
        JobBook book = new JobBook();
        book.pin(id(1), "smith");
        var changes = Staffing.plan(List.of(worker(1, "woodcutter")), book, ROOMS::get, free(0, 0));
        assertEquals(Map.of(id(1), Optional.of("smith")), changes, "one workshop place frees as the other is taken");
        assertTrue(Staffing.held(book, id(1), "smith", 5));
    }

    @Test
    void theMarketMaySpareOnlyThoseBeyondThePosts() {
        JobBook book = new JobBook();
        book.posts("farmer", 2);
        assertTrue(Staffing.held(book, id(1), "farmer", 2));
        assertFalse(Staffing.held(book, id(1), "farmer", 3));
        assertFalse(Staffing.held(book, id(1), null, 0));
    }

    @Test
    void closingATradeClearsItsPosts() {
        JobBook book = new JobBook();
        book.posts("farmer", 3);
        book.close("farmer", true);
        assertEquals(0, book.posts("farmer"));
        book.posts("smith", 1000);
        assertEquals(JobBook.MAX_POSTS, book.posts("smith"));
    }
}
