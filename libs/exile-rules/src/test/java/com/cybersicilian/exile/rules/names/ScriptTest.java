package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ScriptTest {
    @Test
    void shIsOneLetterAndCaseIsDropped() {
        assertEquals("dunla hoʃaʃ", Script.URUN.spell("Dunla Hosash"));
        assertEquals("iʃbara", Script.URUN.spell("Ishbara"));
    }

    @Test
    void foreignLettersFoldOntoUrun() {
        assertEquals("kvayks", Script.URUN.spell("Cwajx"));
    }

    @Test
    void figuresAreInTwelves() {
        assertEquals("0", Script.URUN.figure(0));
        assertEquals("↋", Script.URUN.figure(11));
        assertEquals("10", Script.URUN.figure(12));
        assertEquals("4↋", Script.URUN.figure(59));
        assertEquals("148", Script.URUN.figure(200));
    }
}
