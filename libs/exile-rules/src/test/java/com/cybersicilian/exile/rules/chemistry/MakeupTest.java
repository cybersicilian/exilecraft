package com.cybersicilian.exile.rules.chemistry;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.chemistry.Makeup.Compound;
import com.cybersicilian.exile.rules.chemistry.Makeup.Flag;
import com.cybersicilian.exile.rules.chemistry.Makeup.Property;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MakeupTest {
    static final Compound APATITE = new Compound("calcium_phosphate", "Calcium phosphate", List.of("Ca", "P", "O"),
            Set.of(Property.RESTORATIVE), Set.of(Flag.BASE, Flag.PHOSPHORUS));
    static final Compound COLLAGEN = new Compound("collagen", "Collagen", List.of("C", "H", "O", "N"),
            Set.of(Property.RESTORATIVE), Set.of(Flag.NITROGEN));

    static MakeupTable table(List<String> problems) {
        Map<String, Map<String, Integer>> rows = new LinkedHashMap<>();
        Map<String, Integer> bone = new LinkedHashMap<>();
        bone.put("collagen", 4);
        bone.put("calcium_phosphate", 6);
        bone.put("unobtainium", 1);
        rows.put("minecraft:bone", bone);
        return MakeupTable.of(Map.of(APATITE.id(), APATITE, COLLAGEN.id(), COLLAGEN), rows,
                Map.of("minecraft:bone", List.of("Ca", "P", "O", "C"), "minecraft:flint", List.of("Si", "O")), problems);
    }

    @Test
    void boneIsMostlyCalciumPhosphate() {
        List<String> problems = new ArrayList<>();
        Makeup bone = table(problems).of("minecraft:bone");
        assertEquals(List.of(APATITE, COLLAGEN), bone.compounds(), "largest part first");
        assertEquals(6, bone.parts("calcium_phosphate"));
        assertEquals(0.6, bone.share("calcium_phosphate"), 1e-9);
        assertEquals(List.of("Ca", "P", "O", "C", "H", "N"), bone.elements(), "the row's elements, then what compounds add");
        assertTrue(bone.has(Property.RESTORATIVE));
        assertTrue(bone.has(Flag.PHOSPHORUS));
        assertFalse(bone.has(Property.TOXIC));
        assertEquals(1, problems.size(), "the unknown compound is reported, not fatal");
    }

    @Test
    void elementsOnlyAndUnknown() {
        MakeupTable t = table(null);
        Makeup flint = t.of("minecraft:flint");
        assertTrue(flint.parts().isEmpty());
        assertEquals(List.of("Si", "O"), flint.elements());
        assertSame(Makeup.NONE, t.of("minecraft:air"));
        assertSame(t.of("minecraft:bone"), t.of("minecraft:bone"), "cached");
    }

    @Test
    void namesParse() {
        assertEquals(Property.VOLATILE, Property.named("volatile").orElseThrow());
        assertEquals(Flag.FUEL, Flag.named(" Fuel ").orElseThrow());
        assertTrue(Flag.named("sour").isEmpty());
    }
}
