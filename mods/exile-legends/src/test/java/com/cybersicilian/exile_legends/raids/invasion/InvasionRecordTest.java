package com.cybersicilian.exile_legends.raids.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.defence.Muster;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.DeathCause;
import com.cybersicilian.exile_legends.raids.Trick;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** An invasion's record at a town, its repeats, its standard-bearer's wave and its end flag (#1909). Plain Java. */
class InvasionRecordTest {
    @Test
    void aWinMakesTheRepeatAStepBiggerWithTheAnswerToHowItDied() {
        InvasionRecord r = new InvasionRecord();
        r.beaten(Map.of(DeathCause.FIRE, 9, DeathCause.MELEE, 3));
        assertEquals(1, r.steps);
        assertEquals(Trick.FIRE_WARD, r.trick, "burnt last time, it comes fire-warded");
        assertEquals(25, Muster.budget(20, 1, 1), "a second win's budget is 1.25 times");
        assertEquals(25, InvasionRecord.grown(20, r.steps));
    }

    @Test
    void repeatsGrowAtMostThreeSteps() {
        InvasionRecord r = new InvasionRecord();
        for (int i = 0; i < 6; i++) r.beaten(Map.of(DeathCause.PROJECTILE, 1));
        assertEquals(Muster.MAX_STEPS, r.steps);
        assertEquals(Trick.SHIELDS, r.trick);
        assertEquals(6, r.won);
    }

    @Test
    void aLossLeavesItAsItWas() {
        InvasionRecord r = new InvasionRecord();
        r.beaten(Map.of(DeathCause.MELEE, 4));
        r.sacked();
        assertEquals(1, r.steps);
        assertEquals(Trick.RANGED, r.trick);
        assertEquals(1, r.lost);
    }

    @Test
    void aFirstTimeComesAtItsOwnSize() {
        assertEquals(7, InvasionRecord.grown(7, 0));
        assertEquals(Trick.NONE, new InvasionRecord().trick);
    }

    @Test
    void tricksTurnFightersIntoTheirAnswer() {
        assertEquals(Optional.of(RaidRole.SHIELD), InvasionRecord.role(Trick.SHIELDS));
        assertEquals(Optional.of(RaidRole.CLIMBER), InvasionRecord.role(Trick.CLIMBERS));
        assertEquals(Optional.empty(), InvasionRecord.role(Trick.FIRE_WARD));
        List<RaidRole> six = InvasionRecord.roles(RaidRole.FIGHTER, 6, Trick.RANGED);
        assertEquals(2, six.stream().filter(x -> x == RaidRole.RANGED).count(), "a third of the fighters");
        assertEquals(List.of(RaidRole.BREACHER, RaidRole.BREACHER), InvasionRecord.roles(RaidRole.BREACHER, 2, Trick.RANGED));
    }

    @Test
    void theLastWaveCarriesTheStandard() {
        assertTrue(InvasionRecord.bearerWave(2, 3));
        assertFalse(InvasionRecord.bearerWave(1, 3));
    }

    @Test
    void anEndFlagParses() {
        InvasionDefinition d = InvasionDefinition.parse("exile_legends:test", JsonParser.parseString("""
                {"name": "T", "ends": "boss/hollow_star", "waves": [{"groups": [{"entity": "minecraft:pillager"}]}]}""")
                .getAsJsonObject());
        assertEquals("boss/hollow_star", d.ends());
        assertEquals("", InvasionDefinition.parse("exile_legends:t2", JsonParser.parseString("""
                {"waves": [{"groups": [{"entity": "minecraft:pillager"}]}]}""").getAsJsonObject()).ends());
    }
}
