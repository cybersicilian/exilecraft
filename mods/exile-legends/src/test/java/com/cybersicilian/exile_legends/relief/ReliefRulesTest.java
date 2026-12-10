package com.cybersicilian.exile_legends.relief;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_legends.relief.ReliefRules.Disaster;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReliefRulesTest {
    @Test
    void aFloodSpoilsGrainAndAsksForItBack() {
        ReliefRules.Struck s = ReliefRules.strike(Disaster.FLOOD, 1, Map.of("grain", 100.0, "produce", 40.0), 10);
        assertEquals(40, s.lost().get("grain"));
        assertEquals(12, s.lost().get("produce"));
        assertEquals(0, s.lost().get("cloth"));
        assertEquals("grain", s.relief().get(0).commodity());
        assertEquals(40, s.relief().get(0).amount());
        assertEquals(12, s.relief().get(1).amount());
        assertEquals(8, s.safetyHit());
    }

    @Test
    void aTownWithNothingToLoseStillAsksForEnoughForItsPeople() {
        ReliefRules.Struck s = ReliefRules.strike(Disaster.WILDFIRE, 0, Map.of(), 9);
        assertEquals(12, s.relief().get(0).amount());
        assertEquals("timber", s.relief().get(0).commodity());
        assertEquals("cloth", s.relief().get(1).commodity());
    }

    @Test
    void strongerFunnelsHitHarderUpToACap() {
        assertTrue(ReliefRules.severity(Disaster.TORNADO, 4) > ReliefRules.severity(Disaster.TORNADO, 1));
        assertEquals(1.75, ReliefRules.severity(Disaster.TORNADO, 9));
        assertEquals(64, ReliefRules.strike(Disaster.TORNADO, 5, Map.of("timber", 1000.0), 3).relief().get(0).amount());
    }

    @Test
    void aSackTakesAShareOfEveryStoreAndAsksForTheWorst() {
        ReliefRules.Struck s = ReliefRules.strike(Disaster.SACK, 1, Map.of("cloth", 200.0, "stone", 100.0, "glass", 5.0), 10);
        assertEquals(30, s.lost().get("cloth"));
        assertEquals(15, s.lost().get("stone"));
        assertFalse(s.lost().containsKey("glass"), "nothing taken from a store too small to take from");
        assertEquals(0, s.safetyHit(), "the invasion's own loss is the safety hit");
        assertEquals("cloth", s.relief().get(0).commodity());
        assertEquals(32, s.relief().get(0).amount());
        assertEquals("stone", s.relief().get(1).commodity());
        assertEquals(16, s.relief().get(1).amount());
    }

    @Test
    void aSackedTownWithNothingAsksForGrainAndTimber() {
        ReliefRules.Struck s = ReliefRules.strike(Disaster.SACK, 1, Map.of(), 9);
        assertEquals("grain", s.relief().get(0).commodity());
        assertEquals("timber", s.relief().get(1).commodity());
        assertEquals(12, s.relief().get(0).amount());
    }

    @Test
    void reliefIsARealShareOfAMetAsk() {
        assertEquals(Optional.of(Relationship.Event.RELIEF), ReliefRules.reward(true, 4, 16));
        assertEquals(Optional.of(Relationship.Event.LIKED_GIFT), ReliefRules.reward(true, 3, 16));
        assertEquals(Optional.of(Relationship.Event.LIKED_GIFT), ReliefRules.reward(false, 16, 32));
        assertEquals(Optional.empty(), ReliefRules.reward(true, 0, 16));
    }

    @Test
    void oneDisasterAtATime() {
        assertTrue(ReliefRules.fresh(null, 10));
        assertFalse(ReliefRules.fresh(8L, 10));
        assertTrue(ReliefRules.fresh(4L, 10));
        assertTrue(ReliefRules.abandoned(7, 16));
        assertFalse(ReliefRules.abandoned(8, 16));
    }

    @Test
    void aNeighbourSendsHalfItsSurplusUpToHalfTheAsk() {
        assertEquals(0, ReliefRules.aid(10, 20, 32, 0), "no surplus, no aid");
        assertEquals(5, ReliefRules.aid(30, 20, 32, 0), "half of a surplus of ten");
        assertEquals(16, ReliefRules.aid(1000, 20, 32, 0), "never more than half the ask");
        assertEquals(6, ReliefRules.aid(1000, 20, 32, 10), "less what other neighbours sent");
        assertEquals(0, ReliefRules.aid(1000, 20, 32, 16));
    }
}
