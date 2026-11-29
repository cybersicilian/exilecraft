package com.cybersicilian.exile_legends.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class FoundingRecordTest {
    private static final Map<String, String> TEMPLATES = new HashMap<>();

    static {
        for (String k : List.of("record_starfall", "record_post_raised", "record_tower_raised", "record_workshop_raised",
                "record_joined", "record_survivor_came", "record_married", "record_rivalry", "record_tower_fell",
                "record_post_abandoned", "record_village_founded", "record_left_for_foundry", "record_died",
                "record_foundry_sealed")) {
            TEMPLATES.put(k, "{who} " + k);
        }
        TEMPLATES.put("record_starfall", "the Starfall came down.");
        TEMPLATES.put("record_foundry_sealed", "the last {count} sealed the doors.");
    }

    private static String fingerprint(FoundingRecord.Result r) {
        StringBuilder b = new StringBuilder();
        r.figures().forEach(f -> b.append(f.id).append(f.name()).append(f.role).append(f.bornYear).append(f.diedYear).append(f.site).append(';'));
        r.relations().forEach(x -> b.append(x).append(';'));
        r.sites().forEach(x -> b.append(x).append(';'));
        r.events().forEach(x -> b.append(x).append(';'));
        return b.toString();
    }

    @Test
    void sameSeedSameRecord() {
        for (long seed : new long[] {0L, 2027L, -91234567890L, Long.MAX_VALUE}) {
            assertEquals(fingerprint(FoundingRecord.generate(seed, NameParts.DEFAULTS)),
                    fingerprint(FoundingRecord.generate(seed, NameParts.DEFAULTS)));
            assertEquals(
                    LoreBooks.write(FoundingRecord.generate(seed, NameParts.DEFAULTS), TEMPLATES).stream().map(LoreBooks.Book::toJson).toList(),
                    LoreBooks.write(FoundingRecord.generate(seed, NameParts.DEFAULTS), TEMPLATES).stream().map(LoreBooks.Book::toJson).toList());
        }
        assertNotEquals(fingerprint(FoundingRecord.generate(1, NameParts.DEFAULTS)),
                fingerprint(FoundingRecord.generate(2, NameParts.DEFAULTS)));
    }

    @Test
    void aFewDozenFiguresAndTheSpineOfTheStory() {
        for (long seed = 0; seed < 200; seed++) {
            FoundingRecord.Result r = FoundingRecord.generate(seed, NameParts.DEFAULTS);
            int n = r.figures().size();
            assertTrue(n >= 18 && n <= 70, "seed " + seed + " has " + n + " figures");
            Set<String> kinds = r.events().stream().map(FoundingRecord.Event::kind).collect(Collectors.toSet());
            for (String k : List.of("record_starfall", "record_tower_fell", "record_post_abandoned",
                    "record_village_founded", "record_left_for_foundry", "record_died", "record_foundry_sealed")) {
                assertTrue(kinds.contains(k), "seed " + seed + " lacks " + k);
            }
            assertEquals("record_starfall", r.events().get(0).kind());
            assertEquals("record_foundry_sealed", r.events().get(r.events().size() - 1).kind());
            assertEquals(FoundingRecord.SiteKind.FOUNDRY, r.sites().get(0).kind());
            assertTrue(r.sites().stream().anyMatch(s -> s.kind() == FoundingRecord.SiteKind.VILLAGE));
            assertTrue(r.figures().stream().anyMatch(f -> f.role == FoundingRecord.Role.FOUNDER));
        }
    }

    @Test
    void everyDayIsBeforeTheWakeAndInOrder() {
        FoundingRecord.Result r = FoundingRecord.generate(2027, NameParts.DEFAULTS);
        long last = Long.MIN_VALUE;
        for (FoundingRecord.Event e : r.events()) {
            assertTrue(e.day() < 0);
            assertTrue(e.day() >= last);
            last = e.day();
            assertTrue(e.yearBefore() >= 1 && e.yearBefore() <= FoundingRecord.YEARS);
            assertTrue(ChronicleText.when(e.day()).contains("before the Wake"));
            for (int id : e.figures()) assertTrue(id >= 0 && id < r.figures().size());
        }
        assertEquals("60 years before the Wake", ChronicleText.when(r.events().get(0).day()));
    }

    @Test
    void relationsAreSoundAndAllKindsAppearAcrossSeeds() {
        EnumSet<FoundingRecord.RelationKind> seen = EnumSet.noneOf(FoundingRecord.RelationKind.class);
        EnumSet<FoundingRecord.Role> roles = EnumSet.noneOf(FoundingRecord.Role.class);
        for (long seed = 0; seed < 20; seed++) {
            FoundingRecord.Result r = FoundingRecord.generate(seed, NameParts.DEFAULTS);
            for (FoundingRecord.Relation rel : r.relations()) {
                assertNotEquals(rel.a(), rel.b());
                seen.add(rel.kind());
                if (rel.kind() == FoundingRecord.RelationKind.SIBLING) {
                    assertEquals(r.figure(rel.a()).family, r.figure(rel.b()).family);
                }
            }
            long spouses = r.figures().stream().filter(f -> r.relationsOf(f.id).stream()
                    .filter(x -> x.kind() == FoundingRecord.RelationKind.SPOUSE).count() > 1).count();
            assertEquals(0, spouses, "nobody marries twice");
            r.figures().forEach(f -> roles.add(f.role));
            r.events().forEach(e -> assertFalse(e.args().containsValue(null)));
        }
        assertEquals(EnumSet.allOf(FoundingRecord.RelationKind.class), seen);
        // Smiths, keepers and tuners may all have become wanderers by the Wake in one seed, but not in all twenty.
        assertEquals(EnumSet.allOf(FoundingRecord.Role.class), roles);
    }

    @Test
    void namesComeFromTheParts() {
        NameParts one = new NameParts(List.of("Ab"), List.of("c"), List.of("De"), List.of("f"), List.of("Gh"), List.of("i"));
        FoundingRecord.Result r = FoundingRecord.generate(5, one);
        assertTrue(r.figures().stream().allMatch(f -> f.given.equals("Abc") && f.family.equals("Def")));
        assertTrue(r.sites().stream().allMatch(s -> s.name().contains("Ghi") || s.kind() == FoundingRecord.SiteKind.FOUNDRY));
        // Empty lists fall back to the defaults instead of failing.
        NameParts empty = new NameParts(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        assertTrue(FoundingRecord.generate(5, empty).figures().size() > 10);
    }

    @Test
    void booksAreWellFormed() {
        FoundingRecord.Result r = FoundingRecord.generate(2027, NameParts.DEFAULTS);
        List<LoreBooks.Book> books = LoreBooks.write(r, TEMPLATES);
        assertTrue(books.size() >= 3);
        assertTrue(books.stream().anyMatch(b -> b.kind().equals("journal")));
        for (LoreBooks.Book b : books) {
            assertTrue(b.id().startsWith("exile_legends:record/"));
            assertFalse(b.text().isBlank());
            assertTrue(b.toJson().startsWith("{\"id\":"));
            assertFalse(b.toJson().contains("\n"));
        }
        assertEquals(books.size(), books.stream().map(LoreBooks.Book::id).distinct().count());
        assertEquals("\"a\\\"b\\nc\"", LoreBooks.q("a\"b\nc"));
    }
}
