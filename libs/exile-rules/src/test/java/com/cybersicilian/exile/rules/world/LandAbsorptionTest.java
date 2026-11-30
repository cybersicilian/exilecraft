package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class LandAbsorptionTest {
    private static final AirModel.Params P = new AirModel.Params(900, 30, 0.15, 0.01);
    private static final long FOREST = AirModel.key(-30, 0);
    private static final long QUARRY = AirModel.key(30, 0);

    @Test
    void sampleColumnsAreStripCentres() {
        assertArrayEquals(new int[]{2, 6, 10, 14}, LandAbsorption.offsets(LandAbsorption.PER_SIDE));
        assertArrayEquals(new int[]{8}, LandAbsorption.offsets(1));
    }

    @Test
    void aChunkAbsorbsTheMeanOfItsSamples() {
        assertEquals(1.0, LandAbsorption.chunkRate(new double[]{1.5, 1.5, 0.5, 0.5}), 1e-12);
        assertEquals(0.0, LandAbsorption.chunkRate(new double[0]));
        assertEquals(0.5, LandAbsorption.chunkRate(new double[]{-1, 1}), 1e-12, "negative rates count as none");
    }

    @Test
    void forestClearsFasterThanStone() {
        // Same air, same decay; only the land differs: west of x = 0 is forest (leaves, 1.5 per minute), east is
        // stone (0.05). Twenty steps can't carry either cloud across the line.
        Map<Long, Double> air = Map.of(FOREST, 200.0, QUARRY, 200.0);
        for (int i = 0; i < 20; i++) {
            air = AirModel.step(air, Map.of(), k -> P.perStep(AirModel.x(k) < 0 ? 1.5 : 0.05), P);
        }
        double forest = 0, stone = 0;
        for (Map.Entry<Long, Double> e : air.entrySet()) {
            if (AirModel.x(e.getKey()) < 0) forest += e.getValue(); else stone += e.getValue();
        }
        assertTrue(forest < stone / 2, "forest " + forest + " vs stone " + stone);
    }

    @Test
    void aForestSoaksOneFurnaceThatStoneLetsBuild() {
        // One lit furnace (2 per minute) for an hour: the forest chunk stays far cleaner than bare stone.
        Map<Long, Double> forest = Map.of(), stone = Map.of();
        Map<Long, Double> furnace = Map.of(FOREST, P.perStep(2));
        for (int i = 0; i < 120; i++) {
            forest = AirModel.step(forest, furnace, k -> P.perStep(1.5), P);
            stone = AirModel.step(stone, furnace, k -> P.perStep(0.05), P);
        }
        assertTrue(AirModel.total(forest) < AirModel.total(stone) / 2,
                "forest region " + AirModel.total(forest) + " vs stone region " + AirModel.total(stone));
    }

    @Test
    void absorptionNeverMakesAirNegativeOrResurrectsCells() {
        Map<Long, Double> out = AirModel.step(Map.of(FOREST, 1.0), Map.of(), k -> 1000, P);
        assertTrue(out.isEmpty());
        assertEquals(AirModel.step(Map.of(FOREST, 5.0), Map.of(), P),
                AirModel.step(Map.of(FOREST, 5.0), Map.of(), k -> -3, P), "a negative absorption is none");
    }
}
