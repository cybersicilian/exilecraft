package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AirMixTest {
    private static final AirModel.Params NO_DECAY = new AirModel.Params(0, 30, 0.2, 0);
    private static final long ORIGIN = AirModel.key(0, 0);

    @Test
    void weightsNormaliseToShares() {
        Mix m = Mix.of(Map.of(Compound.SULPHUR_DIOXIDE, 3.0, Compound.SOOT, 1.0, Compound.MERCURY, -2.0));
        assertEquals(0.75, m.share(Compound.SULPHUR_DIOXIDE), 1e-9);
        assertEquals(0.25, m.share(Compound.SOOT), 1e-9);
        assertEquals(0, m.share(Compound.MERCURY), "a negative weight counts as none");
        assertEquals(Mix.DEFAULT, Mix.of(Map.of()), "no weights: wood smoke");
    }

    @Test
    void idsRoundTrip() {
        for (Compound c : Compound.values()) assertEquals(c, Compound.byId(c.id()).orElseThrow());
        assertTrue(Compound.byId("ozone").isEmpty());
    }

    @Test
    void compoundsAddUpToTheTotalAirModel() {
        Mix roast = Mix.of(Map.of(Compound.SULPHUR_DIOXIDE, 0.6, Compound.CARBON_DIOXIDE, 0.4));
        Map<Compound, Map<Long, Double>> emitted = new EnumMap<>(Compound.class);
        AirMix.split(100, roast).forEach((c, v) -> emitted.put(c, Map.of(ORIGIN, v)));
        Map<Compound, Map<Long, Double>> mix = AirMix.step(Map.of(), emitted, Map.of(), k -> 2.0, NO_DECAY);
        Map<Long, Double> total = AirModel.step(Map.of(), Map.of(ORIGIN, 100.0), k -> 2.0, NO_DECAY);
        double sum = 0;
        for (Map<Long, Double> m : mix.values()) sum += m.getOrDefault(ORIGIN, 0.0);
        assertEquals(total.get(ORIGIN), sum, 1e-9, "the land takes from each compound by its share");
        assertEquals(0.6, AirMix.shares(mix, ORIGIN).get(Compound.SULPHUR_DIOXIDE), 1e-9);
    }

    @Test
    void scrubbingKeepsTheMix() {
        Map<Compound, Map<Long, Double>> air = new EnumMap<>(Compound.class);
        air.put(Compound.MERCURY, Map.of(ORIGIN, 30.0));
        air.put(Compound.SOOT, Map.of(ORIGIN, 70.0));
        Map<Compound, Map<Long, Double>> next = AirMix.step(air, Map.of(), Map.of(ORIGIN, 50.0), k -> 0, NO_DECAY);
        assertEquals(0.3, AirMix.shares(next, ORIGIN).get(Compound.MERCURY), 1e-9);
        assertEquals(40.0, next.get(Compound.MERCURY).get(ORIGIN) + next.get(Compound.SOOT).get(ORIGIN), 1e-9,
                "half scrubbed, then a fifth spread away");
    }

    @Test
    void aMercuryOnlySourceLeavesNoArsenic() {
        Map<Compound, Map<Long, Double>> emitted = new EnumMap<>(Compound.class);
        AirMix.split(10, Mix.of(Map.of(Compound.MERCURY, 1.0))).forEach((c, v) -> emitted.put(c, Map.of(ORIGIN, v)));
        Map<Compound, Map<Long, Double>> mix = AirMix.step(Map.of(), emitted, Map.of(), k -> 0, NO_DECAY);
        assertEquals(1.0, AirMix.shares(mix, ORIGIN).get(Compound.MERCURY), 1e-9);
        assertNull(AirMix.shares(mix, ORIGIN).get(Compound.ARSENIC));
        assertTrue(AirMix.shares(Map.of(), ORIGIN).isEmpty(), "clean air has no shares");
    }
}
