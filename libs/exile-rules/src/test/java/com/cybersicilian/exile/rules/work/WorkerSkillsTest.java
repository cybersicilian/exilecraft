package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.XpCurve;
import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkerSkillsTest {
    @Test void stableAcrossLoadsAndVariedAcrossAWorkforce() {
        var strengths = new HashSet<String>();
        for (int i = 0; i < 256; i++) {
            var id = new UUID(0, i);
            var skills = WorkerSkills.of(id);
            assertEquals(skills, WorkerSkills.of(UUID.fromString(id.toString())));
            var xp = new HashMap<String, Long>();
            skills.prepare(xp);
            assertEquals(3, xp.size());
            assertEquals(10, XpCurve.levelForXp(xp.get(skills.experienced())));
            assertEquals(6, XpCurve.levelForXp(xp.get(skills.promising())));
            assertEquals(4, XpCurve.levelForXp(xp.get(skills.familiar())));
            assertEquals(2, skills.learning(skills.experienced()));
            assertEquals(3, skills.learning(skills.promising()));
            assertEquals(1, skills.learning("custom_craft"));
            strengths.add(skills.experienced());
        }
        assertEquals(new HashSet<>(WorkerSkills.FIELD), strengths);
    }

    @Test void admissionDoesNotOverrideLessonsPastPracticeOrUnrelatedSkills() {
        var profile = new WorkerSkills("construction", "mining", "farming");
        var xp = new HashMap<String, Long>();
        xp.put("construction", 0L);
        xp.put("mining", 5000L);
        xp.put("custom_craft", 47L);
        profile.prepare(xp);
        xp.merge("farming", 27L, Long::sum);
        profile.prepare(xp);
        assertEquals(0L, xp.get("construction"));
        assertEquals(5000L, xp.get("mining"));
        assertEquals(47L, xp.get("custom_craft"));
        assertEquals(XpCurve.xpForLevel(4) + 27, xp.get("farming"));
    }

    @Test void experienceShortensTheSameJobAndOnlySpeedsLoadedTravelWithinBounds() {
        assertEquals(1.0, WorkerSkills.carryFactor(-1));
        assertEquals(1.30, WorkerSkills.carryFactor(500), 1e-8);
        for (int i = 2; i <= 99; i++) {
            assertTrue(WorkerSkills.carryFactor(i) > WorkerSkills.carryFactor(i - 1));
            assertTrue(StationPace.strokeTicks(12, i) <= StationPace.strokeTicks(12, i - 1));
        }
        assertTrue(StationPace.strokeTicks(12, 10) < StationPace.strokeTicks(12, 1));
        assertTrue(StationPace.strokeTicks(14, 10) < StationPace.strokeTicks(14, 1));
    }
}
