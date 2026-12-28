package com.cybersicilian.exile.rules.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Skill;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A background carries a boon and a flaw of its own, and some species are spared some flaws. */
class CreationTraitsTest {
    private static final Background FISHER = new Background("fisher", "Fisher", Background.Group.ADVENTURER,
            List.of(Skill.values()[0], Skill.values()[1]), "a rod", "claustrophobic", "x", "weatherwise");

    private static Effects verb(String verb) { return new Effects(List.of(), Map.of(), List.of(), Set.of(verb), 0); }

    private static Species species(String id) { return new Species(id, id, "", "Verb", "", "", "", "settler", Effects.NONE); }

    private static Creation.Catalog catalog() {
        Flaw limp = new Flaw("old_wound", "Old wound", "", verb("old_wound"), Set.of("myrmid"));
        Flaw tight = new Flaw("claustrophobic", "Claustrophobic", "", verb("claustrophobic"));
        return new Creation.Catalog(Map.of("duskfolk", species("duskfolk"), "myrmid", species("myrmid")),
                Map.of("fisher", FISHER), Set.of("weatherwise", "diver"), Map.of(limp.id(), limp, tight.id(), tight));
    }

    private static Optional<String> problem(String species, String boon, String flaw) {
        return Creation.problem(new Sheet("Mara Coldwater", species, "fisher", List.of(boon), List.of(flaw)), catalog());
    }

    @Test
    void aBackgroundsOwnBoonAndFlawAreNotTakenAgain() {
        assertEquals(Optional.empty(), problem("duskfolk", "diver", "old_wound"));
        assertEquals(Optional.of("boon"), problem("duskfolk", "weatherwise", "old_wound"));
        assertEquals(Optional.of("flaw"), problem("duskfolk", "diver", "claustrophobic"));
    }

    @Test
    void aSparedSpeciesCantTakeTheFlaw() {
        assertEquals(Optional.of("flaw"), problem("myrmid", "diver", "old_wound"));
        Flaw limp = catalog().flaws().get("old_wound");
        assertTrue(limp.pickable("duskfolk"));
        assertFalse(limp.pickable("myrmid"));
    }

    @Test
    void pricesAndSlotsAreIndependentAndTheServerRechecksTheSheet() {
        var base = catalog();
        var prices = new TraitRules(Map.of("packrat", 2, "nearsighted", 2), Map.of("old_wound", "jumpy"));
        var flaws = new java.util.LinkedHashMap<>(base.flaws());
        for (String id : List.of("nearsighted", "jumpy")) flaws.put(id, new Flaw(id, id, "", verb(id)));
        var c = new Creation.Catalog(base.species(), base.backgrounds(), Set.of("packrat", "diver", "third"),
                flaws, Map.of(), prices);
        Sheet shortOne = new Sheet("Mara", "duskfolk", "fisher", List.of("packrat"), List.of("jumpy"));
        assertEquals(Optional.of("points"), Creation.problem(shortOne, c));
        Sheet paid = new Sheet("Mara", "duskfolk", "fisher", List.of("packrat"), List.of("jumpy", "old_wound"));
        assertEquals(Optional.empty(), Creation.problem(paid, c));
        assertEquals(0, Creation.left(paid, c));
        Sheet both = new Sheet("Mara", "duskfolk", "fisher", List.of("packrat", "diver"), List.of("jumpy", "nearsighted"));
        assertEquals(Optional.empty(), Creation.problem(both, c));
        assertEquals(0, Creation.left(both, c));
        assertEquals(Optional.of("boons"), Creation.problem(new Sheet("Mara", "duskfolk", "fisher",
                List.of("packrat", "diver", "third"), both.flaws()), c));
        assertEquals(Optional.of("flaw"), Creation.problem(new Sheet("Mara", "duskfolk", "fisher",
                List.of("packrat"), List.of("nearsighted", "nearsighted")), c));
    }

    @Test
    void anImmuneSpeciesPaysItsSubstituteOnlyOnce() {
        var base = catalog();
        var bg = new Background("hunter", "Hunter", FISHER.group(), FISHER.headStart(), "", "old_wound", "", "weatherwise");
        var c = new Creation.Catalog(base.species(), Map.of(bg.id(), bg), base.feats(), base.flaws(), Map.of(),
                new TraitRules(Map.of(), Map.of("old_wound", "claustrophobic")));
        assertEquals("old_wound", c.classFlaw(bg, "duskfolk"));
        assertEquals("claustrophobic", c.classFlaw(bg, "myrmid"));
        assertTrue(Creation.pickableFlaws(c, bg.id(), "myrmid").isEmpty());
        assertEquals(Optional.of("flaw"), Creation.problem(new Sheet("Mara", "myrmid", bg.id(),
                List.of("diver"), List.of("claustrophobic")), c));
    }

    @Test
    void rollsPayForSelectionsEvenWithShortPools() {
        var rules = new TraitRules(Map.of("packrat", 2, "near", 2), Map.of());
        List<String> boons = List.of("packrat", "a", "b");
        List<String> flaws = List.of("near", "x", "y");
        assertEquals(new TraitRules.Roll(List.of("packrat", "a"), List.of("near", "x")),
                rules.roll(0, boons, 2, flaws, 2));
        assertEquals(List.of("a", "b"), rules.roll(0, boons, 2, flaws, 1).boons());
        assertEquals(List.of("x"), rules.roll(1, List.of("a", "b"), 2, flaws, 2).flaws());
        assertTrue(rules.roll(1, List.of("packrat"), 2, List.of(), 2).boons().isEmpty());
        assertTrue(rules.roll(0, List.of(), 2, flaws, 2).flaws().isEmpty());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new TraitRules(Map.of("x", 0), Map.of()));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new TraitRules(Map.of("x", 2), Map.of("x", "y")));
    }

    @Test
    void theShortFormsCarryNoBoonAndSpareNobody() {
        assertEquals("", new Background("a", "A", Background.Group.TRADE, List.of(), "", "", "").boon());
        assertEquals("", new Background("a", "A", Background.Group.TRADE, List.of(), "", "", "", null).boon());
        assertEquals(Set.of(), new Flaw("f", "F", "", verb("v")).spares());
        assertFalse(new Flaw("f", "F", "", Effects.NONE).pickable("duskfolk"));
    }
}
