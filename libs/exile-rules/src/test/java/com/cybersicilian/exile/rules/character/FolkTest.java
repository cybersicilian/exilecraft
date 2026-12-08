package com.cybersicilian.exile.rules.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FolkTest {
    private static Species species(String id, String culture, String kin) {
        return new Species(id, id, "", "verb", "", "", "", culture, Effects.NONE, kin, Map.of());
    }

    private static final List<Species> ROSTER = List.of(
            species("human", "settler", ""), species("smallfolk", "settler", ""), species("mosskin", "settler", ""),
            species("tidekin", "settler", ""), species("wrought", "artificer", ""), species("graven", "artificer", ""),
            species("starborn", "starwatch", ""), species("shardborn", "starwatch", ""), species("drakekin", "hollowed", ""),
            species("kobold", "settler", "exile_legends:kobolds"), species("illager", "hollowed", "exile_legends:hollowed"));

    @Test
    void aMixSumsToAHundredAndIsLedByItsBuildersPeople() {
        for (long seed = 0; seed < 500; seed++) {
            String culture = List.of("settler", "artificer", "starwatch", "hollowed").get((int) (seed % 4));
            List<Folk.Share> mix = Folk.mix(Folk.seed(7, seed), culture, ROSTER);
            assertEquals(100, mix.stream().mapToInt(Folk.Share::percent).sum());
            assertTrue(mix.size() >= 2 && mix.size() <= 4, mix.toString());
            assertTrue(mix.stream().allMatch(s -> s.percent() >= 5), mix.toString());
            Species lead = ROSTER.stream().filter(s -> s.id().equals(mix.get(0).species())).findFirst().orElseThrow();
            assertEquals(culture, lead.culture());
            assertFalse(lead.hasKin(), "a faction's race never leads a town");
            assertEquals(mix.size(), mix.stream().map(Folk.Share::species).distinct().count());
        }
    }

    @Test
    void theSameSeedGivesTheSameMixWhateverTheOrder() {
        List<Species> reversed = new ArrayList<>(ROSTER);
        java.util.Collections.reverse(reversed);
        assertEquals(Folk.mix(42, "settler", ROSTER), Folk.mix(42, "settler", reversed));
    }

    @Test
    void newcomersFollowTheMix() {
        List<Folk.Share> mix = List.of(new Folk.Share("mosskin", 50), new Folk.Share("human", 30), new Folk.Share("kobold", 20));
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < 10; i++) counts.merge(Folk.next(mix, counts), 1, Integer::sum);
        assertEquals(Map.of("mosskin", 5, "human", 3, "kobold", 2), counts);
        Map<String, Integer> three = new HashMap<>();
        for (int i = 0; i < 3; i++) three.merge(Folk.next(mix, three), 1, Integer::sum);
        assertEquals(3, three.size(), "three settlers are one of each kind: " + three);
    }

    @Test
    void offersThreeDecentHomesAndTopsUpWhenThereAreFewer() {
        List<Folk.Place> places = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            String culture = List.of("settler", "settler", "artificer", "starwatch", "hollowed").get(i % 5);
            places.add(new Folk.Place("site:" + i, "Place " + i, "minecraft:overworld", i * 100, 0,
                    Folk.mix(Folk.seed(2027, i), culture, ROSTER)));
        }
        for (Species s : ROSTER) {
            List<Folk.Place> offer = Folk.offer(places, s.id(), 99, Folk.OFFERED);
            assertEquals(Folk.OFFERED, offer.size(), s.id());
            assertEquals(offer, Folk.offer(places, s.id(), 99, Folk.OFFERED), "the same seed offers the same homes");
            assertTrue(offer.stream().allMatch(p -> p.share(s.id()) > 0), s.id());
        }
        List<Folk.Place> few = List.of(
                new Folk.Place("a", "A", "o", 0, 0, List.of(new Folk.Share("human", 90), new Folk.Share("kobold", 10))),
                new Folk.Place("b", "B", "o", 0, 0, List.of(new Folk.Share("kobold", 60), new Folk.Share("human", 40))),
                new Folk.Place("c", "C", "o", 0, 0, List.of(new Folk.Share("human", 100))));
        assertEquals(List.of("b", "a"), Folk.offer(few, "kobold", 1, 3).stream().map(Folk.Place::key).toList());
        assertTrue(Folk.offer(few, "graven", 1, 3).isEmpty());
    }

    @Test
    void aWeightedMixFollowsItsWeightsAndNoKinLeads() {
        Map<Species, Integer> w = new java.util.LinkedHashMap<>();
        for (Species s : ROSTER) w.put(s, 0);
        w.put(ROSTER.get(5), 9);   // graven, drawn hard
        w.put(ROSTER.get(0), 1);
        w.put(ROSTER.get(9), 30);  // kobold: kin, never leads however heavy
        w.put(ROSTER.get(1), 1);
        int gravenLeads = 0;
        for (long seed = 0; seed < 400; seed++) {
            List<Folk.Share> mix = Folk.weighted(seed, w);
            assertEquals(100, mix.stream().mapToInt(Folk.Share::percent).sum(), mix.toString());
            assertEquals(mix, Folk.weighted(seed, w), "the same seed draws the same mix");
            assertTrue(mix.stream().allMatch(s -> w.keySet().stream().anyMatch(sp -> sp.id().equals(s.species()) && w.get(sp) > 0)),
                    "a weightless species was drawn: " + mix);
            assertTrue(mix.stream().allMatch(s -> s.percent() >= 5), mix.toString());
            assertFalse(mix.get(0).species().equals("kobold") && mix.get(0).percent() >= 50, "a kin species led: " + mix);
            if (mix.get(0).species().equals("graven")) gravenLeads++;
        }
        assertTrue(gravenLeads > 250, "the heaviest leader led only " + gravenLeads + " of 400");
        assertTrue(Folk.weighted(1, Map.of()).isEmpty());
        assertEquals(List.of(new Folk.Share("human", 100)), Folk.weighted(1, Map.of(ROSTER.get(0), 3)));
    }

    @Test
    void aChosenLeadLeadsUnlessItIsKinOrWeightless() {
        Map<Species, Integer> w = new java.util.LinkedHashMap<>();
        w.put(ROSTER.get(5), 9);   // graven
        w.put(ROSTER.get(0), 1);   // human
        w.put(ROSTER.get(9), 30);  // kobold: kin
        for (long seed = 0; seed < 50; seed++) {
            List<Folk.Share> led = Folk.weighted(seed, w, "human");
            assertEquals("human", led.get(0).species(), "the chosen lead did not lead: " + led);
            assertEquals(100, led.stream().mapToInt(Folk.Share::percent).sum());
            assertEquals(Folk.weighted(seed, w), Folk.weighted(seed, w, "kobold"), "a kin lead was taken");
            assertEquals(Folk.weighted(seed, w), Folk.weighted(seed, w, "mosskin"), "a weightless lead was taken");
        }
    }
}
