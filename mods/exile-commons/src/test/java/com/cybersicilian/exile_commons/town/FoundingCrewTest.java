package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.room.RoomType;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FoundingCrewTest {
    private final Settlement town = new Settlement(UUID.randomUUID(), "Whitecliff", 0);
    private final FoundingCrew crew = town.crew;
    private static UUID id(int n) { return new UUID(91, n); }

    @Test void onePioneerOnlyAndTheStandingOrderSurvivesASave() {
        assertTrue(crew.emptyCamp(town));
        assertFalse(crew.pioneer(town, id(1), 1));
        assertTrue(crew.pioneer(town, id(1), 0));
        assertTrue(crew.active() && crew.directed() && crew.homestead());
        assertTrue(crew.scouting());
        assertFalse(crew.scout(town, false, 0));
        assertTrue(crew.scout(town, false, crew.revision()));
        var first = town.person(id(1)).orElseThrow();
        assertTrue(first.spawnPending);
        assertNull(first.bed);
        assertFalse(first.housed);
        assertEquals(3, crew.places(town));
        assertEquals(1, town.jobs.posts("builder"));
        assertFalse(crew.pioneer(town, id(2), crew.revision()));
        assertFalse(crew.recruit(town, false, 0));
        assertTrue(crew.recruit(town, false, crew.revision()));
        assertEquals(0, crew.places(town));
        assertTrue(crew.active());
        var fresh = new Settlement(UUID.randomUUID(), "Fresh", 0);
        TownJobs.loadCrew(TownJobs.saveCrew(crew), fresh.crew);
        assertTrue(fresh.crew.homestead());
        assertFalse(fresh.crew.scouting());
        assertTrue(fresh.crew.scout(fresh, true, fresh.crew.revision()));
        assertFalse(fresh.crew.pioneer(fresh, id(1), fresh.crew.revision()));
        assertEquals(0, fresh.crew.places(fresh));
        assertTrue(fresh.crew.recruit(fresh, true, fresh.crew.revision()));
        assertEquals(3, fresh.crew.places(fresh));
        assertTrue(fresh.crew.setActive(false, fresh.crew.revision()));
        assertEquals(0, fresh.crew.places(fresh));
    }

    @Test void aBlankCharterRequestsFourTradesWithoutAwardingAny() {
        assertFalse(crew.pioneer(town, id(1), 7));
        assertTrue(town.jobs.isEmpty());
        assertTrue(crew.pioneer(town, id(1), 0));
        assertEquals(java.util.Map.of("builder", 1, "miner", 1, "woodcutter", 1, "farmer", 1), town.jobs.posts());
        assertNull(town.people.getFirst().profession);
        town.jobs.posts("miner", 0);
        town.jobs.posts("builder", 0);
        assertTrue(crew.admit(town, id(2), 236, crew.revision()));
        assertEquals(java.util.Map.of("woodcutter", 1, "farmer", 1), town.jobs.posts());
        assertTrue(town.people.stream().allMatch(p -> p.profession == null));
    }

    @Test void openingATownKeepsExistingOrdersAndClosures() {
        town.jobs.close("woodcutter", true);
        town.jobs.posts("farmer", 2);
        assertTrue(crew.pioneer(town, id(1), 0));
        assertTrue(town.jobs.closed("woodcutter"));
        assertEquals(java.util.Map.of("farmer", 2), town.jobs.posts());
    }

    @Test void aPaidCrewCanNeverBecomeAFreePioneerOrder() {
        invite(1);
        town.people.clear();
        assertFalse(crew.pioneer(town, id(2), crew.revision()));
        assertFalse(crew.recruit(town, true, crew.revision()));
        assertFalse(crew.scout(town, true, crew.revision()));
        assertEquals(0, crew.places(town));
    }

    private void invite(int n) {
        assertTrue(crew.admit(town, id(n), n, crew.revision()));
    }

    @Test void aMigratingHouseholdCannotTakeAFoundersFirstIndoorBed() {
        invite(1);
        invite(2);
        assertEquals(0, crew.vacancies(town, 1));
        assertEquals(0, crew.vacancies(town, 2));
        assertEquals(1, crew.vacancies(town, 3));
        town.people.getFirst().housed = true;
        assertTrue(crew.setActive(false, crew.revision()));
        assertEquals(0, crew.vacancies(town, 1));
        town.people.removeLast();
        assertEquals(1, crew.vacancies(town, 1));
    }

    @Test void aPromisedShiftStaysOutOfTheHiringRoundUntilReleased() {
        invite(1);
        var p = town.people.getFirst();
        p.housed = true;
        p.spawnPending = false;
        assertTrue(Workforce.committed(town, p));
        p.profession = "builder";
        assertTrue(Workforce.committed(town, p));
        p.profession = null;
        assertTrue(crew.setActive(false, crew.revision()));
        assertFalse(Workforce.committed(town, p));
        town.jobs.pin(p.id, "farmer");
        assertTrue(Workforce.committed(town, p));
        town.jobs.pin(p.id, "");
        assertFalse(Workforce.committed(town, p));
    }

    @Test void noHouseNoJobNoTreasuryIsStillAStart() {
        assertTrue(town.rooms.isEmpty());
        assertFalse(crew.active());
        invite(1);
        var p = town.people.getFirst();
        assertTrue(crew.active());
        assertTrue(p.spawnPending);
        assertFalse(p.housed);
        assertFalse(p.keepsRole());
        assertFalse(p.isChild(town.day));
        assertNull(p.profession);
        assertEquals(1L, p.bed);
        assertEquals(0, p.purse);
        assertEquals(0, town.freeBedrooms);
        assertEquals(0, town.freeBeds);
        assertEquals(1, town.jobs.posts("builder"));
    }

    @Test void simultaneousOffersDeathReloadAndDistantKeepersCannotMintExtraHands() {
        for (int i = 10; i < 18; i++) {
            var keeper = new Townsperson(id(i), "innkeeper");
            keeper.post = (long) i;
            town.people.add(keeper);
        }
        assertEquals(4, crew.remaining(town));
        invite(1);
        assertFalse(crew.admit(town, id(2), 2, 0));
        assertFalse(crew.admit(town, id(2), 1, 1));
        assertFalse(crew.admit(town, id(1), 2, 1));
        assertEquals(1, crew.revision());
        for (int i = 2; i <= 4; i++) invite(i);
        town.people.removeIf(p -> p.post == null);
        assertFalse(crew.admit(town, id(5), 5, crew.revision()));
        Settlement restored = new Settlement(town.id, "Whitecliff", 0);
        TownJobs.loadCrew(TownJobs.saveCrew(crew), restored.crew);
        assertEquals(crew.arrivals(), restored.crew.arrivals());
        assertEquals(crew.revision(), restored.crew.revision());
        assertEquals(0, restored.crew.remaining(restored));
        assertFalse(restored.crew.admit(restored, id(5), 5, restored.crew.revision()));
    }

    @Test void aHouseholdAlreadyLivingHereTakesALocalPlace() {
        town.people.add(new Townsperson(id(9), null));
        for (int i = 1; i <= 3; i++) invite(i);
        assertFalse(crew.admit(town, id(4), 4, crew.revision()));
    }

    @Test void recallAndDelegationAreIndependentAndOldSavesRetainAutomaticGrowth() {
        TownJobs.loadCrew(new CompoundTag(), crew);
        assertFalse(crew.directed());
        assertFalse(crew.active());
        assertTrue(crew.direct(true, 0));
        invite(1);
        assertTrue(crew.holds(id(1)));
        assertFalse(crew.setActive(false, 1));
        assertTrue(crew.setActive(false, 2));
        assertTrue(crew.directed());
        assertFalse(crew.holds(id(1)));
        var restored = new FoundingCrew();
        TownJobs.loadCrew(TownJobs.saveCrew(crew), restored);
        assertTrue(restored.directed());
        assertFalse(restored.active());
        assertEquals(3, restored.revision());
        assertTrue(restored.setActive(true, 3));
        assertTrue(restored.holds(id(1)));
        assertTrue(restored.direct(false, 4));
        assertTrue(restored.holds(id(1)));
    }

    @Test void aKeeperAtAnOutpostIsNotAReserveBuilder() {
        var keeper = new Townsperson(id(11), null);
        keeper.post = 882L;
        town.people.add(keeper);
        town.rooms.put(RoomType.WORKSHOP, 1);
        town.jobs.posts("builder", 2);
        invite(1);
        town.restaff(Profession.defaults());
        assertNull(keeper.profession);
        assertEquals("builder", town.person(id(1)).orElseThrow().profession);
    }

    @Test void standingPostsConsumeRealSeatsOnlyAfterTheWorkshopSurvey() {
        invite(1);
        invite(2);
        invite(3);
        town.people.forEach(p -> p.spawnPending = false);
        town.jobs.posts("miner", 2);
        town.restaff(Profession.defaults());
        assertTrue(town.people.stream().noneMatch(p -> p.profession != null));
        town.rooms.put(RoomType.WORKSHOP, 1);
        town.restaff(Profession.defaults());
        assertEquals(1, town.people.stream().filter(p -> "builder".equals(p.profession)).count());
        assertEquals(1, town.people.stream().filter(p -> "miner".equals(p.profession)).count());
        assertEquals(1, town.people.stream().filter(p -> p.profession == null).count());
        town.rooms.put(RoomType.WORKSHOP, 2);
        town.restaff(Profession.defaults());
        assertEquals(2, town.people.stream().filter(p -> "miner".equals(p.profession)).count());
    }

    @Test void automaticWatchYieldsOnlyWhenTheCrewHasNoSpareHands() {
        for (int i = 1; i <= 4; i++) invite(i);
        town.jobs.posts("miner", 1);
        town.jobs.posts("smith", 1);
        town.keepWatch();
        assertEquals(1, town.watchTarget());
        assertEquals(1, town.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count());
        town.jobs.posts("farmer", 1);
        town.keepWatch();
        town.lamps = 24;
        town.keepLamps();
        assertEquals(4, crew.reserved(town).size());
        assertTrue(town.people.stream().noneMatch(p -> Duties.is(p.profession)));
        town.rooms.put(RoomType.WORKSHOP, 2);
        town.rooms.put(RoomType.FARMHOUSE, 1);
        town.restaff(Profession.defaults());
        town.keepWatch();
        assertEquals(4, town.people.stream().filter(p -> p.profession != null && !Duties.is(p.profession)).count());
        town.jobs.posts("miner", 0);
        town.keepWatch();
        assertTrue(town.people.stream().anyMatch(p -> Duties.GUARD.equals(p.profession)));
        town.jobs.posts("miner", 1);
        town.restaff(Profession.defaults());
        assertTrue(town.people.stream().anyMatch(p -> "miner".equals(p.profession)));
        crew.setActive(false, crew.revision());
        town.keepWatch();
        assertTrue(town.people.stream().anyMatch(p -> Duties.GUARD.equals(p.profession)));
    }

    @Test void aPinAndAnExistingWorkerCountOnlyOnce() {
        for (int i = 1; i <= 4; i++) invite(i);
        var other = new Townsperson(id(8), null);
        other.profession = "miner";
        town.people.add(other);
        town.jobs.posts("miner", 1);
        town.jobs.pin(id(2), "builder");
        assertEquals(java.util.Set.of(id(2)), crew.reserved(town));
        town.keepWatch();
        assertNotEquals(Duties.GUARD, town.person(id(2)).orElseThrow().profession);
        assertEquals(1, town.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count());
    }

    @Test void aClosureAClearedVacancyAndAnExistingTargetOutrankInvitationDefaults() {
        town.jobs.close("builder", true);
        invite(1);
        assertTrue(town.jobs.closed("builder"));
        assertEquals(0, town.jobs.posts("builder"));
        town.jobs.close("builder", false);
        invite(2);
        assertEquals(0, town.jobs.posts("builder"));
        town.jobs.posts("builder", 3);
        invite(3);
        assertEquals(3, town.jobs.posts("builder"));
        town.jobs.posts("builder", 0);
        invite(4);
        assertEquals(0, town.jobs.posts("builder"));
    }
}
