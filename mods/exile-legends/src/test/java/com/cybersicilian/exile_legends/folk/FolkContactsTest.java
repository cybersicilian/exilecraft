package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.WorkerContacts;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FolkContactsTest {
    private final Settlement town = new Settlement(new UUID(2, 1), "Bridge", 0);
    private final Townsperson hand = new Townsperson(new UUID(3, 1), null);
    private final Folk record = new Folk(hand.id, town.id, "Bri");

    @Test void readTheSameWarningAsTheCensusAndKeepTheRelationshipDirection() {
        var other = new UUID(5, 1);
        record.ties.put(other, new Tie(other, Tie.Kind.APPRENTICE, 2));
        record.looming = new Breaks.Looming(FolkRules.BlackMood.WALK_OUT, 4, null, "home", false);
        var view = FolkContacts.view(town, hand, record, 5);
        var truth = FolkRules.onMind(record, hand.needs, 5);
        assertTrue(view.warning());
        assertEquals("exile_legends.thought.looming.walk_out", view.message());
        assertEquals("exile_legends.thought." + truth.key(), view.message());
        assertEquals(truth.detail(), view.detail());
        assertEquals(WorkerContacts.Tie.APPRENTICE, view.tie(other));
        record.ties.clear();
        assertEquals(WorkerContacts.Tie.APPRENTICE, view.tie(other));
        assertEquals(WorkerContacts.Tie.NEIGHBOUR, FolkContacts.view(town, hand, record, 5).tie(other));
    }

    @Test void anUnknownOrTravellingPersonHasNoReport() {
        assertEquals(WorkerContacts.NONE, FolkContacts.view(town, hand, null, 5));
        record.town = null;
        assertEquals(WorkerContacts.NONE, FolkContacts.view(town, hand, record, 5));
        record.town = new UUID(4, 7);
        assertEquals(WorkerContacts.NONE, FolkContacts.view(town, hand, record, 5));
    }
}
