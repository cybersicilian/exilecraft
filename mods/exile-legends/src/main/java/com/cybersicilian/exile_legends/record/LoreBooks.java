package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.urun.GroveTally;
import com.cybersicilian.exile.rules.urun.Urun;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Authored lore books from the Founding Record (#3277; docs/lore-generation.md rule 4: text says only what happened),
 * in the lore-book format of docs/worldgen.md (id, kind, title, author, act, text), plus {@code home}: the Record site
 * slot the book belongs on, where {@link RecordShelves} puts it once bound.
 *
 * <p>Every book renders purely from the realm ledger's {@link SiteAccount}s and the authored Starfall spine, with zero
 * {@code Random} calls and zero invented names or dates, so {@code Wording.unbacked} finds nothing against the accounts
 * and a tower's log tells the exact same fall as the Chronicle.
 */
public final class LoreBooks {
    /** Most site books written per world (after the Foundry Archive), prioritizing sites with falls and Chronicle lines. */
    static final int SITE_BOOK_CAP = 12;
    /** Most Chronicle lines carried into the Foundry Archive daybook. */
    static final int ARCHIVE_LINES = 6;
    /** Most Chronicle lines carried into a single site's book. */
    static final int SITE_LINES = 4;

    /** Practical craft notes for workshop sites: zero invented names, zero numbers, chosen deterministically by site id. */
    private static final List<String> CRAFT_NOTES = List.of(
            "Where the stone sweats, it is carrying water from somewhere. Stop it with clay or packed mud before you cut further, or you will be bailing all winter.",
            "Tin and lead run soft at the first real heat. Do not line a lava pit with either.",
            "Rats come to an open store and nowhere else. Keep the grain lidded and keep a cat, and the post will not sicken.",
            "Copper greens where the air is wet. That is only the skin; scrape it and the metal underneath is sound.",
            "The deep has things living in it that the Starfall woke. They keep to their own depth.",
            "A bell that will not hold its note has a crack you cannot see. Tap it dry, listen, and file at the dull side.",
            "Hay catches from a stove's side wall, or a campfire's. Keep it a body's length off the hearth.");

    private LoreBooks() {}

    /**
     * @param tongue the tongue its pages are written in ("urun"), each page in the form lore pages hold
     *               ({@code rukut|oak}); "" for our own words
     */
    public record Book(String id, String kind, String title, String author, int act, String text, String home,
                       String tongue) {
        /** A book in our own words. */
        public Book(String id, String kind, String title, String author, int act, String text, String home) {
            this(id, kind, title, author, act, text, home, "");
        }

        /** The book as one JSON object, the format Exile Core's book item (#45) reads. */
        public String toJson() {
            return "{\"id\":" + q(id) + ",\"kind\":" + q(kind) + ",\"title\":" + q(title) + ",\"author\":" + q(author)
                    + ",\"act\":" + act + ",\"text\":" + q(text) + (home == null ? "" : ",\"home\":" + q(home))
                    + (tongue.isEmpty() ? "" : ",\"tongue\":" + q(tongue)) + "}";
        }
    }

    /** Writes the Founding Record's books purely from its ledger {@link SiteAccount}s and the authored Starfall spine. */
    public static List<Book> write(FoundingRecord.Result record) {
        List<Book> out = new ArrayList<>();
        out.add(archiveDaybook(record));

        List<FoundingRecord.Site> candidates = new ArrayList<>();
        for (FoundingRecord.Site s : record.sites()) {
            if (s.kind() == FoundingRecord.SiteKind.FOUNDRY) continue;
            if (record.accountOf(s.id()).isPresent()) candidates.add(s);
        }
        // Prioritize sites with a recorded fall, then Chronicle lines, then id order for deterministic stability.
        candidates.sort(Comparator.<FoundingRecord.Site>comparingInt(s -> {
                    SiteAccount a = record.accountOf(s.id()).orElseThrow();
                    int score = 0;
                    if (a.fell().isPresent()) score += 4;
                    if (!a.lines().isEmpty()) score += 2;
                    if (a.house().isPresent() || !a.dead().isEmpty()) score += 1;
                    return -score;
                }).thenComparingInt(FoundingRecord.Site::id));

        int n = 1;
        for (FoundingRecord.Site s : candidates) {
            if (out.size() >= SITE_BOOK_CAP + 1) break;
            SiteAccount a = record.accountOf(s.id()).orElseThrow();
            out.add(siteBook(n++, s, a));
        }
        return out;
    }

    /** The Grove's own Record book: its id is fixed, since the Grove is built holding it before the Record is written. */
    public static final String GROVE_RECORD = "exile_legends:record/0_grove_record";
    /** How many places the Grove's book tells of. */
    static final int GROVE_SITES = 6;

    /**
     * The Grove of Einhar's per-world book (#2138): what those who passed on the road told the last woodward, each
     * place in the ledger's own words (who raised it and when, how it fell, the Chronicle's last line there). Empty
     * when the ledger holds no place with a fall or a Chronicle line, so a world with nothing to tell has no book.
     * The Grove's canon stays as authored: Einhar keeps the round and cuts the cant.
     */
    public static java.util.Optional<Book> grove(FoundingRecord.Result record) {
        List<SiteAccount> told = new ArrayList<>();
        for (SiteAccount a : record.accounts().values()) {
            if (a.fell().isPresent() || !a.lines().isEmpty()) told.add(a);
        }
        if (told.isEmpty()) return java.util.Optional.empty();
        // Places that fell first, then by ledger id, so the same world always tells the same six.
        told.sort(Comparator.<SiteAccount>comparingInt(a -> a.fell().isPresent() ? 0 : 1).thenComparingInt(SiteAccount::site));
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add("I keep the round. Those who pass on the road tell me what they have seen, and I set it down here "
                + "as it was told.");
        for (SiteAccount a : told.subList(0, Math.min(GROVE_SITES, told.size()))) {
            paragraphs.add(a.name() + ", " + raised(a, "the Order") + "." + fell(a));
            if (!a.lines().isEmpty()) paragraphs.add(a.lines().get(a.lines().size() - 1));
        }
        paragraphs.add("No one has come down the road this year. I cut the cant anyway.");
        return java.util.Optional.of(new Book(GROVE_RECORD, "journal", "The Grove Record", "Einhar", 0,
                String.join("\n\n", paragraphs), null));
    }

    /** The Grove's tally in Urun: a fixed id, as {@link #GROVE_RECORD}'s, for the copy the Grove is built holding. */
    public static final String GROVE_TALLY = "exile_legends:record/0_grove_tally";

    /**
     * The Grove of Einhar's per-world text in Urun (#3462): the names of the places told of on the road and what became
     * of each, written from the ledger by {@link GroveTally} with the tongue file the game ships
     * ({@code exile_core:exile/tongues/urun.json}, as text). A page a line, each in the form lore pages hold, so a
     * reader sees the words they know. Empty when the ledger has nothing to tell or the tongue file cannot be read.
     */
    public static java.util.Optional<Book> groveTally(FoundingRecord.Result record, String tongueJson) {
        if (tongueJson == null || tongueJson.isBlank()) return java.util.Optional.empty();
        List<GroveTally.Line> lines;
        try {
            lines = GroveTally.lines(new ArrayList<>(record.accounts().values()), Urun.parse(tongueJson));
        } catch (RuntimeException e) {   // a damaged tongue file: the Grove keeps its book in our words
            return java.util.Optional.empty();
        }
        if (lines.isEmpty()) return java.util.Optional.empty();
        List<String> pages = new ArrayList<>();
        for (GroveTally.Line l : lines) pages.add(l.page());
        return java.util.Optional.of(new Book(GROVE_TALLY, "journal", GroveTally.TITLE, "Einhar", 0,
                String.join("\n\n", pages), null, "urun"));
    }

    /** Convenience overload kept for callers passing templates; templates are no longer needed for ledger-backed books. */
    public static List<Book> write(FoundingRecord.Result record, Map<String, String> templates) {
        return write(record);
    }

    /** The Foundry Archive daybook: authored Starfall spine plus the ledger sites' own Chronicle lines. */
    private static Book archiveDaybook(FoundingRecord.Result record) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add("Kept for the Order's archive.");
        paragraphs.add("On Starfall Night the great bell the masters called the Tolling Ring came down with the stars, "
                + "and the Order began the survey from the Foundry.");
        List<String> chronicleLines = new ArrayList<>();
        for (SiteAccount a : record.accounts().values()) {
            for (String line : a.lines()) {
                if (!chronicleLines.contains(line)) chronicleLines.add(line);
            }
        }
        int start = Math.max(0, chronicleLines.size() - ARCHIVE_LINES);
        for (int i = start; i < chronicleLines.size(); i++) {
            paragraphs.add(chronicleLines.get(i));
        }
        paragraphs.add("The last of the Order went down into the Foundry and sealed the doors behind them.");
        return new Book("exile_legends:record/0_archive_foundry", "journal", "The Foundry Archive", "the Order", 0,
                String.join("\n\n", paragraphs), "foundry:0");
    }

    private static Book siteBook(int n, FoundingRecord.Site slot, SiteAccount a) {
        String home = slot.kind().id() + ":" + slot.id();
        return switch (slot.kind()) {
            case TUNING_TOWER -> towerLog(n, a, home);
            case SURVEY_POST -> surveyLetter(n, a, home);
            case WORKSHOP -> workshopNotes(n, a, home);
            case VILLAGE, FOUNDRY -> villageRecord(n, a, home);
        };
    }

    private static Book towerLog(int n, SiteAccount a, String home) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add(a.name() + ".");
        paragraphs.add("A tuning tower " + raised(a, "the Order") + "." + fell(a));
        addDeadAndLines(paragraphs, a);
        paragraphs.add(signed(a, "bell-tuner"));
        return new Book(id(n, "tower", a), "journal", "Tower Log of " + a.name(), author(a, "the bell-tuner"), 0,
                String.join("\n\n", paragraphs), home);
    }

    private static Book surveyLetter(int n, SiteAccount a, String home) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add(a.name() + ".");
        paragraphs.add("A survey post " + raised(a, "the Order") + "." + fell(a));
        addDeadAndLines(paragraphs, a);
        paragraphs.add("The chart table is as we left it; the last readings are on the top sheet, and they are honest.");
        paragraphs.add(signed(a, "keeper"));
        return new Book(id(n, "letter", a), "letter", "A Letter Left at " + a.name(), author(a, "the keeper"), 0,
                String.join("\n\n", paragraphs), home);
    }

    private static Book workshopNotes(int n, SiteAccount a, String home) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add("Notes kept at " + a.name() + ", a workshop " + raised(a, "the Order") + "." + fell(a));
        addDeadAndLines(paragraphs, a);
        paragraphs.add(CRAFT_NOTES.get(Math.floorMod(a.site(), CRAFT_NOTES.size())));
        paragraphs.add(signed(a, "smith"));
        return new Book(id(n, "notes", a), "field_notes", "Notes from " + a.name(), author(a, "the smith"), 0,
                String.join("\n\n", paragraphs), home);
    }

    private static Book villageRecord(int n, SiteAccount a, String home) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add(a.name() + ", " + raised(a, "the settlers") + "." + fell(a));
        addDeadAndLines(paragraphs, a);
        paragraphs.add(signed(a, "chronicler"));
        return new Book(id(n, "record", a), "journal", "Record of " + a.name(), author(a, "the chronicler"), 0,
                String.join("\n\n", paragraphs), home);
    }

    private static void addDeadAndLines(List<String> paragraphs, SiteAccount a) {
        if (!a.dead().isEmpty()) {
            paragraphs.add("Remembered here: " + String.join(", ", a.dead()) + ".");
        }
        List<String> lines = a.lines();
        int from = Math.max(0, lines.size() - SITE_LINES);
        for (int i = from; i < lines.size(); i++) {
            paragraphs.add(lines.get(i));
        }
    }

    /** "raised by House Vell in the days of Mara of House Vell, in the spring, 212 years before the Fall". */
    static String raised(SiteAccount a, String fallbackBy) {
        String who = a.house().orElse(fallbackBy);
        String days = a.elder().map(e -> " in the days of " + e).orElse("");
        String when = a.built().map(b -> ", in " + b).orElse("");
        return "raised by " + who + days + when;
    }

    /** " Razed in the autumn, 40 years before the Fall." or "". */
    static String fell(SiteAccount a) {
        return a.fell().map(f -> " " + switch (f.how()) {
            case RAZED -> "Razed";
            case ABANDONED -> "Abandoned";
            case RAVAGED -> "Ravaged by a beast";
            case CLEARED -> "Cleared of its beast";
        } + " in " + f.when() + ".").orElse("");
    }

    private static String author(SiteAccount a, String role) {
        return a.keeper().orElse(role);
    }

    private static String signed(SiteAccount a, String role) {
        return a.keeper().map(k -> "- " + k + ", " + role).orElse("- the " + role);
    }

    /** Formats a Founding Record spine event with its calendar date. */
    public static String line(FoundingRecord.Event e, Map<String, String> templates) {
        String t = templates.get(e.kind());
        String body = t != null ? ChronicleText.fill(t, e.args()) : e.kind().replace('_', ' ');
        return ChronicleText.when(e.day()) + ", " + body;
    }

    private static String id(int n, String what, SiteAccount a) {
        String slug = a.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (slug.isEmpty()) slug = "site_" + a.site();
        return "exile_legends:record/" + n + "_" + what + "_" + slug;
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
