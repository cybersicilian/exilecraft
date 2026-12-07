package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.district.PasturePlan.Act;
import com.cybersicilian.exile.rules.district.PasturePlan.Head;
import com.cybersicilian.exile.rules.district.PasturePlan.Task;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PasturePlanTest {
    private static Head sheep(int id) {
        return new Head(id, "minecraft:sheep", true, true, false, true, false);
    }

    private static long count(List<Task> tasks, Act act) {
        return tasks.stream().filter(t -> t.act() == act).count();
    }

    @Test
    void fourSheepInRoomForSixBreedTwoPairsAndAreShorn() {
        List<Head> flock = List.of(sheep(1), sheep(2), sheep(3), sheep(4));
        List<Task> plan = PasturePlan.plan(flock, PasturePlan.capacity(49));
        assertEquals(6, PasturePlan.capacity(49));
        assertEquals(4, count(plan, Act.BREED));
        assertEquals(4, count(plan, Act.SHEAR));
        assertEquals(0, count(plan, Act.FEED));
        assertEquals(0, count(plan, Act.CULL));
    }

    @Test
    void aFullPastureIsFedForItsProduceAndNotBred() {
        List<Head> flock = new ArrayList<>();
        for (int i = 0; i < 6; i++) flock.add(sheep(i));
        List<Task> plan = PasturePlan.plan(flock, 6);
        assertEquals(0, count(plan, Act.BREED));
        assertEquals(6, count(plan, Act.FEED));
    }

    @Test
    void headsPastTheCountAreCulledAdultsFirst() {
        List<Head> herd = new ArrayList<>();
        herd.add(new Head(1, "minecraft:cow", false, false, true, false, false));
        for (int i = 2; i <= 4; i++) herd.add(new Head(i, "minecraft:cow", true, false, true, false, true));
        List<Task> plan = PasturePlan.plan(herd, 2);
        assertEquals(List.of(new Task(2, Act.CULL), new Task(3, Act.CULL)), plan.subList(0, 2));
        assertTrue(plan.contains(new Task(4, Act.MILK)));
        assertTrue(!plan.contains(new Task(2, Act.MILK)));
    }

    @Test
    void anUnfedCowIsNotMilked() {
        Head cow = new Head(1, "minecraft:cow", true, false, false, false, true);
        assertEquals(List.of(new Task(1, Act.FEED)), PasturePlan.plan(List.of(cow), 2));
    }
}
