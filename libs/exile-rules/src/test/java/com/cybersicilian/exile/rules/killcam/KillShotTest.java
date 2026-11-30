package com.cybersicilian.exile.rules.killcam;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.killcam.KillShot.Blow;
import com.cybersicilian.exile.rules.killcam.KillShot.Feat;
import com.cybersicilian.exile.rules.killcam.KillShot.Streak;
import com.cybersicilian.exile.rules.killcam.KillShot.Verdict;
import java.util.List;
import org.junit.jupiter.api.Test;

class KillShotTest {
    private static Blow shot(double distance, boolean headshot) {
        return new Blow(false, true, distance, headshot, false, 20, 1, false);
    }

    @Test
    void anOrdinaryKillIsNothing() {
        Verdict v = KillShot.judge(new Blow(false, false, 2, false, false, 20, 1, false));
        assertEquals(0, v.score());
        assertNull(v.headline());
        assertFalse(v.isKillShot());
    }

    @Test
    void aBossAlwaysEarnsTheCam() {
        Verdict v = KillShot.judge(new Blow(true, false, 3, false, false, 300, 1, false));
        assertTrue(v.isKillShot());
        assertEquals(Feat.BOSS, v.headline());
    }

    @Test
    void sixtyBlocksIsALongShotFortyIsNot() {
        assertTrue(KillShot.judge(shot(60, false)).isKillShot());
        assertFalse(KillShot.judge(shot(40, false)).isKillShot());
        assertEquals(Feat.LONG_SHOT, KillShot.judge(shot(60, false)).headline());
    }

    @Test
    void aHeadshotMakesAMiddlingRangeShotCount() {
        Verdict v = KillShot.judge(shot(45, true));
        assertTrue(v.isKillShot());
        assertEquals(List.of(Feat.LONG_SHOT, Feat.HEADSHOT), v.feats());
        assertFalse(KillShot.judge(shot(20, true)).isKillShot(), "a 20-block headshot alone is not enough");
        assertFalse(KillShot.judge(shot(8, true)).feats().contains(Feat.HEADSHOT), "point blank is no headshot");
    }

    @Test
    void meleeNeverScoresRangeOrHeadshots() {
        Verdict v = KillShot.judge(new Blow(false, false, 70, true, false, 20, 1, false));
        assertEquals(0, v.score());
    }

    @Test
    void aSmashFromTheAirThatOneShotsABigMobCounts() {
        assertTrue(KillShot.judge(new Blow(false, false, 2, false, true, 100, 1, true)).isKillShot());
        assertFalse(KillShot.judge(new Blow(false, false, 2, false, true, 100, 1, false)).isKillShot(),
                "one blow on the ground is not enough");
        assertFalse(KillShot.judge(new Blow(false, false, 2, false, true, 20, 1, true)).isKillShot(),
                "one-shotting a small mob is no feat");
    }

    @Test
    void fiveInABreathCountsFourDoesNot() {
        assertTrue(KillShot.judge(new Blow(false, false, 2, false, false, 20, 5, false)).isKillShot());
        assertFalse(KillShot.judge(new Blow(false, false, 2, false, false, 20, 4, false)).isKillShot());
        assertEquals(Feat.MULTI_KILL, KillShot.judge(new Blow(false, false, 2, false, false, 20, 5, true)).headline());
    }

    @Test
    void theCamIsRareExceptForBosses() {
        Verdict shot = KillShot.judge(shot(70, false));
        Verdict boss = KillShot.judge(new Blow(true, false, 3, false, false, 300, 1, false));
        assertTrue(KillShot.due(shot, 100, -1, 3600), "the first one shows");
        assertFalse(KillShot.due(shot, 1000, 100, 3600), "the next waits for the cooldown");
        assertTrue(KillShot.due(shot, 3700, 100, 3600));
        assertTrue(KillShot.due(boss, 1000, 900, 3600), "a boss ignores it");
        assertFalse(KillShot.due(KillShot.judge(shot(10, false)), 99999, -1, 0), "and nothing that is not a kill shot");
    }

    @Test
    void aStreakIsKillsCloseTogether() {
        Streak s = new Streak();
        assertEquals(0, s.current(0));
        assertEquals(1, s.kill(0));
        assertEquals(2, s.kill(30));
        assertEquals(3, s.kill(70));
        assertEquals(3, s.current(100));
        assertEquals(1, s.kill(200), "a pause breaks it");
    }
}
