package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ScriptTest {
    @Test
    void shIsOneLetterAndCaseIsDropped() {
        assertEquals("dunla hosaʃ", Script.URUN.loose("Dunla Hosash"));
        assertEquals("iʃbara", Script.URUN.loose("Ishbara"));
    }

    @Test
    void foreignLettersFoldOntoUrun() {
        assertEquals("kvayks", Script.URUN.loose("Cwajx"));
    }

    @Test
    void aConsonantBindsTheVowelAfterIt() {
        // ka = k (11th) * 5 + a; sha = ʃ (10th) * 5 + a; a lone vowel and a closing consonant stay as they are
        char ka = (char) (0xE100 + 11 * 5), sha = (char) (0xE100 + 10 * 5), ru = (char) (0xE100 + 15 * 5 + 4);
        assertEquals("e" + ka, Script.URUN.spell("eka"));
        assertEquals(String.valueOf((char) (sha + 3)), Script.URUN.spell("sho"));
        assertEquals(ru + "k", Script.URUN.spell("ruk"));
        assertEquals("iʃ" + (char) (0xE100 + 1 * 5) + (char) (0xE100 + 15 * 5), Script.URUN.spell("Ishbara"));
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
