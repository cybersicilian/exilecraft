package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile.rules.bestiary.Specimen.Kind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SpecimenTest {
    private static final Specimen OAK = new Specimen("exile_herbarium:quercus_robur", Kind.TREE, "Quercus robur", 0,
            List.of("Plantae", "Quercus", "Quercus robur"), 0, List.of("minecraft:oak_sapling"), "");
    private static final Specimen RUBY = new Specimen("exile_lapidary:ruby", Kind.GEM, "Al2O3", 2, List.of("Lapideum", "Oxides", "Ruby"), 9,
            List.of(), "apotheosis:core/warlord");

    @Test
    void aPageFillsInStages() {
        StudyTrack none = OAK.track(0, 0, false);
        assertTrue(Specimen.shown(none).isEmpty());
        assertEquals(Set.of(Field.NAME, Field.SKETCH), Specimen.shown(OAK.track(1, 0, false)));
        assertTrue(OAK.track(10, 0, false).complete());
        assertFalse(OAK.track(9, 0, false).complete());
        assertTrue(OAK.track(5, 1, false).complete(), "study speed doubles each study");
        assertTrue(OAK.track(1, 0, true).complete(), "one study fills a page at the skill's 99");
    }

    @Test
    void grassAndShrubsGoUnlabelledUntilStudied() {
        Specimen grass = new Specimen("exile_herbarium:poa_pratensis", Kind.WILD, "Poa pratensis", 0,
                List.of("Plantae", "Poa", "Poa pratensis"), 0, List.of("minecraft:short_grass"), "");
        Specimen bush = new Specimen("exile_herbarium:artemisia_tridentata", Kind.SHRUB, "Artemisia tridentata", 0,
                List.of("Plantae", "Artemisia", "Artemisia tridentata"), 0, List.of("minecraft:dead_bush"), "");
        List<Specimen> all = List.of(OAK, grass, bush, RUBY);
        assertEquals(Set.of("Poa pratensis", "Artemisia tridentata"), Specimen.unlearned(all, s -> s.track(0, 0, false)),
                "trees and gems wear their names; grass and shrubs wait");
        assertEquals(Set.of("Artemisia tridentata"), Specimen.unlearned(all, s -> s.track(s == grass ? 2 : 1, 0, false)),
                "the name comes with the page's lineage stage, not its first study");
        assertTrue(Specimen.unlearned(all, s -> s.track(1, 0, true)).isEmpty(), "one study fills a page at the skill's 99");
        assertFalse(Kind.FLOWER.namedByStudy() || Kind.TREE.namedByStudy() || Kind.GEM.namedByStudy());
    }

    @Test
    void onlyAMineralHasAHardness() {
        assertFalse(Specimen.shown(OAK.track(10, 0, false)).contains(Field.SIZE));
        assertTrue(Specimen.shown(RUBY.track(2, 0, false)).contains(Field.SIZE));
        assertEquals(Book.LAPIDARY, RUBY.book());
    }

    @Test
    void aSpecimenThatIsNotSoundIsRefused() {
        assertTrue(OAK.problems().isEmpty() && RUBY.problems().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Specimen.parse("{}"));
        assertThrows(IllegalArgumentException.class, () -> Specimen.parse("{\"specimens\": [{\"id\": \"exile_herbarium:x\", \"kind\": \"tree\"}]}"));
        assertThrows(IllegalArgumentException.class, () -> Specimen.parse("{\"specimens\": [{\"id\": \"a:b\", \"kind\": \"pebble\"}]}"));
    }

    @Test
    void theShippedBooksAreSound() throws IOException {
        Path dir = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/cabinet");
        Set<String> ids = new HashSet<>(), items = new HashSet<>();
        for (Book book : Book.values()) {
            List<Specimen> all = Specimen.parse(Files.readString(dir.resolve(book.id() + ".json")));
            assertTrue(all.size() > 100, book.id());
            for (Specimen s : all) {
                assertEquals(book, s.book(), s.id());
                assertTrue(ids.add(s.id()), s.id() + " twice");
                for (String item : s.items()) assertTrue(items.add(item), item + " is in two specimens");
            }
        }
    }
}
