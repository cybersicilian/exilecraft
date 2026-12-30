package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.names.TownVoice.Temperament;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile_commons.town.WorkerDay.Break;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorkerDayTest {
    private final Townsperson lea = new Townsperson(new UUID(1, 1), null);
    private final Townsperson bri = new Townsperson(new UUID(2, 2), null);

    @Test void needsAndTemperamentChangeTheDecision() {
        lea.needs.community = 35;
        assertEquals(Break.COMPANY, WorkerDay.choose(lea.needs, 20, false, Temperament.WARM));
        assertEquals(Break.NONE, WorkerDay.choose(lea.needs, 20, false, Temperament.DRY));
        // Holding sociability constant isolates fatigue. At 35 even the earnest worker seeks company.
        lea.needs.community = 60;
        assertEquals(Break.REST, WorkerDay.choose(lea.needs, 81, false, Temperament.CAUTIOUS));
        assertEquals(Break.NONE, WorkerDay.choose(lea.needs, 81, false, Temperament.EARNEST));
        lea.needs.food = 25;
        assertEquals(Break.BITE, WorkerDay.choose(lea.needs, 100, false, Temperament.EARNEST));
    }

    @Test void aVisitIsMutualAndRecognisedAfterReload() {
        lea.needs.community = 0;
        bri.needs.food = 10;
        assertFalse(WorkerDay.finish(lea, 9, Break.COMPANY, null));
        assertFalse(WorkerDay.finish(lea, 9, Break.COMPANY, lea));
        assertEquals(0, lea.needs.community);
        assertTrue(WorkerDay.finish(lea, 9, Break.COMPANY, bri));
        assertEquals(12, lea.needs.community);
        assertEquals(62, bri.needs.community);
        assertEquals(lea.id, bri.routine.friend());
        assertEquals(Break.BITE, WorkerDay.choice(bri, 9));
        var back = SettlementData.loadPerson(SettlementData.savePerson(lea));
        assertEquals(bri.id, back.routine.friend());
        assertFalse(WorkerDay.finish(back, 9, Break.COMPANY, bri));
        assertTrue(WorkerDay.finish(back, 10, Break.COMPANY, bri));
        assertEquals(30, back.needs.community);
        assertEquals(80, bri.needs.community);
    }

    @Test void aRivalNeverCountsAsACompanionAndATrustedFaceComesFirst() {
        lea.needs.community = 0;
        var ties = new WorkerContacts(java.util.Map.of(bri.id, WorkerContacts.Tie.RIVAL, lea.id,
                WorkerContacts.Tie.FRIEND), "", "", false);
        assertEquals(-1, ties.preference(bri.id, bri.id));
        assertTrue(ties.preference(lea.id, null) > ties.preference(new UUID(3, 3), new UUID(3, 3)));
        assertFalse(WorkerDay.finish(lea, 4, Break.COMPANY, bri, ties.tie(bri.id), ""));
        assertFalse(lea.routine.visited(4));
        assertEquals(0, lea.needs.community);
        assertNull(bri.routine.friend());
    }

    @Test void anApprenticeUsesOneTipForRealWorkOnlyAndItSurvivesAReload() {
        lea.profession = bri.profession = "miner";
        bri.skillXp.put("mining", com.cybersicilian.exile.rules.XpCurve.xpForLevel(30));
        lea.needs.community = 10;
        assertTrue(WorkerDay.finish(lea, 5, Break.COMPANY, bri, WorkerContacts.Tie.APPRENTICE, "mining"));
        assertEquals("mining", lea.routine.lesson(5));
        assertEquals("", bri.routine.lesson(5));
        assertFalse(lea.skillXp.containsKey("mining"));
        var back = SettlementData.loadPerson(SettlementData.savePerson(lea));
        back.addXp("mining", 7);
        WorkerDay.practice(back, 5, "logging", 6);
        WorkerDay.practice(back, 5, "mining", 0);
        assertEquals("mining", back.routine.lesson(5));
        assertEquals(7L, back.skillXp.get("mining"));
        WorkerDay.practice(back, 5, "mining", 8);
        long expected = 7L + 8 * back.skills.learning("mining") + 4;
        assertEquals(expected, back.skillXp.get("mining"));
        assertEquals("", back.routine.lesson(5));
        var again = SettlementData.loadPerson(SettlementData.savePerson(back));
        WorkerDay.practice(again, 5, "mining", 2);
        assertEquals(expected + 2 * back.skills.learning("mining"), again.skillXp.get("mining"));
    }

    @Test void aMentorCanAlsoVisitButCannotTeachAnUnrelatedTradeOrBankLessons() {
        lea.profession = bri.profession = "farmer";
        lea.skillXp.put("farming", com.cybersicilian.exile.rules.XpCurve.xpForLevel(25));
        lea.needs.community = 0;
        assertTrue(WorkerDay.finish(lea, 7, Break.COMPANY, bri, WorkerContacts.Tie.MENTOR, "farming"));
        assertEquals("farming", bri.routine.lesson(7));
        assertEquals("", bri.routine.lesson(8));
        WorkerDay.practice(bri, 8, "farming", 2);
        assertEquals(2L * bri.skills.learning("farming"), bri.skillXp.get("farming"));
        bri.profession = "builder";
        assertTrue(WorkerDay.finish(lea, 8, Break.COMPANY, bri, WorkerContacts.Tie.MENTOR, "farming"));
        assertEquals("", bri.routine.lesson(8));
    }

    @Test void workAndRestArePersonalAndBounded() {
        lea.routine.exert(5, -200);
        assertEquals(0, lea.routine.effort(5));
        for (int i = 0; i < 30; i++) lea.routine.exert(5, 8);
        var back = SettlementData.loadPerson(SettlementData.savePerson(lea));
        assertEquals(100, back.routine.effort(5));
        assertEquals(Break.REST, WorkerDay.choice(back, 5));
        assertEquals(Break.NONE, WorkerDay.choice(bri, 5));
        assertFalse(WorkerDay.finish(back, 5, Break.BITE, null));
        assertTrue(WorkerDay.finish(back, 5, Break.REST, null));
        assertEquals(0, back.routine.effort(5));
        assertFalse(back.routine.rested(6));
        assertEquals(0, back.routine.effort(6));
    }

    @Test void rankAnActivityBeforePagingAndKeepExistingAssignments() {
        var town = new Settlement(new UUID(5, 5), "Bridge", 0);
        town.people.add(lea);
        town.people.add(bri);
        lea.skillXp.put("mining", com.cybersicilian.exile.rules.XpCurve.xpForLevel(31));
        bri.skillXp.put("logging", com.cybersicilian.exile.rules.XpCurve.xpForLevel(45));
        var logging = java.util.Optional.of(WorkPlan.Work.FELL);
        var mining = java.util.Optional.of(WorkPlan.Work.DIG);
        assertEquals(bri, Workforce.compare(town, java.util.Map.of(), "builder", 0, 0, 0, 6, 1, logging).people().getFirst());
        assertEquals(lea, Workforce.compare(town, java.util.Map.of(), "builder", 0, 0, 1, 6, 1, logging).people().getFirst());
        assertEquals(lea, Workforce.compare(town, java.util.Map.of(), "builder", 0, 0, 0, 6, 1, mining).people().getFirst());
        assertEquals(lea, town.people.getFirst());
        assertTrue(town.jobs.pin(bri.id).isEmpty());
    }

    @Test void newOrdersTargetOneExistingCellAndRespectObligations() {
        var town = new Settlement(new UUID(5, 5), "Bridge", 0);
        town.people.add(lea);
        assertFalse(Workforce.priority(town, bri.id, "dig", 2, 0));
        assertFalse(Workforce.priority(town, lea.id, "missing", 2, 1));
        assertFalse(Workforce.priority(town, lea.id, "dig", 2, 4));
        assertTrue(Workforce.priority(town, lea.id, "dig", 2, 0));
        assertFalse(Workforce.priority(town, lea.id, "dig", 2, 1));
        assertTrue(Workforce.priority(town, lea.id, "farm", 2, 1));
        assertFalse(lea.workPlan.allows(WorkPlan.Work.DIG));
        lea.founder = true;
        assertFalse(Workforce.priority(town, lea.id, "dig", 0, 1));
        assertFalse(lea.workPlan.allows(WorkPlan.Work.DIG));
    }
}
