package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile.rules.names.Peoples;
import java.nio.file.Path;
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
    /** Exile Core's shipped peoples (docs/naming.md). */
    static final Peoples PEOPLES = Peoples.load(Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming"));
    private static final Map<String, String> TEMPLATES = new HashMap<>();

    static {
        for (String k : List.of("record_starfall", "record_post_raised", "record_tower_raised", "record_workshop_raised",
                "record_joined", "record_survivor_came", "record_married", "record_rivalry", "record_tower_fell",
                "record_post_abandoned", "record_village_founded", "record_left_for_foundry", "record_died",
                "record_foundry_sealed", "record_einhar_buried")) {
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
            assertEquals(fingerprint(FoundingRecord.generate(seed, PEOPLES)),
                    fingerprint(FoundingRecord.generate(seed, PEOPLES)));
            assertEquals(
                    LoreBooks.write(FoundingRecord.generate(seed, PEOPLES), TEMPLATES).stream().map(LoreBooks.Book::toJson).toList(),
                    LoreBooks.write(FoundingRecord.generate(seed, PEOPLES), TEMPLATES).stream().map(LoreBooks.Book::toJson).toList());
        }
        assertNotEquals(fingerprint(FoundingRecord.generate(1, PEOPLES)),
                fingerprint(FoundingRecord.generate(2, PEOPLES)));
    }

    @Test
    void aFewDozenFiguresAndTheSpineOfTheStory() {
        for (long seed = 0; seed < 200; seed++) {
            FoundingRecord.Result r = FoundingRecord.generate(seed, PEOPLES);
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
        FoundingRecord.Result r = FoundingRecord.generate(2027, PEOPLES);
        long last = Long.MIN_VALUE;
        for (FoundingRecord.Event e : r.events()) {
            assertTrue(e.day() < 0);
            assertTrue(e.day() >= last);
            last = e.day();
            assertTrue(e.yearBefore() >= 1 && e.yearBefore() <= FoundingRecord.YEARS);
            assertTrue(ChronicleText.when(e.day()).contains(" of the Fall"));
            for (int id : e.figures()) assertTrue(id >= 0 && id < r.figures().size());
        }
        assertEquals("On the 7th of Reaping, year 1 of the Fall", ChronicleText.when(r.events().get(0).day()));
        assertEquals("record_ring_fell", r.events().get(1).kind());
        assertEquals(r.events().get(0).day(), r.events().get(1).day());
    }

    @Test
    void relationsAreSoundAndAllKindsAppearAcrossSeeds() {
        EnumSet<FoundingRecord.RelationKind> seen = EnumSet.noneOf(FoundingRecord.RelationKind.class);
        EnumSet<FoundingRecord.Role> roles = EnumSet.noneOf(FoundingRecord.Role.class);
        for (long seed = 0; seed < 20; seed++) {
            FoundingRecord.Result r = FoundingRecord.generate(seed, PEOPLES);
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
    void everyFigureAndSiteHasItsOwnName() {
        for (long seed = 0; seed < 20; seed++) {
            FoundingRecord.Result r = FoundingRecord.generate(seed, PEOPLES);
            Set<String> names = r.figures().stream().map(FoundingRecord.Figure::name).collect(Collectors.toSet());
            assertEquals(r.figures().size(), names.size(), "seed " + seed + ": a name twice");
            assertTrue(r.figures().stream().allMatch(f -> !f.given.isBlank() && !f.family.isBlank()));
            assertTrue(r.sites().stream().noneMatch(x -> x.name().contains("Nameless")));
        }
        // Nothing loaded still makes a Record, of the Nameless.
        assertTrue(FoundingRecord.generate(5, Peoples.EMPTY).figures().size() > 10);
    }

    @Test
    void booksAreWellFormed() {
        FoundingRecord.Result r = FoundingRecord.generate(2027, PEOPLES);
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
