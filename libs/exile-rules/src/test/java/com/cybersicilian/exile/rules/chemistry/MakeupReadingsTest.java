package com.cybersicilian.exile.rules.chemistry;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.chemistry.Makeup.Compound;
import com.cybersicilian.exile.rules.chemistry.Makeup.Flag;
import com.cybersicilian.exile.rules.chemistry.Makeup.Part;
import com.cybersicilian.exile.rules.chemistry.Makeup.Property;
import com.cybersicilian.exile.rules.world.AirMix;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** #3180: smoke and soil read off what a thing is made of. */
class MakeupReadingsTest {
    static final Compound PYRITE = new Compound("iron_disulfide", "Iron disulfide", List.of("Fe", "S"), Set.of(), Set.of());
    static final Compound COAL = new Compound("carbon", "Carbon", List.of("C"), Set.of(), Set.of(Flag.FUEL));
    static final Compound CINNABAR = new Compound("mercury_sulfide", "Mercury sulfide", List.of("Hg", "S"), Set.of(Property.TOXIC), Set.of(Flag.POLLUTANT));
    static final Compound UREA = new Compound("urea", "Urea", List.of("C", "H", "N", "O"), Set.of(), Set.of(Flag.NITROGEN));
    static final Compound WATER = new Compound("water", "Water", List.of("H", "O"), Set.of(), Set.of());
    static final Compound LIME = new Compound("calcium_oxide", "Calcium oxide", List.of("Ca", "O"), Set.of(), Set.of(Flag.BASE));

    static Makeup of(Part... parts) { return Makeup.of(List.of(parts), List.of()); }

    @Test
    void sulphurSmokesAsSulphurDioxideAndCoalAsTheDefault() {
        AirMix.Mix pyrite = MakeupReadings.air(of(new Part(PYRITE, 1))).orElseThrow();
        assertEquals(1.0, pyrite.share(AirMix.Compound.SULPHUR_DIOXIDE), 1e-9);
        AirMix.Mix coal = MakeupReadings.air(of(new Part(COAL, 1))).orElseThrow();
        assertEquals(AirMix.Mix.DEFAULT.share(AirMix.Compound.SOOT), coal.share(AirMix.Compound.SOOT), 1e-9);
        AirMix.Mix cinnabar = MakeupReadings.air(of(new Part(CINNABAR, 1))).orElseThrow();
        assertEquals(0.5, cinnabar.share(AirMix.Compound.MERCURY), 1e-9);
        assertTrue(MakeupReadings.air(of(new Part(WATER, 1))).isEmpty(), "water gives no smoke");
        assertTrue(MakeupReadings.air(Makeup.NONE).isEmpty());
    }

    @Test
    void aNewHerbGetsASoilValueFromItsCompoundsAlone() {
        MakeupReadings.Soil herb = MakeupReadings.soil(of(new Part(UREA, 1), new Part(WATER, 1))).orElseThrow();
        assertEquals(0.25, herb.add().nitrogen(), 1e-9);
        assertEquals(0, herb.add().phosphorus(), 1e-9);
        assertTrue(MakeupReadings.soil(of(new Part(UREA, 1), new Part(WATER, 9))).isEmpty(), "a trace is no fertiliser");
        assertTrue(MakeupReadings.soil(of(new Part(LIME, 1))).orElseThrow().ph() > 0, "lime sweetens the soil");
    }
}
