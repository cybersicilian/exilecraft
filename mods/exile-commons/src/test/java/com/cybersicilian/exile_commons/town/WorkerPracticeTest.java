package com.cybersicilian.exile_commons.town;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkerPracticeTest {
    @Test void practiceFollowsAWorkerAcrossAssignmentsAndGrantsStayExact() {
        var town = new Settlement(new UUID(0, 1), "Birchwood", 0);
        var id = new UUID(0, 7);
        assertTrue(town.crew.admit(town, id, 30, 0));
        var p = town.person(id).orElseThrow();
        assertNull(p.profession);
        var best = p.skills.experienced();
        var next = p.skills.promising();
        var before = Map.copyOf(p.skillXp);
        p.practice(next, 5);
        p.profession = "builder";
        p.practice(best, 5);
        p.addXp(best, 10);
        p.profession = "miner";
        p.practice("custom_craft", 5);
        p.practice("custom_craft", -7);
        assertEquals(before.get(next) + 15, p.skillXp.get(next));
        assertEquals(before.get(best) + 20, p.skillXp.get(best));
        assertEquals(5L, p.skillXp.get("custom_craft"));
        assertEquals(before.get(p.skills.familiar()), p.skillXp.get(p.skills.familiar()));
    }

    @Test void theHighestSkillCanBeOnTheLastPageAndPinnedIntoAJob() {
        var town = new Settlement(new UUID(0, 4), "Riverford", 0);
        for (int i = 1; i <= 101; i++) {
            var p = new Townsperson(new UUID(1, i), null);
            p.addXp("farming", Profession.xpForLevel(Math.min(i, 80)));
            town.people.add(p);
        }
        var child = town.bear(new UUID(1, 102), 40);
        child.addXp("farming", Profession.xpForLevel(99));
        var best = town.people.get(100);
        best.addXp("farming", Profession.xpForLevel(96));
        best.addXp("custom_craft", 27);
        var jobs = Profession.defaults();
        var top = Workforce.compare(town, jobs, "farmer", 0, 0, 0, 6, 48);
        assertEquals(101, top.population());
        assertEquals("farming", top.skills().getFirst());
        assertEquals(48, top.people().size());
        assertEquals(best, top.people().getFirst());
        assertFalse(top.people().contains(child));
        var last = Workforce.compare(town, jobs, "farmer", 0, 0, Integer.MAX_VALUE, 6, 48);
        assertEquals(5, last.people().size());
        assertEquals(2, last.page());
        var all = new java.util.HashSet<String>();
        for (int i = 0; i < top.groups(); i++)
            all.addAll(Workforce.compare(town, jobs, "farmer", i, Integer.MAX_VALUE, -1, 6, 48).skills());
        assertTrue(all.contains("custom_craft"));
        assertFalse(Workforce.pin(town, jobs, child.id, "", "farmer"));
        assertFalse(Workforce.pin(town, jobs, new UUID(9,9), "", "farmer"));
        assertFalse(Workforce.pin(town, jobs, best.id, "", "missing"));
        assertTrue(Workforce.pin(town, jobs, best.id, "", "farmer"));
        assertFalse(Workforce.pin(town, jobs, best.id, "", "farmer"));
        town.restaff(jobs);
        assertNull(best.profession);
        town.rooms.put(com.cybersicilian.exile_commons.room.RoomType.FARMHOUSE, 1);
        town.restaff(jobs);
        assertEquals("farmer", best.profession);
        assertTrue(Workforce.pin(town, jobs, best.id, "farmer", ""));
        assertFalse(Workforce.pin(town, jobs, best.id, "farmer", ""));
    }

    @Test void anOpenPostChoosesTheTrainedCandidateButDefersToAPin() {
        var town = new Settlement(new UUID(0, 42), "Clearwater", 0);
        var beginner = new Townsperson(new UUID(3, 1), null);
        var elder = new Townsperson(new UUID(3, 2), null);
        elder.addXp("farming", Profession.xpForLevel(20));
        town.people.add(beginner);
        town.people.add(elder);
        town.rooms.put(com.cybersicilian.exile_commons.room.RoomType.FARMHOUSE, 1);
        town.jobs.posts("farmer", 1);
        var jobs = Profession.defaults();
        town.restaff(jobs);
        assertEquals("farmer", elder.profession);
        assertNull(beginner.profession);
        elder.profession = null;
        assertTrue(Workforce.pin(town, jobs, beginner.id, "", "farmer"));
        town.restaff(jobs);
        assertEquals("farmer", beginner.profession);
        assertNull(elder.profession);
    }
}
