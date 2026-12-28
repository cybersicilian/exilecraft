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
    void rollsPayOnlyForTheBoonsTheyCanTake() {
        assertEquals(1, Creation.rolledFlaws(1, 2, 2));
        for (int innate = 0; innate <= 2; innate++) {
            for (int slots = 0; slots <= Creation.MAX_BOONS; slots++) {
                for (int available = 0; available <= Creation.MAX_FLAWS; available++) {
                    int flaws = Creation.rolledFlaws(innate, slots, available);
                    int possible = Math.min(slots, innate + available);
                    assertTrue(flaws >= 0 && flaws <= available);
                    assertEquals(possible, Math.min(slots, innate + flaws));
                    assertTrue(flaws == 0 || innate + flaws == possible);
                }
            }
        }
    }

    @Test
    void theShortFormsCarryNoBoonAndSpareNobody() {
        assertEquals("", new Background("a", "A", Background.Group.TRADE, List.of(), "", "", "").boon());
        assertEquals("", new Background("a", "A", Background.Group.TRADE, List.of(), "", "", "", null).boon());
        assertEquals(Set.of(), new Flaw("f", "F", "", verb("v")).spares());
        assertFalse(new Flaw("f", "F", "", Effects.NONE).pickable("duskfolk"));
    }
}
