package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class LegacyDraftTest {
    private final Perks.Node cap = new Perks.Node("mining.example",Skill.MINING,"Example","Test","stone","mining.start",90,true);

    @Test void bonusPickDoesNotSpendEarnedLevels() {
        var p = new Progress();
        p.restoreDrafts(0,2);
        assertTrue(p.inherit(cap));
        assertEquals(3,p.draftsPending());
        assertEquals(List.of("perk:mining.example"),p.offer());
        assertEquals(Draft.ChooseResult.OK,p.choose(List.of("perk:mining.example")));
        assertEquals(2,p.draftsPending());
        assertTrue(p.has(cap.id()));
        assertFalse(p.inherit(cap));
    }

    @Test void existingOfferSurvives() {
        var p = new Progress();
        p.restoreOffer(List.of("perk:mining.other"));
        assertFalse(p.inherit(cap));
        assertEquals(List.of("perk:mining.other"),p.offer());
        assertEquals(0,p.draftCredit());
    }

    @Test void rejectOrdinaryNodes() {
        assertFalse(new Progress().inherit(new Perks.Node("mining.start",Skill.MINING,"Start","Test","stone","mining.root",5,false)));
    }
}
