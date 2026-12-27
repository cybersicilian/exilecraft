package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class CarciniNamesTest {
    @Test void holdfolkNamesRollForBothBodiesAndUnknownFailsClosed() {
        Peoples peoples = Peoples.load(Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming"));
        for (Sex sex : new Sex[] {Sex.FEMALE, Sex.MALE}) {
            var rng = new SplittableRandom(3676);
            var names = new HashSet<String>();
            for (int i = 0; i < 500; i++) {
                String name = peoples.person("holdfolk", sex, rng);
                assertNotEquals(Peoples.NAMELESS, name);
                assertFalse(name.isBlank());
                assertFalse(name.contains("{"));
                names.add(name);
            }
            assertTrue(names.size() > 300);
        }
        assertEquals(Peoples.NAMELESS, peoples.person("unknown-culture", Sex.MALE, new SplittableRandom(1)));
    }
}
