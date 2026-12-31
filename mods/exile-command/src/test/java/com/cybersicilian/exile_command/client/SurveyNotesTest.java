package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.SurveyNotes.Side.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SurveyNotesTest {
    @Test void aTurnShowsTheSameSurfaceRelativeToThePlayer() {
        var n=new SurveyNotes();
        assertTrue(n.scan(20));
        n.timber("Birch Log", 1,2,-9);
        n.rock(9,2,1);
        assertEquals(AHEAD,n.read(20,1,2,1,180).wood().side());
        assertEquals(RIGHT,n.read(20,1,2,1,180).stone().side());
        assertEquals(LEFT,n.read(20,1,2,1,0).stone().side());
        assertEquals(BEHIND,n.read(20,1,2,1,0).wood().side());
        assertEquals(AHEAD,n.read(20,1,2,1,-90).stone().side());
        assertEquals(HERE,n.read(20,9,2,1,-90).stone().side());
        assertEquals("Birch Log",n.read(20,1,2,1,90).wood().name());
    }

    @Test void leavingTheClearingCannotRestoreAnObsoleteObservation() {
        var n=new SurveyNotes();
        assertTrue(n.scan(7));
        n.rock(0,1,0);
        assertFalse(n.scan(10));
        assertTrue(n.scan(11));
        assertNotNull(n.read(207,24,1,0,0).stone());
        assertEquals(SurveyNotes.View.EMPTY,n.read(208,1,1,0,0));
        n.rock(0,1,0);
        assertEquals(SurveyNotes.View.EMPTY,n.read(12,0,26,0,0));
        assertEquals(SurveyNotes.View.EMPTY,n.read(13,0,1,0,0));
        n.timber("Oak",1,1,1);
        assertTrue(n.scan(0));
        assertEquals(SurveyNotes.View.EMPTY,n.read(1,0,1,0,0));
        n.rock(2,2,2);
        n.clear();
        assertEquals(SurveyNotes.View.EMPTY,n.read(2,0,1,0,0));
    }

    @Test void onlyDryClearSpotsShowThePlacementBinding() {
        for (boolean dry : new boolean[]{false,true}) for (boolean clear : new boolean[]{false,true})
            assertEquals(dry && clear,new CharterSite.Aim("Stone",clear,dry,"Use").ready());
    }
}
