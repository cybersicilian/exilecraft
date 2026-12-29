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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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

    record Exchange(Component question, Component reply, String tongue) {
        // The language is disclosed by the TONGUE stage only when the listener recognizes it.
        // Keep the actual heard spans, including partial translations and their styling.
        static Exchange of(Line line) {
            var parts = line.body().getSiblings();
            int n = parts.size();
            if (n >= 2 && parts.getLast().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals("exile_core.tongue.named") && t.getArgs().length == 1
                    && parts.get(n - 2).getString().equals("\n")) {
                var heard = line.body().plainCopy();
                parts.subList(0, n - 2).forEach(heard::append);
                heard.setStyle(line.body().getStyle());
                Object name = t.getArgs()[0];
                return new Exchange(line.title(), heard, name instanceof Component c ? c.getString() : String.valueOf(name));
            }
            return new Exchange(line.title(), line.body(), "");
        }
    }

    static final class Entry {
        final Tab tab;
        final long day;
        final String mark;
        final Component title, subtitle;
        final List<Detail> details = new ArrayList<>();
        final Map<Long, List<Exchange>> days;
        final Set<String> tongues;
        net.minecraft.nbt.CompoundTag face;
        boolean decoded;
        java.util.function.Supplier<net.minecraft.resources.ResourceLocation> skin;
        Entry contact;
        Exchange context;
        private String words;

        Entry(Tab tab, long day, String mark, Component title, Component subtitle) {
            this.tab = tab;
            days = tab == Tab.PEOPLE ? new LinkedHashMap<>() : Map.of();
            tongues = tab == Tab.PEOPLE ? new LinkedHashSet<>() : Set.of();
            this.day = day;
            this.mark = mark;
            this.title = title;
            this.subtitle = subtitle;
        }

        String words() {
            if (words == null) {
                StringBuilder all = new StringBuilder(title.getString()).append(' ').append(subtitle.getString());
                for (var d : details) all.append(' ').append(d.heading.getString()).append(' ').append(d.text.getString());
                if (contact != null) all.append(' ').append(contact.subtitle.getString());
                if (context != null) all.append(' ').append(context.reply.getString());
                for (var day : days.entrySet()) {
                    all.append(' ').append(DiaryPage.when(day.getKey()).getString());
                    for (var e : day.getValue())
                        all.append(' ').append(e.question.getString()).append(' ').append(e.reply.getString()).append(' ').append(e.tongue);
                }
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
            person.details.add(new Detail(DiaryPage.lastSeen(line.day()), line.by(), null));
            person.face = line.portrait();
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
                job.contact = person;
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
            var exchange = Exchange.of(line);
            person.days.computeIfAbsent(line.day(), ignored -> new ArrayList<>()).add(exchange);
            if (!exchange.tongue.isBlank()) person.tongues.add(exchange.tongue);
        }
        // Archive arrives newest first. Keep recent days first but read each conversation in speaking order.
        for (Entry person : people.values()) {
            Map<Component, Exchange> latest = new HashMap<>();
            for (var day : person.days.values()) {
                for (var exchange : day) latest.putIfAbsent(exchange.question, exchange);
                java.util.Collections.reverse(day);
            }
            for (var part : person.details) {
                if (part.link == null || part.link.tab != Tab.QUESTS) continue;
                // A selected favour title is the actual button that elicited its terms.
                if (part.link.title.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents)
                    part.link.context = latest.get(part.link.title);
            }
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
