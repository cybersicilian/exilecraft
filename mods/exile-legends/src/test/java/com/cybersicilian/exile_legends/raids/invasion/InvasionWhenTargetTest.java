package com.cybersicilian.exile_legends.raids.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_legends.raids.RaidForce;
import com.cybersicilian.exile_legends.raids.RaidTarget;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The later rosters' {@code when} and {@code target} (#2978): by day, first on a flag, and the stores, loudest, players. */
class InvasionWhenTargetTest {
    private static final String DIR = "src/main/resources/data/exile_legends/legends/invasions/";
    private static final String WAVES = "\"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]";

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    private static InvasionDefinition shipped(String path) throws java.io.IOException {
        return InvasionDefinition.parse("exile_legends:" + path, json(Files.readString(Path.of(DIR + path + ".json"))));
    }

    @Test
    void parsesTheNewWhensAndTargets() {
        for (String t : new String[]{"stores", "loudest", "players"}) {
            InvasionDefinition d = InvasionDefinition.parse("a:b", json("{\"target\": \"" + t + "\", " + WAVES + "}"));
            assertEquals(RaidTarget.parse(t), d.target());
            assertTrue(d.target().invasionOnly(), t + " is an invasion's");
        }
        InvasionDefinition day = InvasionDefinition.parse("a:b", json("{\"when\": \"day\", " + WAVES + "}"));
        assertEquals(InvasionDefinition.When.DAY, day.when());
        assertFalse(day.stopsAtDawn(), "a day one fights in daylight");
        InvasionDefinition first = InvasionDefinition.parse("a:b", json("{\"when\": \"first_on\", \"unlock\": \"reach/key\", " + WAVES + "}"));
        assertEquals(InvasionDefinition.When.FIRST_ON, first.when());
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"when\": \"first_on\", " + WAVES + "}")), "first_on names the flag that brings it");
        assertFalse(RaidTarget.CENTRE.invasionOnly());
        assertFalse(RaidTarget.POLLUTER.invasionOnly());
    }

    @Test
    void aDayInvasionBeginsInTheNextDaylight() {
        assertTrue(InvasionPlan.heralds(InvasionDefinition.When.DAY, 5), "heralded any night");
        assertTrue(InvasionPlan.heralds(InvasionDefinition.When.FIRST_ON, 5), "after its first, like a night one");
        assertFalse(InvasionPlan.begins(InvasionDefinition.When.DAY, 5, 5, false), "not the day it was heralded");
        assertFalse(InvasionPlan.begins(InvasionDefinition.When.DAY, 5, 6, true), "not at night");
        assertTrue(InvasionPlan.begins(InvasionDefinition.When.DAY, 5, 6, false));
        assertTrue(InvasionPlan.begins(InvasionDefinition.When.NIGHT, 5, 6, true));
        assertFalse(InvasionPlan.begins(InvasionDefinition.When.FIRST_ON, 5, 6, false), "a recurring first-on one comes at night");
    }

    @Test
    void aBandGoesOnlyForTheCentreOrThePolluter() {
        for (String t : new String[]{"block", "stores", "loudest", "players"}) {
            assertThrows(IllegalArgumentException.class, () -> RaidForce.parse("a:b", json("{\"target\": \"" + t + "\", "
                    + "\"leader\": \"x\", \"roles\": {\"fighter\": [{\"entity\": \"x\"}]}}")), t);
        }
    }

    @Test
    void theGleaningGoesForTheStoresAndStormNightForThePlayers() throws java.io.IOException {
        assertEquals(RaidTarget.STORES, shipped("gleaning").target());
        assertEquals(RaidTarget.PLAYERS, shipped("storm_night").target());
    }

    /** Act 8's Eclipse and Act 9's Engine Crews (#2287): both rosters load, with an unlock, waves and a leader. */
    @Test
    void theEclipseHuntsByDayAndTheEngineCrewsRaidAtAct9() throws java.io.IOException {
        InvasionDefinition eclipse = shipped("eclipse");
        assertEquals("killed/minecraft:ender_dragon", eclipse.unlock(), "after the Seal breaks");
        assertEquals(InvasionDefinition.When.DAY, eclipse.when());
        assertEquals(RaidTarget.PLAYERS, eclipse.target(), "a hunt, not a siege");
        assertEquals("starborn", eclipse.variant(), "every one of them Starborn");
        assertEquals(0.1, eclipse.chance(), 1e-9, "one day in ten");
        InvasionDefinition.Leader starfallen = eclipse.leader().orElseThrow();
        assertEquals(InvasionDefinition.Verb.CRATER, starfallen.verb());
        assertEquals(eclipse.waves().size() - 1, starfallen.wave());
        assertTrue(eclipse.waves().stream().flatMap(w -> w.groups().stream()).noneMatch(g -> g.entity().contains("zombie")
                || g.entity().contains("skeleton")), "nothing that burns by day");
        InvasionDefinition crews = shipped("engine_crews");
        assertEquals("boss/sapper_leviathan", crews.unlock(), "Act 9, once the first war engine falls");
        assertEquals(InvasionDefinition.When.NIGHT, crews.when());
        assertEquals("", crews.variant());
        assertTrue(crews.leader().isPresent());
        assertTrue(crews.roles().containsAll(java.util.Set.of(com.cybersicilian.exile.rules.defence.RaidRole.BREACHER,
                com.cybersicilian.exile.rules.defence.RaidRole.CLIMBER, com.cybersicilian.exile.rules.defence.RaidRole.FLIER)),
                "goad-hands breach, riggers climb, merlins fly");
        assertEquals("", InvasionDefinition.parse("a:b", json("{" + WAVES + "}")).variant(), "no variant by default");
    }
}
