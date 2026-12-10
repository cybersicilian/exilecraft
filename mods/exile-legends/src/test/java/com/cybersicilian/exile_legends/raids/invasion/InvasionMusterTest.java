package com.cybersicilian.exile_legends.raids.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.Muster;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** An invasion file's {@code muster} block, the herald's words for the roles, and the turn of the waves (#555). */
class InvasionMusterTest {
    private static final String WARBAND = """
            {"name": "The Grey Warband",
             "muster": {"budget": [12, 18, 24],
                        "roster": [{"entity": "minecraft:pillager", "role": "ranged"},
                                   {"entity": "minecraft:vindicator", "points": 2},
                                   {"entity": "minecraft:spider", "role": "climber", "points": 2},
                                   {"entity": "minecraft:ravager", "role": "breacher", "points": 5, "act": 2}]},
             "leader": {"entity": "minecraft:evoker", "name": "the Grey Captain", "points": 6, "wave": 3}}""";

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    private static InvasionDefinition warband() {
        return InvasionDefinition.parse("exile_legends:grey_warband", json(WARBAND));
    }

    @Test
    void aMusterBlockParsesIntoBudgetsAndARoster() {
        InvasionDefinition d = warband();
        assertTrue(d.waves().isEmpty());
        assertEquals(3, d.waveCount());
        assertEquals(12, d.wavePoints(0));
        assertEquals(24 + 6, d.wavePoints(2), "the leader's points join its wave's");
        assertEquals(Set.of(RaidRole.FIGHTER, RaidRole.RANGED, RaidRole.CLIMBER, RaidRole.BREACHER), d.roles());
        assertFalse(d.landers());
        Muster.Kind ravager = d.muster().orElseThrow().roster().get(3);
        assertEquals(new Muster.Kind("minecraft:ravager", RaidRole.BREACHER, 5, 2), ravager);
        assertThrows(IllegalStateException.class, () -> d.wave(0), "a muster's waves are bought at the town");
    }

    @Test
    void aBoughtWaveCarriesItsKindsCostsAsPoints() {
        InvasionDefinition d = warband();
        List<Front> lipless = Collections.nCopies(Approach.SIDES, new Front(3, true, false, 0, 0));
        List<Muster.Pick> picks = Muster.compose(Muster.budget(18, 1, 0), d.muster().orElseThrow().roster(), 0, Set.of(),
                lipless, new Random(7));
        InvasionDefinition.Wave w = InvasionDefinition.Wave.of(picks);
        assertTrue(w.points() <= 18 && w.points() >= 17, "the budget is spent: " + w);
        assertTrue(w.groups().stream().anyMatch(g -> g.role() == RaidRole.CLIMBER && g.points() == 2),
                "a lipless stone wall draws climbers: " + w);
        assertTrue(w.groups().stream().noneMatch(g -> g.role() == RaidRole.BREACHER), "the ravager joins at act 2");
    }

    @Test
    void refusesWavesAndAMusterTogetherAndBrokenMusters() {
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", json(
                "{\"waves\": [{\"groups\": [{\"entity\": \"x\"}]}], \"muster\": {\"budget\": [4], \"roster\": [{\"entity\": \"x\"}]}}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", json("{}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"muster\": {\"budget\": [], \"roster\": [{\"entity\": \"x\"}]}}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"muster\": {\"budget\": [4]}}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"muster\": {\"budget\": [4], \"roster\": [{\"entity\": \"x\", \"role\": \"wizard\"}]}}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"muster\": {\"budget\": [4], \"roster\": [{\"entity\": \"x\"}]}, \"climb\": {\"last\": 6}}")),
                "a climb repeats a file's last wave; a muster has none");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"muster\": {\"budget\": [4], \"roster\": [{\"entity\": \"x\", \"role\": \"erupter\"}]}}")),
                "erupters need an eruption, in a roster as in a wave");
    }

    @Test
    void theHeraldNamesTheSpecialistsInPlainWords() {
        assertEquals("", InvasionPlan.roleWords(List.of(RaidRole.FIGHTER)));
        assertEquals("climbers", InvasionPlan.roleWords(List.of(RaidRole.FIGHTER, RaidRole.CLIMBER)));
        assertEquals("archers, climbers and sappers",
                InvasionPlan.roleWords(List.of(RaidRole.SAPPER, RaidRole.FIGHTER, RaidRole.CLIMBER, RaidRole.RANGED)));
        for (RaidRole r : RaidRole.values()) {
            if (r != RaidRole.FIGHTER) assertFalse(InvasionPlan.roleWords(List.of(r)).isBlank(), r.id());
        }
    }

    @Test
    void withTheEdgeUnreadTheWavesTurnAsTheyAlwaysHave() {
        double first = 1.0;
        int last = 0;
        for (int w = 0; w < 8; w++) {
            int side = Approach.side(w, last, List.of(), Map.of(RaidRole.FIGHTER, 4));
            double turned = Approach.angle(first, side) % (Math.PI * 2);
            assertEquals(InvasionPlan.side(w, first), turned, 1e-9, "wave " + w);
            last = side;
        }
    }

    @Test
    void aBellRungAsALureTurnsTheNextWaveOnce() {
        // #1912: a town centred at the origin, the herald's side to the east; a bell rung on the north side.
        InvasionData.Active a = new InvasionData.Active(java.util.UUID.randomUUID(), "exile_legends:grey_warband",
                java.util.UUID.randomUUID(), "minecraft:overworld", 0, 64, 0, 0, 0.0);
        List<Front> fronts = Collections.nCopies(Approach.SIDES, Front.OPEN);
        InvasionDefinition.Wave fighters = new InvasionDefinition.Wave(List.of(
                new InvasionDefinition.Group("minecraft:vindicator", 4, 2, RaidRole.FIGHTER)));
        assertEquals(0, InvasionMuster.side(a, 0, fronts, fighters), "the first wave comes on the herald's side");
        InvasionMuster.lure(a, new net.minecraft.core.BlockPos(0, 64, -30));
        assertEquals(6, a.lure, "north is three quarters round from east");
        assertEquals(6, InvasionMuster.side(a, 1, fronts, fighters), "the lured wave comes on the bell's side");
        assertEquals(-1, a.lure, "the lure is spent");
        assertFalse(InvasionMuster.side(a, 2, fronts, fighters) == 6, "the wave after turns on as before");
    }
}
