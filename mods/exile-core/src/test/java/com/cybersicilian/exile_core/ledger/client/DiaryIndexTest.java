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

    @Test void newestDayFirstButQuestionsBeforeFollowUpsAndOnlyNamedTongues() {
        var id = UUID.randomUUID();
        var blank = Component.empty();
        var title = Component.translatable("job.chalk");
        var answer = Component.empty().append("A partly heard …").append("\n")
                .append(Component.translatable("exile_core.tongue.named", "Hedgespeech"));
        var view = new LedgerView(null, List.of(), List.of(), List.of(), List.of(), null, List.of(), 0, 0, List.of(),
                null, List.of(), null, null, List.of());
        var index = new DiaryIndex(view, List.of(
                new Line(Kind.READY, id, 6, title, Component.literal("Return"), blank, blank),
                row(Kind.PERSON, id, "Pip", "Fisher"),
                new Line(Kind.SAID, id, 6, Component.literal("And why?"), Component.literal("Rain."), blank, blank),
                new Line(Kind.SAID, id, 6, title, answer, blank, blank),
                new Line(Kind.SAID, id, 4, blank, Component.literal("Hello (not a label)"), blank, blank)));
        var person = index.rows.get(Tab.PEOPLE).getFirst();
        var job = index.rows.get(Tab.QUESTS).getFirst();
        assertEquals(List.of(6L, 4L), List.copyOf(person.days.keySet()));
        assertEquals(title, person.days.get(6L).getFirst().question());
        assertEquals("And why?", person.days.get(6L).getLast().question().getString());
        assertEquals("Hello (not a label)", person.days.get(4L).getFirst().reply().getString());
        assertEquals(List.of("Hedgespeech"), List.copyOf(person.tongues));
        assertTrue(person.words().contains("hedgespeech"));
        assertSame(person, job.contact);
        assertEquals("A partly heard …", job.context.reply().getString());
        assertTrue(job.words().contains("partly heard"));
        assertEquals(3, answer.getSiblings().size());
    }

    @Test void sketchesUseHeardComponentsNotTextOrUnseenOptions() {
        var person = new DiaryIndex.Entry(Tab.PEOPLE, 0, "!", Component.literal("Mara"),
                Component.empty().append(Component.translatable("exile_commons.trade.smith")));
        var job = new DiaryIndex.Entry(Tab.QUESTS, 0, "?", Component.translatable("exile_legends.favours.chalk.title"), person.title);
        job.contact = person;
        var hidden = Component.translatable("exile_legends.favours.chat.settler.supper.line");
        var question = new DiaryIndex.Exchange(hidden, Component.literal("pie"), "");
        person.days.put(12L, List.of(question));
        assertEquals(DiarySketch.FORGE, DiarySketch.of(job).left());
        assertEquals(DiarySketch.CHALK, DiarySketch.of(job).right());
        person.days.put(12L, List.of(question, new DiaryIndex.Exchange(Component.empty(), Component.empty().append(hidden), "")));
        assertEquals(DiarySketch.PIE, DiarySketch.of(job).left());
        person.days.put(11L, List.of(new DiaryIndex.Exchange(Component.empty(),
                Component.translatable("exile_legends.favours.kin.smallfolk.story"), "")));
        assertEquals(DiarySketch.PIE, DiarySketch.of(person).left());
        assertEquals(DiarySketch.CHALK, DiarySketch.of(job).fit(266, 90, 20).left());
        assertNull(DiarySketch.of(job).fit(266, 90, 20).right());
        assertEquals(DiarySketch.PIE, DiarySketch.of(person).fit(266, 0, 80).right());
        assertEquals(new DiarySketch.Spread(null, null), DiarySketch.of(job).fit(266, 65, 65));
        assertEquals(new DiarySketch.Spread(null, null), DiarySketch.of(job).fit(191, 100, 100));
    }
}
