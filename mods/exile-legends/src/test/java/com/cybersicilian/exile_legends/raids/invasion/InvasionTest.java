package com.cybersicilian.exile_legends.raids.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class InvasionTest {
    private static final String MUSTER = """
            {"name": "The Hollowed Muster", "unlock": "boss/tolling_ring", "chance": 0.2, "cooldown_days": 8,
             "waves": [
               {"groups": [{"entity": "minecraft:pillager", "count": 4},
                           {"entity": "minecraft:vindicator", "count": 2, "points": 2, "role": "breacher"}]},
               {"groups": [{"entity": "minecraft:ravager", "points": 5}]}
             ]}""";

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    @Test
    void parsesWavesPointsAndFlag() {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:hollowed_muster", json(MUSTER));
        assertEquals(2, d.waves().size());
        assertEquals(8, d.waves().get(0).points());
        assertEquals(13, d.points());
        assertEquals(RaidRole.BREACHER, d.waves().get(0).groups().get(1).role());
        assertEquals("invasion/hollowed_muster", d.victoryFlag());
        assertEquals("boss/tolling_ring", d.unlock());
    }

    /** The shipped muster brings Iron's Artifice's Illificer as its gunner from the second wave (#494). */
    @Test
    void theShippedMusterBringsGunners() throws java.io.IOException {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:hollowed_muster", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/hollowed_muster.json"))));
        assertTrue(d.waves().get(0).groups().stream().noneMatch(g -> g.entity().equals("irons_artifice:illificer")));
        assertTrue(d.waves().get(1).groups().stream().anyMatch(g -> g.entity().equals("irons_artifice:illificer")));
        assertTrue(d.waves().get(3).groups().stream().anyMatch(g -> g.entity().equals("irons_artifice:illificer")
                && g.count() == 2 && g.role() == RaidRole.FIGHTER));
    }

    @Test
    void refusesBrokenFiles() {
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", json("{\"waves\": []}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"chance\": 2, \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"waves\": [{\"groups\": [{\"count\": 3}]}]}")));
    }

    @Test
    void beginsTheNightAfterTheHerald() {
        assertFalse(InvasionPlan.begins(4, 4, true), "not the night it was heralded");
        assertFalse(InvasionPlan.begins(4, 5, false), "not by day");
        assertTrue(InvasionPlan.begins(4, 5, true));
    }

    @Test
    void wavesComeWhenTheFieldBreaksOrTimeRunsOut() {
        assertEquals(InvasionPlan.Step.NEXT_WAVE, InvasionPlan.step(0, 3, 0, 0, 0, 0, 0, 0, 5, 5));
        assertEquals(InvasionPlan.Step.NONE, InvasionPlan.step(1, 3, 8, 10, 100, 8, 2, 10, 5, 5));
        assertEquals(InvasionPlan.Step.NEXT_WAVE, InvasionPlan.step(1, 3, 3, 10, 100, 3, 7, 10, 5, 5));
        assertEquals(InvasionPlan.Step.NEXT_WAVE, InvasionPlan.step(1, 3, 9, 10, InvasionPlan.WAVE_TICKS, 9, 1, 10, 5, 5));
    }

    @Test
    void endsInVictoryDefeatOrFading() {
        assertEquals(InvasionPlan.Step.WON, InvasionPlan.step(3, 3, 0, 10, 50, 0, 25, 30, 5, 5));
        assertEquals(InvasionPlan.Step.FADED, InvasionPlan.step(3, 3, 0, 10, 50, 0, 5, 30, 5, 5));
        assertEquals(InvasionPlan.Step.FADED, InvasionPlan.step(3, 3, 0, 0, 50, 0, 0, 0, 5, 5), "nothing ever came");
        assertEquals(InvasionPlan.Step.NONE, InvasionPlan.step(3, 3, 2, 10, 50, 2, 25, 30, 6, 5), "fights on by day");
        assertEquals(InvasionPlan.Step.LOST, InvasionPlan.step(3, 3, 2, 10, 50, 2, 25, 30, 7, 5), "second dawn");
        assertEquals(InvasionPlan.Step.LOST, InvasionPlan.step(1, 3, 9, 10, 50, 9, 1, 10, 7, 5), "even mid-waves");
    }

    @Test
    void scalesWithPlayersAndComesFromNewSides() {
        assertEquals(4, InvasionPlan.count(4, 1));
        assertEquals(6, InvasionPlan.count(4, 2));
        assertEquals(12, InvasionPlan.count(4, 20), "capped");
        double first = 1.0;
        for (int w = 1; w < 4; w++) {
            double gap = Math.abs(InvasionPlan.side(w, first) - InvasionPlan.side(w - 1, first));
            gap = Math.min(gap, Math.PI * 2 - gap);
            assertTrue(gap > Math.PI / 2, "consecutive waves come from different sides");
        }
        assertEquals("east", InvasionPlan.compass(0));
        assertEquals("north", InvasionPlan.compass(Math.PI * 1.5));
    }

    @Test
    void breachersBreakWoodButNotStone() {
        assertTrue(InvasionPlan.breakable(2.0F, 3.0F), "planks and doors");
        assertTrue(InvasionPlan.breakable(0.3F, 0.3F), "glass");
        assertFalse(InvasionPlan.breakable(1.5F, 6.0F), "stone");
        assertFalse(InvasionPlan.breakable(-1F, 3_600_000F), "bedrock");
    }

    /** Smog Night is the biters' (#1146): after the Wither, over the pollution line, on the polluter. */
    @Test
    void smogNightBringsTheBitersToThePolluter() throws java.io.IOException {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:smog_night", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/smog_night.json"))));
        assertEquals(java.util.List.of("minetorio"), d.requires());
        assertEquals("killed/minecraft:wither", d.unlock());
        assertEquals(com.cybersicilian.exile_legends.raids.RaidTarget.POLLUTER, d.target());
        assertTrue(d.minPollution() > 0);
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream()).allMatch(g -> g.entity().startsWith("minetorio:")
                && !g.entity().contains("worm") && !g.entity().contains("flyer")));
        InvasionDefinition muster = InvasionDefinition.parse("exile_legends:hollowed_muster", json(MUSTER));
        assertEquals(com.cybersicilian.exile_legends.raids.RaidTarget.CENTRE, muster.target(), "the centre by default");
        assertEquals(0, muster.minPollution());
    }

    /** The Drowned Muster (#1240): the Deep Ones, from the sea at seaside towns on a new moon, after the Foundry Keeper. */
    @Test
    void theDrownedMusterComesFromTheSeaOnANewMoon() throws java.io.IOException {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:drowned_muster", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/drowned_muster.json"))));
        assertEquals("The Drowned Muster", d.name(), "the herald names it");
        assertEquals(java.util.List.of("alexscaves"), d.requires());
        assertEquals("boss/foundry_keeper", d.unlock(), "Act 4");
        assertEquals(InvasionDefinition.When.NEW_MOON, d.when());
        assertEquals(java.util.List.of("#minecraft:is_ocean", "#minecraft:is_beach"), d.biomes(), "seaside towns only");
        assertTrue(d.fromWater());
        assertEquals(java.util.Optional.of(new InvasionDefinition.Drop("alexscaves:abyssmarine", 2)), d.drop());
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream()).allMatch(g -> g.entity().startsWith("alexscaves:deep_one")));
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream()).filter(g -> g.role() == RaidRole.BREACHER)
                .allMatch(g -> g.entity().equals("alexscaves:deep_one_knight")), "knights breach the water gate");
        InvasionDefinition muster = InvasionDefinition.parse("exile_legends:hollowed_muster", json(MUSTER));
        assertEquals(InvasionDefinition.When.NIGHT, muster.when(), "any night by default");
        assertEquals(java.util.List.of(), muster.biomes(), "any town by default");
        assertFalse(muster.fromWater());
        assertEquals(java.util.Optional.empty(), muster.drop());
    }

    /** The Undermining (Act 3) sends sappers who leave rumble sacs; the Gleaning (Act 4) thieves at new moon (#557). */
    @Test
    void theUnderminingDigsAndTheGleaningSteals() throws java.io.IOException {
        String dir = "src/main/resources/data/exile_legends/legends/invasions/";
        InvasionDefinition dig = InvasionDefinition.parse("exile_legends:undermining",
                json(java.nio.file.Files.readString(java.nio.file.Path.of(dir + "undermining.json"))));
        assertEquals("boss/mossback_engine", dig.unlock(), "Act 3");
        assertEquals(java.util.Optional.of(new InvasionDefinition.Drop("exile_core:rumble_sac", 1)), dig.drop());
        assertEquals(java.util.Set.of(RaidRole.SAPPER), dig.roles());
        assertEquals("invasion/undermining", dig.victoryFlag());
        InvasionDefinition glean = InvasionDefinition.parse("exile_legends:gleaning",
                json(java.nio.file.Files.readString(java.nio.file.Path.of(dir + "gleaning.json"))));
        assertEquals("boss/foundry_keeper", glean.unlock(), "Act 4");
        assertEquals(InvasionDefinition.When.NEW_MOON, glean.when());
        assertTrue(glean.roles().contains(RaidRole.THIEF));
        assertEquals(glean.waves().size() - 1, glean.leader().orElseThrow().wave(), "the elder leads the last wave");
    }

    /** A new-moon invasion is heralded only the night before the new moon (day % 8 == 4), so it comes on it. */
    @Test
    void aNewMoonInvasionIsHeraldedTheNightBefore() {
        for (long day = 0; day < 24; day++) {
            assertEquals(day % 8 == 3, InvasionPlan.heralds(InvasionDefinition.When.NEW_MOON, day), "day " + day);
            assertTrue(InvasionPlan.heralds(InvasionDefinition.When.NIGHT, day));
        }
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"when\": \"full_moon\", \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"drop\": {\"count\": 2}, \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")));
    }

    /**
     * The Wreckers (#1172): Aquamirae's drowned crews land along the shore of seaside towns on any night after the
     * Foundry Keeper. Every group is a lander, where the Drowned Muster's waves rise together on the water on a new moon.
     */
    @Test
    void theWreckersLandAlongTheShoreUnlikeTheMuster() throws java.io.IOException {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:wreckers", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/wreckers.json"))));
        assertEquals("The Wreckers", d.name());
        assertEquals(java.util.List.of("aquamirae"), d.requires());
        assertEquals("boss/foundry_keeper", d.unlock(), "Act 4");
        assertEquals(InvasionDefinition.When.NIGHT, d.when());
        assertEquals(java.util.List.of("#minecraft:is_ocean", "#minecraft:is_beach"), d.biomes(), "seaside towns only");
        assertTrue(d.fromWater(), "the herald points to the water");
        assertTrue(d.drop().isPresent(), "rule 4: one drop");
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream()).allMatch(g -> g.role() == RaidRole.LANDER));
        assertTrue(d.landers(), "its herald lights the shore where they land (#1295)");
        InvasionDefinition muster = InvasionDefinition.parse("exile_legends:drowned_muster", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/drowned_muster.json"))));
        assertTrue(muster.waves().stream().flatMap(w -> w.groups().stream()).noneMatch(g -> g.role() == RaidRole.LANDER),
                "the Muster rises at one spot on the water");
        assertEquals(InvasionDefinition.When.NEW_MOON, muster.when(), "and on another night");
        assertFalse(muster.landers(), "the Muster's herald is the horn and the smoke alone");
    }

    /** A bearing's landing is the first dry ground walking in from open water; a bearing that starts on land has none. */
    @Test
    void aLandingIsTheFirstDryGroundInFromTheSea() {
        assertEquals(30, InvasionPlan.shore(r -> r > 30, 48, 16), "sea from 31 out: the beach at 30");
        assertEquals(-1, InvasionPlan.shore(r -> false, 48, 16), "no sea that way");
        assertEquals(-1, InvasionPlan.shore(r -> true, 48, 16), "all sea to the inner ring: no shore");
        assertEquals(40, InvasionPlan.shore(r -> r > 40 || r < 20, 48, 16), "the first shore in, not a lagoon behind it");
    }

    /** A harbour boom on the water closes a bearing (#1295); one on the land past the shore doesn't. */
    @Test
    void aBoomOnTheWaterClosesTheLandingBehindIt() {
        assertEquals(-1, InvasionPlan.shore(r -> r > 30, r -> r == 40, 48, 16), "a boom across the water at 40");
        assertEquals(-1, InvasionPlan.shore(r -> r > 30, r -> r == 48, 48, 16), "a boom out at the muster ring");
        assertEquals(30, InvasionPlan.shore(r -> r > 30, r -> r == 20, 48, 16), "a chain on the land behind the beach");
        assertEquals(30, InvasionPlan.shore(r -> r > 30, r -> false, 48, 16), "no boom: the beach as before");
    }

    /** The Backlash's framework (#1172): {@code "target": "block"} names a machine; it cracks with blows and is lost with it. */
    @Test
    void aBlockTargetNamesItsMachine() {
        InvasionDefinition d = InvasionDefinition.parse("a:backlash", json("""
                {"target": "block", "block": {"id": "#exile_frontier:harmonizers", "health": 30},
                 "waves": [{"groups": [{"entity": "x"}]}]}"""));
        assertEquals(com.cybersicilian.exile_legends.raids.RaidTarget.BLOCK, d.target());
        assertEquals(java.util.Optional.of(new InvasionDefinition.TargetBlock("#exile_frontier:harmonizers", 30)), d.block());
        assertEquals(20, InvasionDefinition.parse("a:b", json("""
                {"target": "block", "block": {"id": "a:c"}, "waves": [{"groups": [{"entity": "x"}]}]}""")).block().orElseThrow().health(),
                "twenty blows by default");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"target\": \"block\", \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")), "a block target names its block");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"block\": {\"id\": \"a:c\"}, \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")), "and only a block target does");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"target\": \"block\", \"block\": {\"id\": \"a:c\", \"health\": 0}, \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")));
        assertEquals(java.util.Optional.empty(), InvasionDefinition.parse("a:b", json(MUSTER)).block());
        assertEquals(0, InvasionPlan.crack(0, 30));
        assertEquals(5, InvasionPlan.crack(15, 30));
        assertEquals(9, InvasionPlan.crack(29, 30), "the last crack before it breaks");
    }

    /**
     * The Long Toll (#1171): summoned by a toll after the Warden, never heralded; past the file's fifth wave the fifth
     * comes again with a step up to the fifteenth, and the deeper wave pays more.
     */
    @Test
    void theLongTollIsSummonedAndClimbs() throws java.io.IOException {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:long_toll", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/long_toll.json"))));
        assertEquals("The Long Toll", d.name());
        assertEquals("killed/minecraft:warden", d.unlock(), "Act 6");
        assertEquals(InvasionDefinition.When.SUMMONED, d.when());
        for (long day = 0; day < 16; day++) assertFalse(InvasionPlan.heralds(d.when(), day), "never by chance");
        InvasionDefinition.Summon s = d.summon().orElseThrow();
        assertTrue(s.sounds().contains("minecraft:block.bell.use"));
        assertEquals(4.5, s.volume());
        assertEquals(5, d.waves().size());
        assertEquals(15, d.waveCount());
        assertEquals(d.waves().get(4), d.wave(4), "the file's own waves as written");
        java.util.function.BiFunction<Integer, String, Integer> count = (w, e) -> d.wave(w).groups().stream()
                .filter(g -> g.entity().equals(e)).mapToInt(InvasionDefinition.Group::count).sum();
        assertEquals(5, count.apply(5, "minecraft:vindicator"), "wave 6: four vindicators, 15% up");
        assertEquals(1, count.apply(5, "minecraft:ravager"), "never fewer than the file's");
        assertEquals(10, count.apply(14, "minecraft:vindicator"), "wave 15: two and a half times the fifth");
        assertEquals(3, count.apply(14, "minecraft:ravager"));
        for (int w = 5; w < 15; w++) assertTrue(d.wavePoints(w) >= d.wavePoints(w - 1), "each wave past the file's is no smaller");
        assertTrue(d.wavePoints(14) > 2 * d.wavePoints(4));
        assertEquals(java.util.List.of(new InvasionDefinition.Drop("exile_commons:topaz_bead", 1)), d.dropsFor(0));
        assertEquals(2, d.dropsFor(5).size(), "four more silver from the sixth wave");
        assertEquals(3, d.dropsFor(14).size(), "and gold from the eleventh");
        assertTrue(d.dropsFor(10).contains(new InvasionDefinition.Drop("exile_commons:sapphire_bead", 1)));
        assertFalse(d.dropsFor(9).contains(new InvasionDefinition.Drop("exile_commons:sapphire_bead", 1)));
    }

    /** A toll is a sound level at a town (#1171): the loudest from each place in the last five seconds, added up. */
    @Test
    void aTollIsASoundLevelNotOneBell() {
        java.util.List<String> bells = java.util.List.of("minecraft:block.bell.use", "alloyed:bronze_bell");
        String bell = "minecraft:block.bell.use";
        java.util.List<InvasionPlan.Toll> one = java.util.List.of(new InvasionPlan.Toll(bell, 1, 2, 100),
                new InvasionPlan.Toll(bell, 1, 2, 110), new InvasionPlan.Toll(bell, 1, 2, 120));
        assertEquals(2, InvasionPlan.loudness(one, bells, 120), "one alarm bell rung thrice is still one bell");
        java.util.List<InvasionPlan.Toll> three = java.util.List.of(new InvasionPlan.Toll(bell, 1, 2, 100),
                new InvasionPlan.Toll(bell, 2, 2, 130), new InvasionPlan.Toll(bell, 3, 2, 150));
        assertEquals(6, InvasionPlan.loudness(three, bells, 150), "three village bells together");
        assertEquals(4, InvasionPlan.loudness(three, bells, 150 + InvasionPlan.TOLL_WINDOW - 40), "the first has died away");
        assertEquals(4.5, InvasionPlan.loudness(java.util.List.of(new InvasionPlan.Toll(bell, 9, 4.5, 0)), bells, 5),
                "Eternal Nether's netherite bell alone");
        assertEquals(0, InvasionPlan.loudness(java.util.List.of(new InvasionPlan.Toll("minecraft:entity.generic.explode", 9, 4, 0)),
                bells, 5), "only the sounds it names");
    }

    /** A summoned night's last wave (#1171): its last toll or dawn stops the climb at the wave on the field. */
    @Test
    void theLastTollEndsTheClimb() {
        assertEquals(15, InvasionPlan.lastWave(15, -1));
        assertEquals(7, InvasionPlan.lastWave(15, 7));
        assertEquals(15, InvasionPlan.lastWave(15, 20));
        int last = InvasionPlan.lastWave(15, 7);
        assertEquals(InvasionPlan.Step.NONE, InvasionPlan.step(7, last, 0, 10, 99999, 3, 40, 50, 1, 1), "the last wave's still on the field");
        assertEquals(InvasionPlan.Step.WON, InvasionPlan.step(7, last, 0, 10, 99999, 0, 50, 50, 1, 1), "and no eighth comes");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b",
                json("{\"when\": \"summoned\", \"waves\": [{\"groups\": [{\"entity\": \"x\"}]}]}")), "a summoned one names its toll");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", json("""
                {"summon": {"sounds": ["a:b"]}, "waves": [{"groups": [{"entity": "x"}]}]}""")), "a toll only for a summoned one");
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", json("""
                {"climb": {"last": 1}, "waves": [{"groups": [{"entity": "x"}]}, {"groups": [{"entity": "x"}]}]}""")),
                "a climb ends past the file's last");
        InvasionDefinition plain = InvasionDefinition.parse("a:b", json(MUSTER));
        assertEquals(plain.waves().size(), plain.waveCount(), "no climb: the file's waves");
        assertEquals(java.util.List.of(), plain.dropsFor(9));
    }

    /** Storm Night (#2702): Gale-riders, every one a flier, on a thunder night after the Gale Orrery, heralded any day. */
    @Test
    void stormNightBringsTheGaleRiders() throws java.io.IOException {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:storm_night", json(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/invasions/storm_night.json"))));
        assertEquals("boss/gale_orrery", d.unlock(), "Act 5");
        assertEquals(InvasionDefinition.When.THUNDER, d.when());
        assertTrue(InvasionPlan.heralds(d.when(), 3), "heralded like a night one");
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream())
                .allMatch(g -> g.entity().equals("exile_frontier:gale_rider") && g.role() == RaidRole.FLIER));
    }
}
