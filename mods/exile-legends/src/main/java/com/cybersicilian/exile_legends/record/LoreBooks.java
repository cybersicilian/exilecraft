package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Authored lore books from the Founding Record, in the lore-book format of docs/worldgen.md "Lore books" (id, kind,
 * title, author, act, text; kinds as Exile Core's: journal, letter, field_notes), plus {@code home}: the Record site
 * slot the book belongs on (its writer's post), where {@link RecordShelves} puts it once the slot is bound. Pure; the
 * same Record and templates give the same books.
 */
public final class LoreBooks {
    private LoreBooks() {}

    public record Book(String id, String kind, String title, String author, int act, String text, String home) {
        /** The book as one JSON object, the format Exile Core's book item (#45) reads. */
        public String toJson() {
            return "{\"id\":" + q(id) + ",\"kind\":" + q(kind) + ",\"title\":" + q(title) + ",\"author\":" + q(author)
                    + ",\"act\":" + act + ",\"text\":" + q(text) + (home == null ? "" : ",\"home\":" + q(home)) + "}";
        }
    }

    /** Practical lines a smith or keeper would leave for whoever came next: lore that is also a hint. */
    private static final String[] FIELD_NOTES = {
            "Where the stone sweats, it is carrying water from somewhere. Stop it with clay or packed mud before you cut further, or you will be bailing all winter.",
            "Tin and lead run soft at the first real heat. Do not line a lava pit with either; I lost a good sluice that way.",
            "Rats come to an open store and nowhere else. Keep the grain lidded and keep a cat, and the post will not sicken.",
            "Copper greens where the air is wet. That is only the skin; scrape it and the metal underneath is sound.",
            "The deep has things living in it that the Starfall woke. They keep to their own depth. So should you, unless you mean to end one.",
            "A bell that will not hold its note has a crack you cannot see. Tap it dry, listen, and file at the dull side.",
            "Hay catches from a stove's side wall, or a campfire's. Keep it a body's length off the hearth.",
    };

    /**
     * Writes the books: a daybook per archivist (what they lived through, in Chronicle lines), a letter from each
     * keeper who left a post, and a field note per smith. {@code templates} are the Chronicle's kind-to-template map.
     */
    public static List<Book> write(FoundingRecord.Result record, Map<String, String> templates) {
        Random rng = new Random(record.seed() ^ 0xB00C5L);
        List<Book> out = new ArrayList<>();
        int n = 0;
        for (FoundingRecord.Figure f : record.figures()) {
            List<FoundingRecord.Event> lived = new ArrayList<>();
            for (FoundingRecord.Event e : record.events()) {
                int y = e.yearBefore();
                if (y <= f.bornYear - 16 && (f.diedYear == 0 || y >= f.diedYear)) lived.add(e);
            }
            if (f.role == FoundingRecord.Role.ARCHIVIST && !lived.isEmpty()) {
                StringBuilder text = new StringBuilder("Kept for the order's archive by ").append(f.name()).append(".\n\n");
                int step = Math.max(1, lived.size() / 6);
                for (int i = 0; i < lived.size() && i / step < 6; i += step) {
                    FoundingRecord.Event e = lived.get(i);
                    text.append(line(e, templates)).append("\n\n");
                }
                text.append(f.diedYear > 0 ? "The hand changes here." : "I am taking this down with me. Someone should know.");
                out.add(new Book(id(n++, "daybook", f), "journal", "The " + f.family + " Daybook", f.name(), 0,
                        text.toString().trim(), "foundry:0"));
            }
            for (FoundingRecord.Event e : record.events()) {
                if (!e.kind().equals("record_post_abandoned") || e.figures().isEmpty() || e.figures().get(0) != f.id) continue;
                FoundingRecord.Figure to = nearest(record, f);
                String place = e.args().getOrDefault("place", "the post");
                String text = (to == null ? "To whoever reads this" : "To " + to.name()) + ",\n\n"
                        + "I have closed the shutters on " + place + " " + e.args().getOrDefault("why", "") + ". "
                        + "The chart table is as I left it; the last readings are on the top sheet, and they are honest. "
                        + "I am not proud of going. I would be less proud of staying to be found in spring.\n\n"
                        + "There is dry kindling under the bunk. Leave some for the next one.\n\n- " + f.given;
                out.add(new Book(id(n++, "letter", f), "letter", "A Letter Left at " + place, f.name(), 0, text,
                        e.args().get("site")));
            }
            if (f.role == FoundingRecord.Role.SMITH) {
                String note = FIELD_NOTES[rng.nextInt(FIELD_NOTES.length)];
                String home = f.site >= 0 ? record.site(f.site).kind().id() + ":" + f.site : null;
                out.add(new Book(id(n++, "notes", f), "field_notes", "Notes from " + f.family + "'s Bench", f.name(), 0,
                        note + "\n\n- " + f.name() + ", smith", home));
            }
        }
        return out;
    }

    /** "Twelve years before the Wake, the tuning tower at Bellmere fell..." */
    public static String line(FoundingRecord.Event e, Map<String, String> templates) {
        String t = templates.get(e.kind());
        String body = t != null ? ChronicleText.fill(t, e.args()) : e.kind().replace('_', ' ');
        return ChronicleText.when(e.day()) + ", " + body;
    }

    private static FoundingRecord.Figure nearest(FoundingRecord.Result r, FoundingRecord.Figure f) {
        FoundingRecord.Figure best = null;
        int rank = Integer.MAX_VALUE;
        for (FoundingRecord.Relation rel : r.relationsOf(f.id)) {
            int k = switch (rel.kind()) { case SPOUSE -> 0; case SIBLING -> 1; case MENTOR -> 2; case RIVAL -> 9; };
            if (k < rank) {
                rank = k;
                best = r.figure(rel.a() == f.id ? rel.b() : rel.a());
            }
        }
        return rank < 9 ? best : null;
    }

    private static String id(int n, String what, FoundingRecord.Figure f) {
        return "exile_legends:record/" + n + "_" + what + "_" + f.family.toLowerCase(Locale.ROOT);
    }

    static String q(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.append('"').toString();
    }
}
