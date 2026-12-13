package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Irrigation.Drink;
import com.cybersicilian.exile.rules.Irrigation.Field;
import com.cybersicilian.exile.rules.Irrigation.Tuning;
import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import org.junit.jupiter.api.Test;

class IrrigationTest {
    static final Tuning T = Tuning.DEFAULTS;
    static final Outdoor DESERT = new Outdoor(RoomClimate.celsiusOfBiome(2.0f), 0.0);
    static final Outdoor SAVANNA = new Outdoor(RoomClimate.celsiusOfBiome(1.2f), 0.0);
    static final Outdoor PLAINS = new Outdoor(RoomClimate.celsiusOfBiome(0.8f), 0.4);
    static final Outdoor SWAMP = new Outdoor(RoomClimate.celsiusOfBiome(0.8f), 0.9);

    @Test
    void onlyDryPlacesAreTouched() {
        assertEquals(Field.UNTOUCHED, Irrigation.field(PLAINS, false, false));
        assertEquals(Field.UNTOUCHED, Irrigation.field(SWAMP, false, false));
        assertEquals(Field.PARCHED, Irrigation.field(DESERT, false, false));
        assertEquals(Field.WATERED, Irrigation.field(DESERT, false, true));
        assertEquals(Field.PARCHED, Irrigation.field(SAVANNA, false, false));
    }

    @Test
    void dryCropsIgnoreTheRule() {
        assertEquals(Field.UNTOUCHED, Irrigation.field(DESERT, true, false));
    }

    @Test
    void parchedGrowsAtAThird() {
        assertEquals(1.0 / 3.0, Irrigation.growth(Field.PARCHED, T), 1e-9);
        assertEquals(1.0, Irrigation.growth(Field.WATERED, T));
        assertEquals(1.0, Irrigation.growth(Field.UNTOUCHED, T));
        int kept = 0;
        for (int i = 0; i < 300; i++) if (!Irrigation.holdsBack(Field.PARCHED, T, i / 300.0)) kept++;
        assertEquals(100, kept);
        for (int i = 0; i < 300; i++) assertFalse(Irrigation.holdsBack(Field.WATERED, T, i / 300.0));
    }

    @Test
    void hotPlacesDrinkMore() {
        assertEquals(38, Irrigation.stageDraw(DESERT, T));
        assertEquals(25, Irrigation.stageDraw(PLAINS, T));
        assertEquals(27, Irrigation.stagesPerSource(DESERT, T));
        assertEquals(40, Irrigation.stagesPerSource(PLAINS, T));
    }

    @Test
    void theLedgerDrinksWholeBlocks() {
        assertEquals(new Drink(962, 0), Irrigation.drink(924, 38, T));
        assertEquals(new Drink(0, 1), Irrigation.drink(962, 38, T));
        assertEquals(new Drink(500, 2), Irrigation.drink(0, 2500, T));
        int owed = 0, drunk = 0;
        for (int stage = 0; stage < 27; stage++) {
            Drink d = Irrigation.drink(owed, Irrigation.stageDraw(DESERT, T), T);
            owed = d.owedMb();
            drunk += d.sourcesDrunk();
        }
        assertEquals(1, drunk, "27 desert stages drink one block");
    }

    @Test
    void anOllaSipsAndADryOneLeavesTheRestToBeFound() {
        assertEquals(10, Irrigation.ollaDraw(25), "an olla draws 40% of a stage");
        assertEquals(15, Irrigation.ollaDraw(38), "and of a hot stage");
        assertEquals(1, Irrigation.ollaDraw(1), "never nothing while the stage draws");
        assertEquals(0, Irrigation.ollaDraw(0));
        assertEquals(new Irrigation.Paid(10, 0), Irrigation.payFromWaterer(25, 10, 600), "a full olla pays the stage");
        assertEquals(new Irrigation.Paid(5, 13), Irrigation.payFromWaterer(25, 10, 5), "half its share leaves half the draw");
        assertEquals(new Irrigation.Paid(0, 25), Irrigation.payFromWaterer(25, 10, 0), "an empty olla pays nothing");
        assertEquals(new Irrigation.Paid(25, 0), Irrigation.payFromWaterer(25, 25, 1000), "a drip line pays the whole draw");
    }

    @Test
    void fertigationSpreadsOneAmendmentOverSixteenStages() {
        SoilNutrients hand = new SoilNutrients(0.32, 0.16, 0.0);
        SoilNutrients dose = Irrigation.fertigationDose(hand, 1);
        assertEquals(0.02, dose.nitrogen(), 1e-9);
        assertEquals(0.01, dose.phosphorus(), 1e-9);
        assertEquals(0.0, dose.potassium(), 1e-9);
        // An amendment that covers nine soils by hand carries nine soils' worth through the line.
        assertEquals(0.18, Irrigation.fertigationDose(hand, 9).nitrogen(), 1e-9);
        assertEquals(1.0, Irrigation.fertigationDose(new SoilNutrients(1, 1, 1), 400).nitrogen(), "capped at 1");
    }

    @Test
    void tuningIsClamped() {
        Tuning t = new Tuning(2, -5, -1, 0);
        assertEquals(1.0, t.parchedGrowth());
        assertEquals(0, t.stageMb());
        assertEquals(1, t.sourceMb());
        assertEquals(Integer.MAX_VALUE, Irrigation.stagesPerSource(DESERT, t));
    }
}
