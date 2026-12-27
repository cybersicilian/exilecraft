package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.hints.HintQueue;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HintsTest {
    private static Hint hint(String id, String trigger, String match, int delay, int order, String replaces) {
        return new Hint(id, trigger, match, "text." + id, delay, order, replaces);
    }

    @Test
    void globMatchesIdsAndWildcards() {
        assertTrue(HintBook.glob("minecraft:oak_log", "minecraft:oak_log"));
        assertFalse(HintBook.glob("minecraft:oak_log", "minecraft:oak_logs"));
        assertTrue(HintBook.glob("*:*_crafting_stump", "exile_core:oak_crafting_stump"));
        assertTrue(HintBook.glob("*crafting_stump*", "exile_core:crafting_stump_birch"));
        assertFalse(HintBook.glob("*:*_crafting_stump", "exile_core:oak_log"));
        assertTrue(HintBook.glob("*", "anything"));
        assertFalse(HintBook.glob("a*a", "a"));
        assertTrue(HintBook.glob("a*a", "aa"));
        assertFalse(HintBook.glob("x", null));
    }

    @Test
    void firesUnseenMatchingHintsInOrder() {
        HintBook book = new HintBook(List.of(
                hint("c:b", "pickup", "#minecraft:logs", 0, 2, null),
                hint("c:a", "pickup", null, 0, 1, null),
                hint("c:z", "night", null, 0, 0, null)));
        List<Hint> fired = book.fired("pickup", Set.of(), m -> true);
        assertEquals(List.of("c:a", "c:b"), fired.stream().map(Hint::id).toList());
        assertEquals(List.of("c:a"), book.fired("pickup", Set.of(), m -> false).stream().map(Hint::id).toList());
        assertEquals(List.of("c:b"), book.fired("pickup", Set.of("c:a"), m -> true).stream().map(Hint::id).toList());
        assertTrue(book.fired("place", Set.of(), m -> true).isEmpty());
        assertTrue(book.listens("night"));
        assertFalse(book.listens("place"));
    }

    @Test
    void matchAlternatives() {
        HintBook book = new HintBook(List.of(hint("c:stone", "pickup", "minecraft:flint | *:*loose_*", 0, 0, null)));
        assertEquals(1, book.fired("pickup", Set.of(), m -> HintBook.glob(m, "exile_core:loose_andesite")).size());
        assertEquals(1, book.fired("pickup", Set.of(), m -> HintBook.glob(m, "minecraft:flint")).size());
        assertTrue(book.fired("pickup", Set.of(), m -> HintBook.glob(m, "minecraft:dirt")).isEmpty());
    }

    @Test
    void replacesDropsTheOtherHint() {
        HintBook book = new HintBook(List.of(
                hint("exile_core:first_death", "respawn", null, 0, 0, null),
                hint("exile_frontier:iteration_2", "respawn", null, 0, 0, "exile_core:first_death")));
        assertEquals(1, book.size());
        assertEquals("exile_frontier:iteration_2", book.fired("respawn", Set.of(), m -> true).get(0).id());
    }

    @Test
    void queueSpacesHintsAndHonoursDelay() {
        HintQueue q = new HintQueue();
        Hint now = hint("c:now", "t", null, 0, 1, null);
        Hint later = hint("c:later", "t", null, 40, 0, null);
        q.offer(later, 100);
        q.offer(now, 100);
        q.offer(now, 100);
        assertEquals("c:now", q.poll(100, 60).id());
        assertNull(q.poll(140, 60));
        assertEquals("c:later", q.poll(160, 60).id());
        assertTrue(q.isEmpty());
    }

    @Test
    void changingWorldWithdrawsSpatialHintsWithoutSpendingTheNextInterval() {
        HintQueue q = new HintQueue();
        Hint prior = hint("c:prior", "pickup", null, 0, 0, null);
        Hint place = new Hint("c:place", "look", null, "here", 0, 0, null, true);
        Hint creature = new Hint("c:creature", "look_entity", null, "who", 30, 0, null, true);
        Hint free = new Hint("c:free", "craft", null, "what", 0, 0, null, true);
        Hint diary = hint("c:diary", "night", null, 0, 0, null);
        q.offer(prior, 0);
        assertEquals(prior, q.poll(0, 80));
        q.offer(place, 1);
        q.offer(creature, 2);
        q.offer(free, 3);
        q.offer(free, 4);
        q.offer(diary, 5);
        q.discardIf(Set.of(place.id(), creature.id())::contains);
        assertNull(q.poll(79, 80));
        assertEquals(free, q.poll(80, 80));
        assertNull(q.poll(159, 80));
        assertEquals(diary, q.poll(160, 80));
        assertTrue(q.isEmpty());
        q.offer(place, 161);
        q.offer(place, 162);
        assertNull(q.poll(239, 80));
        assertEquals(place, q.poll(240, 80));
        assertTrue(q.isEmpty());
    }

    @Test
    void badHintsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Hint("x", "", null, "t", 0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new Hint("x", "t", null, "", 0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new Hint("x", "t", null, "k", -1, 0, null));
    }

    @Test
    void processHintsAreTooltipsAndReadAtAboutThreeWordsASecond() {
        assertFalse(hint("c:a", "pickup", null, 0, 0, null).tooltip());
        assertTrue(new Hint("c:b", "look", "*:*_crafting_stump", "k", 0, 0, null, true).tooltip());
        assertEquals(0, Hint.words(null));
        assertEquals(0, Hint.words("   "));
        assertEquals(4, Hint.words("  Hold use  on it "));
        assertEquals(5_000L, Hint.readingMillis(3));
        assertEquals(2_500L + 330L * 30, Hint.readingMillis(30));
        assertEquals(22_000L, Hint.readingMillis(500));
    }

    @Test
    void aThingCallsBackItsCardsSeenOrNot() {
        HintBook book = new HintBook(List.of(
                new Hint("c:pot_place", "place", "c:clay_pot", "k", 0, 2, null, true),
                new Hint("c:pot_look", "look", "c:clay_pot|c:iron_pot", "k", 0, 1, null, true),
                new Hint("c:pot_diary", "look", "c:clay_pot", "k", 0, 0, null),          // Diary only: no card
                new Hint("c:anything", "look", null, "k", 0, 0, null, true),            // about no thing
                new Hint("c:pot_eaten", "eat", "c:clay_pot", "k", 0, 0, null, true)));  // not a block trigger
        assertEquals(List.of("c:pot_look", "c:pot_place"),
                book.cards(List.of("look", "place"), m -> HintBook.glob(m, "c:clay_pot")).stream().map(Hint::id).toList());
        assertTrue(book.cards(List.of("look", "place"), m -> HintBook.glob(m, "c:stone")).isEmpty());
    }
}
