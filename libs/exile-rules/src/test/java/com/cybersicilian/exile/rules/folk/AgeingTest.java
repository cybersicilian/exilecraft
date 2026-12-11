package com.cybersicilian.exile.rules.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Ageing.Kin;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Townsfolk grow old on seen days, die of age within a year of old age, and the spared never do (#1898). */
class AgeingTest {
    @Test
    void stagesFollowSeenDays() {
        assertEquals(Ageing.Stage.CHILD, Ageing.stage(true, 500));
        assertEquals(Ageing.Stage.GROWN, Ageing.stage(false, Ageing.ELDER_AT - 1));
        assertEquals(Ageing.Stage.ELDER, Ageing.stage(false, Ageing.ELDER_AT));
        assertTrue(Ageing.turnsElder(Ageing.ELDER_AT));
        assertFalse(Ageing.turnsElder(Ageing.ELDER_AT + 1));
    }

    @Test
    void theYoungAndTheSparedNeverDieOfAge() {
        for (int age = 0; age < Ageing.ELDER_AT; age++) assertEquals(0, Ageing.deathChance(age, false));
        for (int age = 0; age < 1000; age++) assertEquals(0, Ageing.deathChance(age, true));
    }

    @Test
    void everyoneNotSparedDiesWithinTheYearAfter() {
        Random r = new Random(2027);
        int total = 0, died = 0;
        List<Integer> when = new ArrayList<>();
        for (int person = 0; person < 2000; person++) {
            total++;
            for (int age = Ageing.ELDER_AT; age <= Ageing.ELDER_AT + Ageing.LIFE_AFTER; age++) {
                if (Ageing.diesToday(age, false, r.nextDouble())) {
                    died++;
                    when.add(age - Ageing.ELDER_AT);
                    break;
                }
            }
        }
        assertEquals(total, died);
        when.sort(Integer::compare);
        int median = when.get(when.size() / 2);
        assertTrue(median > 60 && median < 140, "median days of old age " + median);
    }

    @Test
    void eldersWorkHalfAndMentorSooner() {
        assertEquals(1.0, Ageing.workFactor(10));
        assertEquals(Ageing.WORK_ELDER, Ageing.workFactor(Ageing.ELDER_AT));
        assertEquals(10, Ageing.mentorGap(10, 5));
        assertEquals(5, Ageing.mentorGap(10, Ageing.ELDER_AT));
    }

    @Test
    void newcomersArriveShortOfLateOldAge() {
        Random r = new Random(1);
        int elders = 0;
        for (int i = 0; i < 1000; i++) {
            int age = Ageing.arrivalAge(r);
            assertTrue(age >= 0 && age < Ageing.ARRIVE_UP_TO);
            if (Ageing.elder(age)) elders++;
        }
        assertTrue(elders < 200, "most arrive young: " + elders);
    }

    @Test
    void theEldestGrownChildInTownTakesUpTheTrade() {
        UUID a = new UUID(0, 1), b = new UUID(0, 2), c = new UUID(0, 3), d = new UUID(0, 4);
        List<Kin> kin = List.of(
                new Kin(a, 10, false, true, false),   // still a child
                new Kin(b, 20, true, false, false),   // moved away
                new Kin(c, 30, true, true, true),     // has a role of their own
                new Kin(d, 40, true, true, false));
        assertEquals(Optional.of(d), Ageing.heir(kin));
        assertEquals(Optional.empty(), Ageing.heir(kin.subList(0, 3)));
    }
}
