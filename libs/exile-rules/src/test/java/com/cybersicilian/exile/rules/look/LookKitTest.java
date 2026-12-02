package com.cybersicilian.exile.rules.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.character.Appearance;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LookKitTest {
    private static final LookKit KIT = new LookKit(
            List.of(new LookKit.Tone("fair", "Fair", 0xF4C8AA, List.of(), List.of("brown", "blue"), "c:body/fair_{eyes}_{sex}.png"),
                    new LookKit.Tone("moss", "Moss", 0x5A6E42, List.of("mosskin"), List.of("amber"), "x:body/moss_{eyes}_{sex}.png"),
                    new LookKit.Tone("fern", "Fern", 0x4B683F, List.of("mosskin"), List.of("amber", "green"), "x:body/fern_{eyes}_{sex}.png")),
            List.of(new LookKit.Swatch("brown", "Brown", 0x4A3020), new LookKit.Swatch("blue", "Blue", 0x3C6AA0),
                    new LookKit.Swatch("amber", "Amber", 0xB07418), new LookKit.Swatch("green", "Green", 0x467A4A)),
            List.of(new LookKit.Part("long", "Long", "c:hair/long.png", "c:hair/long.png")),
            List.of(new LookKit.Swatch("black", "Black", 0x2A201C)),
            List.of(new LookKit.Part("tunic", "Tunic", "c:outfit/tunic.png", "c:outfit/tunic_slim.png")));

    @Test
    void speciesWithAPaletteWearOnlyIt() {
        assertEquals(List.of("moss", "fern"), KIT.tones("mosskin").stream().map(LookKit.Tone::id).toList());
        assertEquals(List.of("fair"), KIT.tones("human").stream().map(LookKit.Tone::id).toList());
        assertTrue(KIT.dresses("human"));
        assertFalse(LookKit.EMPTY.dresses("human"));
    }

    @Test
    void layersAreTheBodyThenClothesThenTintedHair() {
        Appearance a = new Appearance(false, true, "fair", "blue", "long", "black", "tunic");
        Layers l = KIT.layers(a).orElseThrow();
        assertEquals("c:body/fair_blue_female.png", l.base());
        assertEquals(List.of(new Layers.Layer("c:outfit/tunic_slim.png", Layers.NO_TINT),
                new Layers.Layer("c:hair/long.png", 0x2A201C)), l.over());
        assertEquals("c:body/fair_brown_male.png", KIT.layers(a.withSlender(false).withEyes("brown")).orElseThrow().base());
        assertTrue(KIT.layers(Appearance.OWN).isEmpty());
        assertTrue(KIT.layers(a.withEyes("amber")).isEmpty(), "eyes the tone isn't drawn with");
        assertEquals(List.of(), KIT.layers(a.withHair("").withOutfit("")).orElseThrow().over());
    }

    @Test
    void aRolledLookIsWhole() {
        Random rng = new Random(7);
        for (int i = 0; i < 50; i++) {
            Appearance a = KIT.roll("mosskin", rng);
            assertTrue(a.wellFormed() && !a.own());
            assertTrue(KIT.layers(a).isPresent());
            assertTrue(a.tone().equals("moss") || a.tone().equals("fern"));
        }
        assertEquals(Appearance.OWN, LookKit.EMPTY.roll("human", rng));
    }

    @Test
    void fittingAnotherSpeciesKeepsWhatItCan() {
        Appearance human = new Appearance(false, false, "fair", "blue", "long", "black", "tunic");
        Appearance moss = KIT.fit(human, "mosskin", new Random(1));
        assertTrue(KIT.tones("mosskin").stream().anyMatch(t -> t.id().equals(moss.tone())));
        assertEquals("amber", moss.eyes());
        assertEquals("long", moss.hair());
        assertEquals("tunic", moss.outfit());
        assertEquals(human, KIT.fit(human, "human", new Random(1)));
        assertEquals(Appearance.OWN, KIT.fit(Appearance.OWN, "mosskin", new Random(1)));
    }

    @Test
    void appearanceShape() {
        assertTrue(Appearance.OWN.wellFormed());
        assertFalse(new Appearance(false, false, "", "", "", "", "").wellFormed(), "a built look needs a body");
        assertFalse(new Appearance(false, false, "Fair", "blue", "", "", "").wellFormed());
        assertFalse(new Appearance(false, false, "fair", "blue", "x".repeat(33), "", "").wellFormed());
    }

    @Test
    void kitsMerge() {
        LookKit merged = KIT.merge(new LookKit(List.of(), List.of(), List.of(), List.of(), List.of(
                new LookKit.Part("smock", "Smock", "c:o/s.png", "c:o/s_slim.png"))));
        assertEquals(2, merged.outfits().size());
        assertEquals(3, merged.tones().size());
    }
}
