package com.cybersicilian.exile_legends;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Every Legends mob has a bestiary page in Core's format (#236, #362); Frontier's check requires them at runtime. */
class BestiaryPagesTest {
    @ParameterizedTest
    @ValueSource(strings = {"shade", "peddler", "wayfarer", "rat", "wanderer", "former_self", "magpie", "winter_giant",
            "bounty_hunter", "rhev_boul", "overseer", "factor", "bondsman"})
    void pageParsesWithoutProblems(String path) throws IOException {
        String file = "/data/exile_legends/exile/bestiary/" + path + ".json";
        try (InputStream in = BestiaryPagesTest.class.getResourceAsStream(file)) {
            assertNotNull(in, file + " is missing");
            BestiaryEntry entry = BestiaryEntry.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertEquals("exile_legends:" + path, entry.entity());
            assertEquals(List.of(), entry.problems());
        }
    }
}
