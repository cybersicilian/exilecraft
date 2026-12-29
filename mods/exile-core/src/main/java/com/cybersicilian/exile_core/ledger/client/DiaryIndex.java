package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.calendar.CalendarSync;
import com.cybersicilian.exile_core.ledger.Diary.Kind;
import com.cybersicilian.exile_core.ledger.Diary.Line;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;

/** One searchable directory per leaf. Links use row identity, never a translated name or a list position. */
final class DiaryIndex {
    enum Tab {
        QUESTS, PEOPLE, HISTORY, HINTS;
        Component label() { return tr("diary." + name().toLowerCase(Locale.ROOT)); }
    }
    record Detail(Component heading, Component text, Entry link) {}

    static final class Entry {
        final Tab tab;
        final long day;
        final String mark;
        final Component title, subtitle;
        final List<Detail> details = new ArrayList<>();
        private String words;

        Entry(Tab tab, long day, String mark, Component title, Component subtitle) {
            this.tab = tab;
            this.day = day;
            this.mark = mark;
            this.title = title;
            this.subtitle = subtitle;
        }

        String words() {
            if (words == null) {
                StringBuilder all = new StringBuilder(title.getString()).append(' ').append(subtitle.getString());
                for (var d : details) all.append(' ').append(d.heading.getString()).append(' ').append(d.text.getString());
                words = Search.plain(all.toString());
            }
            return words;
        }
    }

    final Map<Tab, List<Entry>> rows = new EnumMap<>(Tab.class);

    DiaryIndex(LedgerView view, List<Line> lines) {
        for (Tab tab : Tab.values()) rows.put(tab, new ArrayList<>());
        Map<UUID, Entry> people = new HashMap<>();
        Set<UUID> givers = new HashSet<>();
        for (Line line : lines)
            if ((line.kind() == Kind.ACTIVE || line.kind() == Kind.READY || line.kind() == Kind.DONE)
                    && line.person() != null) givers.add(line.person());
        for (Line line : lines) {
            if (line.kind() != Kind.PERSON) continue;
            Entry person = add(Tab.PEOPLE, line.day(), givers.contains(line.person()) ? "!" : "•", line.title(),
                    line.body().getString().isBlank() ? line.by() : line.body());
            person.details.add(new Detail(tr("diary.seen", DiaryPage.when(line.day())), line.by(), null));
            people.put(line.person(), person);
        }
        Set<Component> objectives = new HashSet<>();
        for (Line line : lines) {
            if (line.kind() == Kind.SAID || line.kind() == Kind.PERSON) continue;
            boolean done = line.kind() == Kind.DONE, ready = line.kind() == Kind.READY;
            Entry person = people.get(line.person());
            Component by = person == null ? line.by() : person.title;
            boolean follow = line.kind() == Kind.FOLLOW_UP;
            Component state = tr(done ? "diary.done" : ready ? "diary.ready" : follow ? "diary.reply" : "diary.next");
            Entry job = add(done ? Tab.HISTORY : Tab.QUESTS, line.day(), done ? "✓" : ready ? "?" : follow ? "↩" : "!",
                    line.title(), by.getString().isBlank() ? state : by);
            job.details.add(new Detail(state, line.body(), null));
            if (done && line.day() != LedgerNotes.UNDATED)
                job.details.add(new Detail(DiaryPage.when(line.day()), Component.empty(), null));
            if (!line.extra().getString().isBlank()) job.details.add(new Detail(tr("diary.where"), line.extra(), null));
            if (person != null) {
                job.details.add(new Detail(tr(follow ? "diary.people" : "diary.giver"), by, person));
                job.details.add(person.details.getFirst());
                person.details.add(new Detail(state, line.title(), job));
            } else if (!by.getString().isBlank()) job.details.add(new Detail(tr("diary.source"), by, null));
            if (!done) objectives.add(line.body());
        }
        for (Line line : lines) {
            if (line.kind() != Kind.SAID) continue;
            Entry person = people.get(line.person());
            if (person == null) continue;
            Component heading = DiaryPage.when(line.day());
            if (!line.title().getString().isBlank()) heading = heading.copy().append(" · ").append(line.title());
            person.details.add(new Detail(heading, line.body(), null));
        }
        for (int i = 0; i < view.notes().size(); i++) {
            var note = view.notes().get(i);
            if (i < view.liveNotes()) {
                // An undertaking already in the tracker also contributes a title + objective to LedgerNotes.
                if (note.args().size() == 2 && objectives.contains(note.args().get(1))) continue;
                add(Tab.QUESTS, note.day(), "›", note.text(), tr("diary.current"));
            } else {
                boolean hint = i >= view.hintStart();
                add(hint ? Tab.HINTS : Tab.HISTORY, note.day(), hint ? "✦" : "•", note.text(), DiaryPage.when(note.day()));
            }
        }
        for (var place : view.places()) {
            long day = CalendarSync.clientDated(place.day());
            Entry entry = add(Tab.HISTORY, day, "⌖", Component.literal(place.name()), DiaryPage.when(day));
            Component kind = PlacesPage.kind(place.kind());
            entry.details.add(new Detail(kind, Component.literal(place.in()), null));
        }
        rows.get(Tab.HISTORY).sort(Comparator.comparingLong((Entry e) -> e.day).reversed()
                .thenComparing(e -> e.day == LedgerNotes.UNDATED ? e.title.getString() : ""));
        rows.get(Tab.HINTS).sort(Comparator.comparingLong((Entry e) -> e.day).reversed());
    }

    private Entry add(Tab tab, long day, String mark, Component title, Component subtitle) {
        Entry entry = new Entry(tab, day, mark, title, subtitle);
        rows.get(tab).add(entry);
        return entry;
    }
}
