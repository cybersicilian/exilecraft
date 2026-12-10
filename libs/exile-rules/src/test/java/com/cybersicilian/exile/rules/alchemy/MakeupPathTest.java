package com.cybersicilian.exile.rules.alchemy;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.chemistry.Makeup.Compound;
import com.cybersicilian.exile.rules.chemistry.Makeup.Part;
import com.cybersicilian.exile.rules.chemistry.Makeup.Property;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MakeupPathTest {
    static Compound c(String id, Property... ps) { return new Compound(id, id, List.of("H"), Set.of(ps), Set.of()); }

    static final Compound WATER = c("water"), STARCH = c("starch", Property.RESTORATIVE),
            NITRE = c("potassium_nitrate", Property.VOLATILE), SUCROSE = c("sucrose", Property.STIMULANT),
            VENOM = c("venom", Property.TOXIC), CARBON = c("carbon");

    static Makeup m(Part... parts) { return Makeup.of(List.of(parts), List.of()); }

    @Test
    void aRestorativeHerbHeadsNorth() {
        Vec3 end = MakeupPath.of("x:herb", m(new Part(WATER, 8), new Part(STARCH, 2))).orElseThrow().end();
        assertEquals(0, end.x(), 1e-9);
        assertEquals(MakeupPath.LENGTH, end.y(), 1e-9);
    }

    @Test
    void aVolatileSaltHeadsWest() {
        Vec3 end = MakeupPath.of("x:salt", m(new Part(NITRE, 15), new Part(CARBON, 3))).orElseThrow().end();
        assertEquals(-MakeupPath.LENGTH, end.x(), 1e-9);
        assertEquals(0, end.y(), 1e-9);
    }

    @Test
    void legsGoLargestFirstAndSumToTheFullLength() {
        List<Vec3> legs = MakeupPath.legs(m(new Part(SUCROSE, 1), new Part(VENOM, 3))).orElseThrow();
        assertEquals(2, legs.size());
        assertTrue(legs.get(0).y() < 0, "venom, the larger part, steers first (south)");
        assertTrue(legs.get(1).x() > 0, "then sucrose east");
        Vec3 end = legs.get(0).plus(legs.get(1));
        assertEquals(MakeupPath.LENGTH, end.length(), 1e-9);
        assertEquals(3.0, -end.y() / end.x(), 1e-9, "the heading follows the shares");
    }

    @Test
    void nothingThatSteersGivesNoPath() {
        assertTrue(MakeupPath.of("x:flint", m(new Part(WATER, 5), new Part(CARBON, 5))).isEmpty());
        assertTrue(MakeupPath.of("x:none", Makeup.NONE).isEmpty());
        assertTrue(MakeupPath.of("x:even", m(new Part(STARCH, 2), new Part(VENOM, 2))).isEmpty(), "north and south cancel");
    }
}
