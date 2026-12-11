package com.cybersicilian.exile_command.role.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Peoples and building styles go together, both ways (#3339). */
class PeopleStylesTest {
    static final Set<String> STYLES = Set.of("byzantines", "indian", "inuits", "japanese", "mayan", "norman", "seljuk");

    @Test
    void everyPreferenceNamesAStyleThePackHas() {
        PeopleStyles.PREFER.forEach((species, styles) -> {
            assertFalse(styles.isEmpty(), species);
            for (String s : styles) assertTrue(STYLES.contains(s), species + " prefers unknown style " + s);
        });
    }

    @Test
    void everySettlerStyleHasPeopleWhoBuildItFirst() {
        for (String style : List.of("norman", "byzantines", "seljuk", "indian", "japanese", "inuits")) {
            assertTrue(PeopleStyles.weights(style).containsValue(3), style);
        }
    }

    @Test
    void firstChoiceWeighsMoreThanALaterOne() {
        assertEquals(3, PeopleStyles.weights("norman").get("human"));
        assertEquals(1, PeopleStyles.weights("byzantines").get("human"));
        assertTrue(PeopleStyles.of("nobody").isEmpty());
    }
}
