package com.cybersicilian.exile.rules.hints;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DiscoveryDeckTest {
    private final List<DiscoveryDeck.Lead> leads = DiscoveryDeck.parse(List.of(
            "a\t\t\tNew", "b\thint\t\tMentioned", "c\thint\ttool action\tUsed",
            "a\t\t\tduplicate", "broken", "x\t\t\t"));
    private final List<String> weights = DiscoveryDeck.tickets(leads, "hint"::equals, "action"::equals);

    @Test void characterEvidenceOutweighsAnAccountPrompt() {
        assertEquals(List.of("a", "a", "a", "a", "b", "b", "c"), weights);
        assertEquals(1, leads.getLast().weight(id -> false, "tool"::equals));
        assertEquals(4, leads.getLast().weight(id -> false, id -> false));
        assertEquals("", new DiscoveryDeck(List.of(), new Random(1)).next());
    }

    @Test void firstDrawFavorsNewSystemsIncludingNewPackEntries() {
        Random random = new Random(101);
        for (List<String> profile : List.of(weights, List.of("obsolete", "b", "b", "c"))) {
            int fresh = 0, mentioned = 0;
            for (int i = 0; i < 7000; i++) {
                DiscoveryDeck deck = new DiscoveryDeck(leads, random);
                deck.update(profile, true);
                switch (deck.next()) {
                    case "New" -> fresh++;
                    case "Mentioned" -> mentioned++;
                }
            }
            assertEquals(4000, fresh, 160);
            assertEquals(2000, mentioned, 160);
        }
    }

    @Test void progressPreservesThePassAndEveryoneStillGetsEveryClue() {
        DiscoveryDeck deck = new DiscoveryDeck(leads, new Random(19));
        String previous = null;
        for (List<String> profile : List.of(weights, List.of("a", "b", "c"), List.of("obsolete"))) {
            Set<String> seen = new HashSet<>();
            String first = deck.next();
            assertNotEquals(previous, first);
            seen.add(first);
            deck.update(profile, false);
            seen.add(deck.next());
            previous = deck.next();
            seen.add(previous);
            assertEquals(Set.of("New", "Mentioned", "Used"), seen);
        }
    }

    @Test void switchingCharacterStartsAFreshPassEvenAtIdenticalWeights() {
        DiscoveryDeck deck = new DiscoveryDeck(leads, new Random(58));
        deck.update(weights, true);
        deck.next();
        String last = deck.next();
        deck.update(weights, true);
        String first = deck.next();
        assertNotEquals(last, first);
        assertEquals(Set.of("New", "Mentioned", "Used"), Set.of(first, deck.next(), deck.next()));
    }
}
