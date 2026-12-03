package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The law above a town: heat reaching its courts, warrants, stars, the dungeon and the hunters (docs/crime/realm.md). */
class RealmLawTest {
    @Test
    void heatReachesEachCourtByHalves() {
        assertEquals(4, RealmLaw.reach(8, 1));
        assertEquals(2, RealmLaw.reach(8, 2));
        assertEquals(1, RealmLaw.reach(8, 3));
        assertEquals(0, RealmLaw.reach(8, 4), "nothing past the crown");
        assertEquals(0, RealmLaw.reach(1, 1), "a petty crime stays in its town");
        assertEquals(0, RealmLaw.reach(-3, 1));
        assertEquals(0, RealmLaw.reach(8, 0));
    }

    @Test
    void aStrictTownsMurderMakesYouWantedAcrossTheBarony() {
        int town = Heat.of(Crime.of(CrimeKind.MURDER, new java.util.UUID(0, 1), null, 0), Charter.of(Charter.Temper.STRICT));
        assertTrue(RealmLaw.reach(town, 1) >= Heat.WANTED, "the barony's warrant: " + RealmLaw.reach(town, 1));
        assertEquals(Heat.Band.WANTED, Heat.band(RealmLaw.effective(0, List.of(RealmLaw.reach(town, 1)))),
                "a town of the barony you never touched stops you");
    }

    @Test
    void theWatchActsOnTheHotterOfTownAndWarrant() {
        assertEquals(6, RealmLaw.effective(6, List.of(2, 1)));
        assertEquals(9, RealmLaw.effective(1, List.of(9, 3)));
        assertEquals(0, RealmLaw.effective(-1, List.of()));
        assertEquals(9, RealmLaw.warrant(List.of(9, 3)));
        assertEquals(0, RealmLaw.warrant(List.of()));
    }

    @Test
    void starsCountTheBandAndWhetherACourtWantsYou() {
        assertEquals(0, RealmLaw.stars(0, List.of()));
        assertEquals(1, RealmLaw.stars(2, List.of(1)));
        assertEquals(2, RealmLaw.stars(5, List.of(2)));
        assertEquals(3, RealmLaw.stars(0, List.of(Heat.WANTED)));
        assertEquals(4, RealmLaw.stars(Heat.OUTLAW, List.of(Heat.WANTED)));
        assertEquals(5, RealmLaw.stars(0, List.of(Heat.OUTLAW)));
        for (int h = 0; h < 50; h++) assertTrue(RealmLaw.stars(h, List.of(h / 2)) <= RealmLaw.MAX_STARS);
    }

    @Test
    void outlawsAndLongSentencesGoToTheDungeon() {
        assertTrue(RealmLaw.toDungeon(Heat.Band.OUTLAW, 10));
        assertTrue(RealmLaw.toDungeon(Heat.Band.WANTED, RealmLaw.DUNGEON_SECONDS));
        assertFalse(RealmLaw.toDungeon(Heat.Band.WANTED, RealmLaw.DUNGEON_SECONDS - 1));
        assertEquals(RealmLaw.DUNGEON_LEAST, RealmLaw.dungeonSeconds(40));
        assertEquals(360, RealmLaw.dungeonSeconds(240));
        assertEquals(RealmLaw.DUNGEON_MOST, RealmLaw.dungeonSeconds(100_000));
    }

    @Test
    void huntersRideOnlyForAnOutlawOutsideTown() {
        assertFalse(RealmLaw.hunted(Heat.OUTLAW - 1, false));
        assertFalse(RealmLaw.hunted(Heat.OUTLAW, true), "inside a town the watch has them");
        assertTrue(RealmLaw.hunted(Heat.OUTLAW, false));
        assertEquals(0, RealmLaw.hunters(Heat.OUTLAW - 1));
        assertEquals(1, RealmLaw.hunters(Heat.OUTLAW));
        assertEquals(2, RealmLaw.hunters(Heat.OUTLAW + RealmLaw.HEAT_PER_HUNTER));
        assertEquals(RealmLaw.MOST_HUNTERS, RealmLaw.hunters(500));
    }

    @Test
    void bandsComeSoonerAsTheWarrantGrows() {
        assertEquals(RealmLaw.HUNT_GAP_MOST, RealmLaw.huntGap(Heat.OUTLAW));
        assertEquals(RealmLaw.HUNT_GAP_LEAST, RealmLaw.huntGap(Heat.OUTLAW * 2));
        assertEquals(RealmLaw.HUNT_GAP_LEAST, RealmLaw.huntGap(1_000));
        assertTrue(RealmLaw.huntGap(Heat.OUTLAW + 5) < RealmLaw.HUNT_GAP_MOST);
    }
}
