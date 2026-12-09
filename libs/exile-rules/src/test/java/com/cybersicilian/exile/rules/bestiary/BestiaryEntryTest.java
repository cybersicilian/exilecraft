package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Kind;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class BestiaryEntryTest {
    static final String RING = """
            {
              "entity": "exile_frontier:tolling_ring",
              "kind": "boss",
              "act": 1,
              "level": 10,
              "habitat": ["minecraft:overworld"],
              "drops": "exile_frontier:entities/tolling_ring",
              "weaknesses": ["ranged", "lightning"],
              "resistances": ["fire"],
              "lore": "exile_frontier.bestiary.tolling_ring.lore",
              "behaviour": "exile_frontier.bestiary.tolling_ring.behaviour",
              "stages": [
                {"at": 1, "reveals": ["name", "sketch"]},
                {"at": 2, "reveals": ["habitat", "level", "health"]},
                {"at": 3, "reveals": ["drops"]},
                {"at": 5, "reveals": ["weaknesses", "resistances", "behaviour"]},
                {"at": 8, "reveals": ["lore"]}
              ]
            }
            """;

    @Test
    void parsesAFullEntryWithNoProblems() {
        BestiaryEntry e = BestiaryEntry.parse(RING);
        assertEquals("exile_frontier:tolling_ring", e.entity());
        assertEquals(Kind.BOSS, e.kind());
        assertEquals(1, e.act());
        assertEquals(10, e.level());
        assertEquals(List.of("ranged", "lightning"), e.weaknesses());
        assertEquals(5, e.stages().size());
        assertEquals(List.of(), e.problems());
    }

    @Test
    void aCritterFillsLikeACreature() {
        BestiaryEntry e = BestiaryEntry.parse("{\"entity\": \"tide:carp\", \"kind\": \"critter\", \"habitat\": [\"#minecraft:is_river\"]}");
        assertEquals(Kind.CRITTER, e.kind());
        assertEquals(List.of(), e.problems());
        assertEquals(BestiaryEntry.defaultStages(Kind.CREATURE), BestiaryEntry.defaultStages(Kind.CRITTER));
    }

    @Test
    void stagesFillWithStudies() {
        BestiaryEntry e = BestiaryEntry.parse(RING);
        assertEquals(EnumSet.noneOf(Field.class), e.revealed(0, 0, false));
        assertEquals(EnumSet.of(Field.NAME, Field.SKETCH), e.revealed(1, 0, false));
        assertEquals(EnumSet.of(Field.NAME, Field.SKETCH, Field.HABITAT, Field.TAXON, Field.SIZE, Field.LEVEL, Field.HEALTH,
                        Field.POSES, Field.TRAITS, Field.DROPS),
                e.revealed(3, 0, false));
        assertEquals(EnumSet.allOf(Field.class), e.revealed(8, 0, false));
        assertEquals(4, e.stageReached(5, 0, false));
    }

    @Test
    void explorationSpeedsTheFillAndNinetyNineFillsInOne() {
        BestiaryEntry e = BestiaryEntry.parse(RING);
        // +50% at Exploration 99: four studies count as six, past the "at 5" stage but short of 8.
        assertEquals(4, e.stageReached(4, 0.5, false));
        assertEquals(5, e.stageReached(6, 0.5, false));
        assertEquals(EnumSet.allOf(Field.class), e.revealed(1, 0, true));
        assertEquals(EnumSet.noneOf(Field.class), e.revealed(0, 0, true));
    }

    @Test
    void defaultsFillInWhatAFileLeavesOut() {
        BestiaryEntry e = BestiaryEntry.parse("""
                {"entity": "exile_frontier:tolling_bell", "act": 1, "habitat": "minecraft:overworld",
                 "lore": "x.lore"}
                """);
        assertEquals(Kind.MONSTER, e.kind());
        assertEquals(100, e.level());
        assertEquals(List.of("minecraft:overworld"), e.habitat());
        // Default monster stages at 1, 5, 10, 20, 30, trimmed to what the entry carries: no drops, so ten studies show
        // the further sketches and the traits only; no weaknesses or habits, so twenty show its prey and hunters only.
        assertEquals(List.of(1, 5, 10, 20, 30), e.stages().stream().map(BestiaryEntry.Stage::at).toList());
        assertEquals(EnumSet.of(Field.POSES, Field.TRAITS), e.stages().get(2).reveals());
        assertEquals(EnumSet.of(Field.ECOLOGY), e.stages().get(3).reveals());
        assertEquals(EnumSet.of(Field.LORE), e.stages().get(4).reveals());
        assertEquals(List.of(), e.problems());
        assertEquals(List.of(1, 2, 3, 5, 8), BestiaryEntry.defaultStages(Kind.BOSS).stream().map(BestiaryEntry.Stage::at).toList());
    }

    @Test
    void reportsBadStagesAndMissingData() {
        BestiaryEntry e = BestiaryEntry.parse("""
                {"entity": "bad", "kind": "boss", "act": 13, "level": 0,
                 "lore": "x.lore",
                 "stages": [
                   {"at": 2, "reveals": ["name", "drops"]},
                   {"at": 2, "reveals": ["name"]}
                 ]}
                """);
        List<String> problems = e.problems();
        assertTrue(problems.contains("entity must be namespace:path, not 'bad'"), problems.toString());
        assertTrue(problems.contains("act 13 is outside 0 to 12"));
        assertTrue(problems.contains("level 0 is outside 1 to 999"));
        assertTrue(problems.contains("no habitat"));
        assertTrue(problems.contains("stage at 2 does not come after 2"));
        assertTrue(problems.contains("name is revealed twice"));
        assertTrue(problems.contains("drops is revealed but the entry has none"));
        assertTrue(problems.contains("lore is never revealed"));
    }

    @Test
    void rejectsTheWrongShape() {
        assertThrows(IllegalArgumentException.class, () -> BestiaryEntry.parse("[]"));
        assertThrows(IllegalArgumentException.class, () -> BestiaryEntry.parse("{\"entity\": 3}"));
        assertThrows(IllegalArgumentException.class, () -> BestiaryEntry.parse("{\"kind\": \"god\"}"));
        assertThrows(IllegalArgumentException.class,
                () -> BestiaryEntry.parse("{\"stages\": [{\"at\": 1, \"reveals\": [\"smell\"]}]}"));
    }

    @Test
    void firstsKeyNamesTheStage() {
        assertEquals("bestiary:exile_frontier:tolling_ring:2", BestiaryEntry.firstKey("exile_frontier:tolling_ring", 2));
    }
}
