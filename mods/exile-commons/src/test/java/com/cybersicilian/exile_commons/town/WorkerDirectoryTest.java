package com.cybersicilian.exile_commons.town;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkerDirectoryTest {
    private final Settlement town = new Settlement(new UUID(0, 1), "Alderwick", 0);

    private Townsperson add(int i) {
        var p = new Townsperson(new UUID(1, i), null);
        town.people.add(p);
        return p;
    }

    private Workforce.Page page(int index, UUID focus, boolean free) {
        return Workforce.compare(town, Profession.defaults(), "farmer", 0, 0, index, 6, 48, Optional.empty(),
                p -> !free || Workforce.free(town, p, 0), Optional.ofNullable(focus));
    }

    @Test void ranksEveryFreeAdultBeforeMakingPagesAndCanRevealAnExactPerson() {
        for (int i = 1; i <= 102; i++) {
            var p = add(i);
            if (i <= 97) p.profession = "farmer";
            p.addXp("farming", Profession.xpForLevel(80 - i / 2));
        }
        var hand = town.people.get(98);
        assertEquals(2, page(0, hand.id, false).page());
        var result = page(2, hand.id, true);
        assertEquals(0, result.page());
        assertEquals(5, result.population());
        assertEquals("farming", result.skills().getFirst());
        assertTrue(result.people().contains(hand));
        assertEquals(102, page(0, null, false).population());
        assertEquals(1, page(1, new UUID(2, 137), false).page());
        town.jobs.pin(hand.id, "miner");
        assertFalse(page(0, hand.id, true).people().contains(hand));
        assertEquals("miner", town.jobs.pin(hand.id).orElseThrow());
        assertEquals(4, page(99, null, true).population());
    }

    @Test void aReservedSeatAndAStaffedSeatAreNotTwoDifferentVacancies() {
        var here=add(1);
        here.profession="farmer";
        town.jobs.pin(here.id,"farmer");
        town.jobs.pin(add(2).id,"farmer");
        town.bear(new UUID(1,3),20);
        var seats=Workforce.seats(town);
        assertEquals(1,seats.workers("farmer"));
        assertEquals(2,seats.reserved("farmer"));
        assertEquals(1,seats.jobless());
        assertEquals(0,seats.missing("farmer",2));
        assertEquals(1,seats.missing("farmer",3));
        assertEquals(2,seats.missing("builder",2));
    }

    @Test void dutiesChildrenReservationsAndArrivalsAreNotNewRecruits() {
        var lone = add(1);
        assertTrue(Workforce.free(town, lone, 0));
        add(2).profession = "farmer";
        add(3).post = 42L;
        add(4).spawnPending = true;
        town.jobs.pin(add(5).id, "farmer");
        town.bear(new UUID(1, 6), 20);
        add(8).stationPaidThrough = 0;
        town.people.add(new Townsperson(new UUID(1, 7), "merchant"));
        var before = page(0, null, false);
        assertEquals(java.util.List.of(lone), page(0, null, true).people());
        lone.profession = "miner";
        var empty = page(15, lone.id, true);
        assertEquals(0, empty.page());
        assertTrue(empty.people().isEmpty());
        assertEquals(before.skills(), empty.skills());
        assertEquals(7, before.population());
    }

    @Test void aFilteredOutResidentCanStillContributeAPracticedSkillToTheCatalog() {
        var assigned = add(1);
        assigned.addXp("river_sailing", 125);
        assigned.profession = "farmer";
        var available = add(2);
        var page = Workforce.compare(town, Profession.defaults(), "farmer", 0, 0, 0, 64, 48,
                Optional.empty(), p -> Workforce.free(town, p, 0), Optional.of(assigned.id));
        assertEquals(java.util.List.of(available), page.people());
        assertTrue(page.skills().contains("river_sailing"));
    }
}
