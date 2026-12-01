package com.cybersicilian.exile_wilderness.world.landmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkNames.Culture;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Landmark founders and keepers come from Exile Core's name engine, by the landmark's culture (#1541). */
class LandmarkNamesTest {
    /** Exile Core's shipped naming data, which its jar carries in game. */
    static final Peoples PEOPLES = Peoples.load(Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming"));

    @Test
    void everyLandmarkCultureIsAPeople() {
        for (Culture c : Culture.values()) {
            assertTrue(PEOPLES.culture(c.id()).isPresent(), "Exile Core has no culture " + c.id());
        }
    }

    @Test
    void peopleAreAPureFunctionOfTheHash() {
        for (Culture c : Culture.values()) {
            Set<String> seen = new HashSet<>();
            for (long h = 0; h < 200; h++) {
                String person = LandmarkNames.person(PEOPLES, c, h);
                assertEquals(person, LandmarkNames.person(PEOPLES, c, h));
                assertNotEquals(Peoples.NAMELESS, person);
                assertTrue(person.contains(" "), person);
                assertTrue(Character.isUpperCase(person.charAt(0)), person);
                assertTrue(!person.contains("{"), person);
                seen.add(person);
            }
            assertTrue(seen.size() > 180, c + " named only " + seen.size() + " people in 200");
        }
    }

    @Test
    void eachCultureNamesInItsOwnManner() {
        // The Hollowed carry bynames and epithets; the others a family name or a place.
        boolean titled = false;
        for (long h = 0; h < 100; h++) {
            String person = LandmarkNames.person(PEOPLES, Culture.HOLLOWED, h);
            titled |= person.contains(" the ");
        }
        assertTrue(titled, "no Hollowed person in 100 carried an epithet");
    }

    @Test
    void withoutNamingDataAPersonIsStillNamed() {
        assertEquals(Peoples.NAMELESS, LandmarkNames.person(Peoples.EMPTY, Culture.SETTLER, 7));
    }
}
