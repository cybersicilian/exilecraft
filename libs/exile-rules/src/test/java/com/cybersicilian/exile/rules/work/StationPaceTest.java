package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile.rules.Skill;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StationPaceTest {
    @Test
    void levelOneWorksAtTheBaseTime() {
        assertEquals(40, StationPace.strokeTicks(40, 1));
        assertEquals(StationPace.DEFAULT_STROKE_TICKS, StationPace.strokeTicks(0, 1), "no base time means one second");
    }

    @Test
    void aMasterWorksAboutThreeTimesAsFast() {
        assertEquals(2.96, StationPace.levelFactor(99), 1e-9);
        assertEquals(10, StationPace.strokeTicks(30, 99));
        assertEquals(StationPace.levelFactor(99), StationPace.levelFactor(500), "levels cap at 99");
    }

    @Test
    void aStrokeNeverTakesLessThanATick() {
        assertEquals(1, StationPace.strokeTicks(1, 99));
    }

    @Test
    void onlyTheStationsOwnSkillCounts() {
        assertEquals(40, StationPace.level(Optional.of(Skill.SMITHING), Optional.of(Skill.SMITHING), 40));
        assertEquals(1, StationPace.level(Optional.of(Skill.SMITHING), Optional.of(Skill.FARMING), 40), "a farmer at a grindstone");
        assertEquals(1, StationPace.level(Optional.empty(), Optional.of(Skill.SMITHING), 40), "a station that trains nothing");
        assertEquals(1, StationPace.level(Optional.empty(), Optional.empty(), 40));
    }
}
