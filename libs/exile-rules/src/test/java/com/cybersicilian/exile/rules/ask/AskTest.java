package com.cybersicilian.exile.rules.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** One ask model for every quest giver (#2490 M4): marks and shares decided once. */
class AskTest {
    static Ask ask(Ask.Kind kind, int done, long due) {
        return new Ask(kind, "a", UUID.randomUUID(), null, "grain", 4, done, due);
    }

    @Test
    void marksFromStandingAsks() {
        assertEquals(Ask.Phase.NONE, Ask.phase(List.of(), 1, a -> true));
        assertEquals(Ask.Phase.OFFER, Ask.phase(List.of(ask(Ask.Kind.DELIVERY, 0, 5)), 1, a -> false));
        assertEquals(Ask.Phase.READY, Ask.phase(List.of(ask(Ask.Kind.DELIVERY, 0, 5)), 1, a -> true));
        assertEquals(Ask.Phase.NONE, Ask.phase(List.of(ask(Ask.Kind.DELIVERY, 4, 5)), 1, a -> true), "met");
        assertEquals(Ask.Phase.NONE, Ask.phase(List.of(ask(Ask.Kind.DELIVERY, 0, 5)), 6, a -> true), "past due");
    }

    @Test
    void partiesShareQuestlinesAndBounties() {
        assertEquals(Ask.Share.PARTY, ask(Ask.Kind.BOUNTY, 0, 1).share());
        assertEquals(Ask.Share.PARTY, ask(Ask.Kind.UNDERTAKING, 0, 1).share());
        assertEquals(Ask.Share.GIVER, ask(Ask.Kind.RELIEF, 0, 1).share());
        assertEquals(Ask.Share.PARTY, Ask.share(Ask.Kind.HUNT));
        assertEquals(Ask.Share.PARTY, Ask.share(Ask.Kind.CLEAR));
        assertEquals(Ask.Share.GIVER, Ask.share(Ask.Kind.CALLING), "a calling's goods credit whoever hands them in");
        assertEquals(2, ask(Ask.Kind.ERRAND, 2, 1).remaining());
    }
}
