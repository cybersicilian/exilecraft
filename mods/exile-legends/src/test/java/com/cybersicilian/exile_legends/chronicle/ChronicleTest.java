package com.cybersicilian.exile_legends.chronicle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChronicleTest {
    @Test
    void keepsMajorsAndCapsMinors() {
        Chronicle c = new Chronicle();
        c.record(0, "boss_slain", "minecraft:overworld", 0, 64, 0, Map.of(), List.of(), true);
        for (int i = 0; i < Chronicle.MINOR_CAP + 50; i++) {
            c.record(i, "traveler_arrived", "minecraft:overworld", i, 64, 0, Map.of(), List.of(), false);
        }
        assertEquals(Chronicle.MINOR_CAP + 1, c.size());
        assertEquals("boss_slain", c.all().get(0).kind());
        assertTrue(c.hasKind("boss_slain"));
    }

    @Test
    void pagesNewestFirstAndFiltersByPerson() {
        Chronicle c = new Chronicle();
        UUID mara = UUID.randomUUID();
        for (int i = 0; i < 10; i++) {
            c.record(i, "k", "d", 0, 0, 0, Map.of(), i % 2 == 0 ? List.of(mara) : List.of(), true);
        }
        List<Chronicle.Entry> p0 = c.page(Chronicle.about(mara), 0, 3);
        assertEquals(List.of(8L, 6L, 4L), p0.stream().map(Chronicle.Entry::day).toList());
        assertEquals(List.of(2L, 0L), c.page(Chronicle.about(mara), 1, 3).stream().map(Chronicle.Entry::day).toList());
    }

    @Test
    void nearIsNearestFirstAndSameDimensionOnly() {
        Chronicle c = new Chronicle();
        c.record(0, "far", "d", 90, 0, 0, Map.of(), List.of(), true);
        c.record(0, "near", "d", 5, 0, 0, Map.of(), List.of(), true);
        c.record(0, "other", "nether", 1, 0, 0, Map.of(), List.of(), true);
        assertEquals(List.of("near", "far"), c.near("d", 0, 0, 100, 5).stream().map(Chronicle.Entry::kind).toList());
    }

    @Test
    void rendersInTheLoreVoice() {
        Chronicle.Entry e = new Chronicle.Entry(1, 24 * 4 + 24 * 3 + 2, "boss_slain", "d", 0, 0, 0,
                Map.of("who", "Mara", "what", "the Tolling Ring"), List.of(), true);
        String line = ChronicleText.render(e, Map.of("boss_slain", "{who} brought down {what}."));
        assertEquals("In the second winter, Mara brought down the Tolling Ring.", line);
        assertEquals("12 years before the Wake", ChronicleText.when(-12 * 96));
        assertEquals("{missing} stays", ChronicleText.fill("{missing} stays", Map.of()));
    }
}
