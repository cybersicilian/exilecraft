package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ledger.Diary.Kind;
import com.cybersicilian.exile_core.ledger.Diary.Line;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Tab;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class DiaryIndexTest {
    private static Line row(Kind kind, UUID id, String title, String body) {
        return new Line(kind, id, LedgerNotes.UNDATED, Component.literal(title), Component.literal(body),
                Component.literal("Bridge"), Component.empty());
    }

    @Test void sourceBoundariesAndCrossReferencesSurviveDuplicateNames() {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var notes = List.of(new LedgerNotes.Note("live", 30), new LedgerNotes.Note("past", LedgerNotes.UNDATED),
                new LedgerNotes.Note("hint", 32));
        var view = new LedgerView(null, List.of(), List.of(), List.of(), List.of(), null, notes, 1, 2, List.of(),
                null, List.of(), null, null, List.of());
        var index = new DiaryIndex(view, List.of(
                row(Kind.READY, b, "Seeds", "Return"),
                row(Kind.DONE, a, "Herd", "No pay"),
                row(Kind.PERSON, a, "Robin", "Farmer"),
                row(Kind.SAID, b, "For supper?", "Pâté"),
                row(Kind.PERSON, b, "Robin", "Fisher")));
        var people = index.rows.get(Tab.PEOPLE);
        var quests = index.rows.get(Tab.QUESTS);
        assertEquals(2, people.size());
        assertEquals(2, quests.size());
        assertEquals(2, index.rows.get(Tab.HISTORY).size());
        assertEquals(1, index.rows.get(Tab.HINTS).size());
        assertFalse(people.getFirst().words().contains("pate"));
        assertTrue(people.getLast().words().contains("pate"));
        assertEquals("?", quests.getFirst().mark);
        assertSame(people.getLast(), quests.getFirst().details.get(1).link());
        assertSame(quests.getFirst(), people.getLast().details.get(1).link());
        assertSame(index.rows.get(Tab.HISTORY).getFirst(), people.getFirst().details.get(1).link());
    }
}
