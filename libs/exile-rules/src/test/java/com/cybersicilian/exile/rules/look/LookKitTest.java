package com.cybersicilian.exile.rules.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Appearance.Pick;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LookKitTest {
    private static final LookKit KIT = new LookKit(
            List.of(tone("fair", 0xFBDCC0, List.of(), List.of("brown", "blue"), "c"),
                    tone("moss", 0x7E9A58, List.of("mosskin"), List.of("amber"), "x"),
                    tone("fern", 0x5E9A64, List.of("mosskin"), List.of("amber", "green"), "x")),
            Map.of("eyes", List.of(eye("brown", 0x2E1C10, true), eye("blue", 0x2A4A78, true), eye("amber", 0x7A4A10, true),
                            eye("green", 0x2F5A36, true), eye("ember", 0xB03A10, false)),
                    "hair", List.of(new LookKit.Swatch("black", "Black", 0x2A201C, 0x483731, false)),
                    "ink", List.of(new LookKit.Swatch("woad", "Woad", 0x2A4470, 0x2A4470, false))),
            List.of(slot("hair", "hair", "", false, 100, 50), slot("beard", "hair", "hair", false, 0, 51),
                    slot("hide", "ink", "tone", false, 50, 10), slot("outfit", "", "", true, 100, 30)),
            List.of(part("long", "hair", List.of(), LookKit.Tint.COLOUR), part("full", "beard", List.of(), LookKit.Tint.COLOUR),
                    part("bark", "hide", List.of("mosskin"), LookKit.Tint.COLOUR), part("tunic", "outfit", List.of(), LookKit.Tint.NONE)),
            "c:iris.png");

    private static LookKit.Tone tone(String id, int light, List<String> species, List<String> eyes, String ns) {
        return new LookKit.Tone(id, id, 0, light, species, eyes, ns + ":body/" + id + "_{eyes}_{sex}.png");
    }

    private static LookKit.Swatch eye(String id, int tint, boolean common) {
        return new LookKit.Swatch(id, id, tint, tint, common);
    }

    private static LookKit.Slot slot(String id, String palette, String follows, boolean required, int chance, int z) {
        return new LookKit.Slot(id, id, palette, follows, required, chance, chance, z, "head");
    }

    private static LookKit.Part part(String id, String slot, List<String> species, LookKit.Tint tint) {
        String path = "c:" + slot + "/" + id;
        return new LookKit.Part(id, id, slot, species, List.of(new LookKit.PartLayer(path + ".png", path + "_slim.png", tint)),
                slot.equals("hide") ? new LookKit.Shape("c:plates", List.of(new LookKit.PartLayer(path + "_3d.png", path + "_3d.png", tint)))
                        : LookKit.Shape.NONE);
    }

    private static Appearance human() {
        return new Appearance(false, true, "fair", "blue", Map.of("hair", new Pick("long", "black"), "outfit", new Pick("tunic", "")));
    }

    @Test
    void speciesWithAPaletteWearOnlyIt() {
        assertEquals(List.of("moss", "fern"), KIT.tones("mosskin").stream().map(LookKit.Tone::id).toList());
        assertEquals(List.of("fair"), KIT.tones("human").stream().map(LookKit.Tone::id).toList());
        assertTrue(KIT.dresses("human"));
        assertFalse(LookKit.EMPTY.dresses("human"));
    }

    @Test
    void layersAreTheBodyThenEachSlotByHeight() {
        Appearance a = human().with("beard", new Pick("full", ""));
        Layers l = KIT.layers(a).orElseThrow();
        assertEquals("c:body/fair_blue_female.png", l.base());
        assertEquals(List.of(new Layers.Layer("c:outfit/tunic_slim.png", Layers.NO_TINT),
                new Layers.Layer("c:hair/long_slim.png", 0x483731),
                new Layers.Layer("c:beard/full_slim.png", 0x483731)), l.over(), "a beard with no colour takes the hair's");
        assertEquals("c:body/fair_brown_male.png", KIT.layers(a.withSlender(false).withEyes("brown")).orElseThrow().base());
        assertTrue(KIT.layers(Appearance.OWN).isEmpty());
        assertEquals(List.of(), KIT.layers(new Appearance(false, true, "fair", "blue", Map.of())).orElseThrow().over());
    }

    @Test
    void commonEyesArePaintedOverABodyNotDrawnWithThem() {
        Appearance a = new Appearance(false, false, "fair", "green", Map.of());
        Layers l = KIT.layers(a).orElseThrow();
        assertEquals("c:body/fair_brown_male.png", l.base());
        assertEquals(List.of(new Layers.Layer("c:iris.png", 0x2F5A36)), l.over());
        assertTrue(KIT.layers(a.withEyes("ember")).isEmpty(), "an uncommon eye is for the tones drawn with it");
        assertEquals(List.of("amber", "brown", "blue", "green"),
                KIT.eyes(KIT.tone("moss").orElseThrow()).stream().map(LookKit.Swatch::id).toList());
    }

    @Test
    void aSkinMarkTakesTheSkinsColourUntilGivenOne() {
        Appearance a = new Appearance(false, false, "moss", "amber", Map.of("hide", new Pick("bark", "")));
        assertEquals(0x7E9A58, KIT.layers(a).orElseThrow().over().get(0).tint());
        assertEquals(0x2A4470, KIT.layers(a.with("hide", new Pick("bark", "woad"))).orElseThrow().over().get(0).tint());
        assertFalse(KIT.slots("human").stream().anyMatch(s -> s.id().equals("hide")), "no part of it fits a Human");
        assertEquals(List.of(new LookKit.Worn("hide", "c:plates", new Layers("", List.of(new Layers.Layer("c:hide/bark_3d.png", 0x7E9A58))))),
                KIT.shapes(a), "its boxes are coloured as its paint is");
        assertEquals(List.of(), KIT.shapes(human()));
        assertTrue(KIT.part("hide", "bark").orElseThrow().coloured());
        assertFalse(KIT.part("outfit", "tunic").orElseThrow().coloured());
    }

    @Test
    void aRolledLookIsWhole() {
        Random rng = new Random(7);
        for (int i = 0; i < 200; i++) {
            Appearance a = KIT.roll("mosskin", rng);
            assertTrue(a.wellFormed() && !a.own());
            assertTrue(KIT.layers(a).isPresent());
            assertTrue(a.tone().equals("moss") || a.tone().equals("fern"));
            assertEquals("long", a.pick("hair").part());
            assertTrue(a.pick("beard").isNone());
            assertEquals("tunic", a.pick("outfit").part(), "a required slot is filled");
            assertEquals(a, KIT.fit(a, "mosskin", rng), "a rolled look fits its species");
        }
        assertEquals(Appearance.OWN, LookKit.EMPTY.roll("human", rng));
    }

    @Test
    void fittingAnotherSpeciesKeepsWhatItCan() {
        Appearance moss = KIT.fit(human(), "mosskin", new Random(1));
        assertTrue(KIT.tones("mosskin").stream().anyMatch(t -> t.id().equals(moss.tone())));
        assertEquals("blue", moss.eyes(), "a common eye is kept");
        assertEquals("long", moss.pick("hair").part());
        assertEquals("tunic", moss.pick("outfit").part());
        Appearance ember = KIT.fit(human().withEyes("ember"), "mosskin", new Random(1));
        assertEquals("amber", ember.eyes(), "an eye it can't have becomes the tone's first");
        assertTrue(KIT.fit(moss.with("hide", new Pick("bark", "")), "human", new Random(1)).pick("hide").isNone());
        assertEquals(Appearance.OWN, KIT.fit(Appearance.OWN, "mosskin", new Random(1)));
    }

    @Test
    void aSpeciesIsBornWithItsFeatures() {
        LookKit kit = KIT.merge(new LookKit(List.of(), Map.of(), List.of(), List.of(), "",
                List.of(new Form("mosskin", Build.HUMAN, Map.of("hide", "bark"), List.of("hair")))));
        for (int seed = 0; seed < 20; seed++) {
            Appearance rolled = kit.roll("mosskin", new Random(seed));
            assertEquals("bark", rolled.pick("hide").part());
            assertTrue(rolled.pick("hair").isNone(), "a bare slot is left empty");
        }
        Appearance moss = kit.become(human(), "human", "mosskin", new Random(1));
        assertEquals("bark", moss.pick("hide").part());
        assertTrue(moss.pick("hair").isNone());
        assertEquals("tunic", moss.pick("outfit").part(), "what the new species can wear is kept");
        assertTrue(kit.become(moss, "mosskin", "human", new Random(1)).pick("hide").isNone());
        assertEquals(Appearance.OWN, kit.become(Appearance.OWN, "human", "mosskin", new Random(1)));
        assertEquals(kit.portrait("mosskin"), kit.portrait("mosskin"));
        assertEquals("bark", kit.portrait("mosskin").pick("hide").part());
    }

    @Test
    void aHumansBuildIsThePlayerModels() {
        Build h = Build.HUMAN;
        assertEquals(12, h.hips());
        assertEquals(0, h.neck());
        assertEquals(2, h.shoulder());
        assertEquals(5, h.shoulderSpan());
        assertEquals(1.9f, h.hipSpan());
        assertEquals(32, h.height());
        Build squat = new Build(Build.Scale.ONE, Build.Scale.ONE, Build.Scale.ONE, new Build.Scale(1, 0.5f, 1));
        assertEquals(18, squat.hips(), "short legs hang from lower down");
        assertEquals(6, squat.neck(), "and the body comes down with them");
    }

    @Test
    void aSofterPartIsCutRoundFirmerOnes() {
        Layers none = new Layers("", List.of());
        LookKit.Worn hair = new LookKit.Worn("hair", "c:hair/afro", none, 1);
        LookKit.Worn ears = new LookKit.Worn("ears", "c:ears/fin", none, 6);
        LookKit.Worn horns = new LookKit.Worn("horns", "c:horns/ram", none, 7);
        LookKit.Worn plates = new LookKit.Worn("hide", "c:plates", none);
        List<LookKit.Worn> drawn = List.of(hair, ears, horns, plates);
        assertEquals(List.of("c:ears/fin", "c:horns/ram"), LookKit.around(hair, drawn));
        assertEquals(List.of("c:horns/ram"), LookKit.around(ears, drawn));
        assertEquals(List.of(), LookKit.around(horns, drawn), "the firmest is cut by nothing");
        assertEquals(List.of(), LookKit.around(plates, drawn), "a slot with no firmness is never cut");
        List<String> repeated = LookKit.around(hair, List.of(horns, ears, horns));
        assertEquals(List.of("c:horns/ram", "c:ears/fin", "c:horns/ram"), repeated);
        assertThrows(UnsupportedOperationException.class, () -> repeated.add("extra"));
        assertThrows(UnsupportedOperationException.class, () -> LookKit.around(horns, drawn).add("extra"));
        assertNull(LookKit.around(hair, List.of(new LookKit.Worn("unknown", null, none, 2))).getFirst());
    }

    @Test
    void aPhysiqueMultipliesTheSpeciesBuild() {
        Build stocky = new Build(Build.Scale.ONE, new Build.Scale(1.2f, 1.05f, 1.2f), Build.Scale.ONE, new Build.Scale(1.1f, 0.95f, 1.1f));
        Build broad = new Build(Build.Scale.ONE, new Build.Scale(1.5f, 1, 1), Build.Scale.ONE, Build.Scale.ONE);
        LookKit kit = KIT.merge(new LookKit(List.of(), Map.of(), List.of(slot("physique", "", "", false, 30, 0)),
                List.of(new LookKit.Part("stocky", "Stocky", "physique", List.of(), List.of(), null, stocky)), "",
                List.of(new Form("mosskin", broad, Map.of(), List.of()))));
        Appearance plain = human();
        assertEquals(Build.HUMAN, kit.build("human", plain));
        assertEquals(broad, kit.build("mosskin", plain));
        Appearance built = plain.with("physique", new Pick("stocky", ""));
        assertEquals(stocky, kit.build("human", built));
        assertEquals(1.8f, kit.build("mosskin", built).body().x(), 1e-5f, "a physique multiplies the species' own build");
        assertEquals(broad, kit.build("mosskin", Appearance.OWN), "the own skin keeps the species' build");
    }

    @Test
    void aFormGrowsOnlyItsOwnSlotAtEachTurning() {
        Form fell = new Form("fellborn", Build.HUMAN, Map.of("horns", "curved"), List.of(), 0, "", "horns");
        assertEquals(1f, fell.growth("horns", 0), 1e-6f, "unturned: as drawn");
        assertEquals(1f + 2 * Form.GROWTH, fell.growth("horns", 2), 1e-6f);
        assertEquals(1f, fell.growth("tail", 3), 1e-6f, "only the growing slot");
        assertEquals(1f, Form.plain("human").growth("horns", 3), 1e-6f, "a form that grows nothing");
    }

    @Test
    void appearanceShape() {
        assertTrue(Appearance.OWN.wellFormed());
        assertFalse(new Appearance(false, false, "", "", Map.of()).wellFormed(), "a built look needs a body");
        assertFalse(human().withTone("Fair").wellFormed());
        assertFalse(human().with("hair", new Pick("x".repeat(33), "")).wellFormed());
        assertFalse(human().with("", new Pick("long", "")).wellFormed());
        Map<String, Pick> many = new HashMap<>();
        for (int i = 0; i <= Appearance.MAX_PICKS; i++) many.put("s" + i, new Pick("p", ""));
        assertFalse(new Appearance(false, false, "fair", "blue", many).wellFormed());
        assertEquals(Pick.NONE, human().with("hair", Pick.NONE).pick("hair"));
    }

    @Test
    void appearanceIdsUseShortAsciiLowercaseIdentifiers() {
        assertTrue(human().withTone("a0_".repeat(10) + "a0").wellFormed());
        assertFalse(human().withTone("a".repeat(33)).wellFormed());
        for (String invalid : List.of("A", "-", " ", "é", "\n", "\uD83D\uDE00")) {
            assertFalse(human().withTone(invalid).wellFormed(), invalid);
            assertFalse(human().with(invalid, new Pick("part", "")).wellFormed(), invalid);
            assertFalse(human().with("hair", new Pick(invalid, "")).wellFormed(), invalid);
            assertFalse(human().with("hair", new Pick("part", invalid)).wellFormed(), invalid);
        }
        assertTrue(human().with("hair", new Pick("", "")).wellFormed());
    }

    @Test
    void looksFromBeforeSlotsAreKept() {
        Appearance a = Appearance.beforeSlots(true, "fair", "blue", "long", "black", "tunic");
        assertEquals(human(), a);
        Appearance bearded = Appearance.beforeSlots(false, "fair", "blue", "cropped_beard", "black", "tunic");
        assertEquals("cropped", bearded.pick("hair").part());
        assertEquals("full", bearded.pick("beard").part());
        assertTrue(Appearance.beforeSlots(false, "fair", "blue", "", "", "").picks().isEmpty());
    }

    @Test
    void kitsMerge() {
        LookKit merged = KIT.merge(new LookKit(List.of(), Map.of("hair", List.of(new LookKit.Swatch("red", "Red", 1, 1, false)),
                "dye", List.of(new LookKit.Swatch("blue", "Blue", 2, 2, false))), List.of(),
                List.of(part("smock", "outfit", List.of(), LookKit.Tint.NONE)), ""));
        assertEquals(2, merged.parts("outfit", "human").size());
        assertEquals(2, merged.palette("hair").size());
        assertEquals(1, merged.palette("dye").size());
        assertEquals("c:iris.png", merged.iris());
    }

    @Test
    void aCoatOfFurTakesTheHairsColourElseTheSkins() {
        assertEquals(0x483731, KIT.coat(human()), "black hair grows out as black fur");
        Appearance bald = new Appearance(false, false, "fair", "blue", Map.of());
        assertEquals(0xFBDCC0, KIT.coat(bald), "no hair: the skin's own colour");
        assertEquals(0x7E9A58, KIT.coat(new Appearance(false, false, "moss", "amber", Map.of())));
        assertEquals(Layers.NO_TINT, KIT.coat(Appearance.OWN));
        assertEquals(Layers.NO_TINT, KIT.coat(bald.withTone("nowhere")));
    }
}
