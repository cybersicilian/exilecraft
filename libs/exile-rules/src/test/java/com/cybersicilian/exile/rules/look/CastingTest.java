package com.cybersicilian.exile.rules.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.character.Appearance;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CastingTest {
    private static LookKit.Tone tone(String id, String... species) {
        return new LookKit.Tone(id, id, 0, 0xFFFFFF, List.of(species), List.of("brown"), "c:" + id + "_{eyes}_{sex}.png");
    }

    private static LookKit.Swatch swatch(String id) { return new LookKit.Swatch(id, id, 0, 0, true); }

    private static LookKit.Slot slot(String id, String palette, String follows, boolean required, int chance) {
        return new LookKit.Slot(id, id, palette, follows, required, chance, chance, 0, "head");
    }

    private static LookKit.Part part(String slot, String id, LookKit.Tint tint, String... species) {
        return new LookKit.Part(id, id, slot, List.of(species), List.of(new LookKit.PartLayer("c:" + id, "c:" + id, tint)),
                LookKit.Shape.NONE);
    }

    private static final LookKit KIT = new LookKit(List.of(tone("fair"), tone("deep"), tone("moss", "mosskin"), tone("fern", "mosskin")),
            Map.of("eyes", List.of(swatch("brown"), swatch("violet")), "hair", List.of(swatch("black"), swatch("rose")),
                    "ink", List.of(swatch("woad"))),
            List.of(slot("hair", "hair", "", false, 100), slot("beard", "hair", "hair", false, 50),
                    slot("horns", "ink", "tone", false, 100), slot("outfit", "", "", true, 100)),
            List.of(part("hair", "cropped", LookKit.Tint.COLOUR), part("hair", "mohawk", LookKit.Tint.COLOUR),
                    part("hair", "bald", LookKit.Tint.NONE), part("beard", "full", LookKit.Tint.COLOUR),
                    part("horns", "antlers", LookKit.Tint.COLOUR, "mosskin"), part("outfit", "tunic", LookKit.Tint.NONE)),
            "");
    private static final Casting TOWN = new Casting(Map.of("fair", 1), Map.of("brown", 9, "violet", 1),
            Map.of("hair", new Casting.Slot(new Casting.Weight(100, 100),
                            Map.of("cropped", new Casting.Weight(9, 9), "mohawk", new Casting.Weight(0, 1)), Map.of("black", 1)),
                    "beard", new Casting.Slot(new Casting.Weight(0, 100), Map.of(), Map.of()),
                    "outfit", new Casting.Slot(new Casting.Weight(0, 0), Map.of(), Map.of())),
            Set.of("beard"));

    private static List<Appearance> crowd(String species, boolean slender, boolean child) {
        List<Appearance> out = new ArrayList<>();
        for (long i = 0; i < 400; i++) out.add(TOWN.cast(KIT, species, slender, child, i * 0x1234567L));
        return out;
    }

    @Test
    void aPersonAlwaysLooksTheSame() {
        assertEquals(crowd("human", true, false), crowd("human", true, false));
        assertNotEquals(TOWN.cast(KIT, "human", false, false, 1), TOWN.cast(KIT, "human", true, false, 1), "their body is theirs");
        crowd("human", false, false).forEach(a -> assertTrue(a.wellFormed() && !a.own()));
    }

    @Test
    void weightsSayWhoIsMetAndWhatIsLeftOutNeverIs() {
        Map<String, Integer> met = new HashMap<>();
        for (Appearance a : crowd("human", false, false)) {
            assertEquals("fair", a.tone(), "a tone with no weight isn't met");
            assertEquals("black", a.pick("hair").colour());
            assertTrue(a.pick("outfit").isNone(), "a slot cast at nought is left empty, required or not");
            met.merge(a.pick("hair").part(), 1, Integer::sum);
            met.merge(a.eyes(), 1, Integer::sum);
        }
        assertFalse(met.containsKey("bald"));
        assertTrue(met.get("cropped") > 320 && met.get("mohawk") > 15, "about one in ten: " + met);
        assertTrue(met.get("brown") > 320 && met.get("violet") > 15, "about one in ten: " + met);
        for (Appearance a : crowd("human", true, false)) assertEquals("cropped", a.pick("hair").part(), "weighed for each body");
    }

    @Test
    void childrenGrowNoBeardsAndOtherwiseLookAsTheyWill() {
        List<Appearance> grown = crowd("human", false, false), young = crowd("human", false, true);
        for (int i = 0; i < grown.size(); i++) {
            assertFalse(grown.get(i).pick("beard").isNone());
            assertTrue(young.get(i).pick("beard").isNone());
            assertEquals(grown.get(i).with("beard", Appearance.Pick.NONE), young.get(i));
        }
    }

    @Test
    void someHairIsForTheGrownAlone() {
        Casting old = new Casting(Map.of(), Map.of(), Map.of(), Set.of("hair/mohawk", "hair/bald", "hair#rose"));
        for (long seed = 0; seed < 100; seed++) {
            assertEquals(new Appearance.Pick("cropped", "black"), old.cast(KIT, "human", true, true, seed * 77).pick("hair"));
        }
    }

    @Test
    void anotherSpeciesIsCastFromItsOwnPaletteAndParts() {
        Set<String> tones = new java.util.HashSet<>();
        for (Appearance a : crowd("mosskin", true, false)) {
            tones.add(a.tone());
            assertEquals("antlers", a.pick("horns").part());
            assertEquals("", a.pick("horns").colour(), "what follows the skin has no colour of its own");
        }
        assertEquals(Set.of("moss", "fern"), tones, "tones the casting doesn't name are all alike");
        assertTrue(TOWN.cast(LookKit.EMPTY, "human", true, false, 3).own());
    }

    @Test
    void aPartWithNoColourTakesNone() {
        Casting bald = new Casting(Map.of(), Map.of(), Map.of("hair", new Casting.Slot(new Casting.Weight(100, 100),
                Map.of("bald", new Casting.Weight(1, 1)), Map.of("black", 1))), Set.of());
        assertEquals(new Appearance.Pick("bald", ""), bald.cast(KIT, "human", false, false, 5).pick("hair"));
    }

    @Test
    void tablesMergeWithTheLaterWinning() {
        Casting both = TOWN.merge(new Casting(Map.of("deep", 3), Map.of(), Map.of("beard",
                new Casting.Slot(new Casting.Weight(0, 0), Map.of(), Map.of())), Set.of("hair")));
        assertEquals(Map.of("fair", 1, "deep", 3), both.tones());
        assertEquals(0, both.slots().get("beard").chance().broad());
        assertEquals(Set.of("beard", "hair"), both.grown());
        assertTrue(both.slots().containsKey("hair"));
    }
}
