package com.cybersicilian.exile.rules.character;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Skill;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class TraitDrawTest {
    private static final Background CLASS = new Background("fisher", "Fisher", Background.Group.ADVENTURER,
            List.of(Skill.values()[0], Skill.values()[1]), "a rod", "f0", "", "b0");

    private static Creation.Catalog catalog(int count) {
        var species = new Species("human", "Human", "", "Gift", "", "", "", "settler", Effects.NONE);
        var boons = new LinkedHashSet<String>();
        var flaws = new LinkedHashMap<String, Flaw>();
        for (int i = 0; i < count; i++) {
            boons.add("b" + i);
            String id = "f" + i;
            var effect = new Effects(List.of(), Map.of(), List.of(), Set.of(id), 0);
            flaws.put(id, new Flaw(id, id, "", effect, i == 1 ? Set.of("human") : Set.of(),
                    i >= 2 && i <= 4 ? "vision" : ""));
        }
        flaws.put("blank", new Flaw("blank", "blank", "", Effects.NONE));
        return new Creation.Catalog(Map.of("human", species), Map.of("fisher", CLASS), boons, flaws,
                Map.of(), new TraitRules(Map.of(), Map.of()));
    }

    private static Sheet sheet(String boon, String flaw) {
        return new Sheet("Mara", "human", "fisher", List.of(boon), List.of(flaw));
    }

    @Test void dealsTenAndChecksSelectionsOnTheServer() {
        var c = catalog(32);
        var seen = new HashSet<String>();
        for (int i = 0; i < 100; i++) {
            var draw = TraitDraw.deal(c, i);
            var boons = TraitDraw.choices(draw.boons(), Function.identity(), CLASS.boon(), id -> false);
            var flaws = TraitDraw.choices(draw.flaws(), Function.identity(), CLASS.flaw(), id -> !c.flaws().get(id).pickable("human"));
            assertEquals(10, new HashSet<>(boons).size());
            assertEquals(10, new HashSet<>(flaws).size());
            assertTrue(Collections.disjoint(flaws, Set.of("blank", "f0", "f1")));
            assertFalse(boons.contains("b0"));
            assertTrue(flaws.stream().filter(id -> !c.flaws().get(id).family().isEmpty()).count() <= 1);
            seen.addAll(flaws);
            for (int n = 0; n < 10; n++) assertTrue(draw.problem(sheet(boons.get(n), flaws.get(n)), c).isEmpty());
            String other = c.feats().stream().filter(b -> !b.equals("b0") && !boons.contains(b)).findFirst().orElseThrow();
            assertEquals(Optional.of("boon"), draw.problem(sheet(other, flaws.getFirst()), c));
            String spare = draw.flaws().stream().filter(f -> !flaws.contains(f) && !Set.of("f0", "f1").contains(f)).findFirst().orElseThrow();
            assertEquals(Optional.of("flaw"), draw.problem(sheet(boons.getFirst(), spare), c));
            assertEquals(Optional.of("points"), draw.problem(new Sheet("Mara", "human", "fisher", List.of(boons.getFirst()), List.of()), c));
        }
        assertTrue(seen.containsAll(Set.of("f2", "f3", "f4")));
    }

    @Test void survivesReorderingAndHandlesSmallPacks() {
        var c = catalog(32);
        var reversed = new LinkedHashMap<>(c.flaws()).reversed();
        var reordered = new Creation.Catalog(c.species(), c.backgrounds(), new LinkedHashSet<>(c.feats()).reversed(), reversed);
        assertEquals(TraitDraw.deal(c, 42), TraitDraw.deal(reordered, 42));
        assertNotEquals(TraitDraw.deal(c, 42), TraitDraw.deal(c, 43));
        var tiny = TraitDraw.deal(catalog(2), 7);
        assertEquals(List.of("b1"), TraitDraw.choices(tiny.boons(), Function.identity(), "b0", id -> false));
        assertTrue(TraitDraw.choices(tiny.flaws(), Function.identity(), "f0", "f1"::equals).isEmpty());
    }
}
