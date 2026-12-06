package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EventBudgetTest {
    @Test void spacesEventsAndLimitsEachRivalPerSeason() {
        Pacing pace = Pacing.defaults();
        Tension t = pace.fresh();
        for (int day = 0; day < 5; day++) t = pace.seen(t, day);
        PersonId rival = new PersonId(7), other = new PersonId(8);
        EventBudget.State s = EventBudget.State.empty();
        s = EventBudget.delivered(s, 10, 1, Tone.THREAT, rival, pace, t);
        assertFalse(EventBudget.may(s, 10, 1, Tone.NEWS, null, pace, t));
        assertFalse(EventBudget.may(s, 11, 1, Tone.NEWS, null, pace, t));
        assertFalse(EventBudget.may(s, 12, 1, Tone.THREAT, rival, pace, t));
        assertTrue(EventBudget.may(s, 12, 1, Tone.THREAT, other, pace, t));
        assertTrue(EventBudget.may(s, 12, 2, Tone.THREAT, rival, pace, t));
        assertThrows(IllegalArgumentException.class, () -> EventBudget.delivered(
                EventBudget.State.empty(), 0, 0, Tone.THREAT, rival, pace, pace.fresh()));
    }
}
