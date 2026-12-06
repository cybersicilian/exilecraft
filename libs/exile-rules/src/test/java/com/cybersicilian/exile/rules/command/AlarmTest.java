package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.command.Alarm.Cause;
import com.cybersicilian.exile.rules.command.Alarm.Duty;
import com.cybersicilian.exile.rules.command.Alarm.Hand;
import com.cybersicilian.exile.rules.command.Alarm.State;
import org.junit.jupiter.api.Test;

class AlarmTest {
    private static final State ANY = State.PEACE;

    @Test
    void theBellAndAWaveCallTheTownToArms() {
        for (State now : State.values()) {
            assertEquals(State.BATTLE, Alarm.next(now, Cause.BELL, ANY, false));
            assertEquals(State.BATTLE, Alarm.next(now, Cause.WAVE, ANY, true));
        }
    }

    @Test
    void aHeraldRaisesAnAlertButNeverLowersABattle() {
        assertEquals(State.ALERT, Alarm.next(State.PEACE, Cause.HERALD, ANY, true));
        assertEquals(State.BATTLE, Alarm.next(State.BATTLE, Cause.HERALD, ANY, true));
    }

    @Test
    void theCommanderHasTheLastWord() {
        assertEquals(State.PEACE, Alarm.next(State.BATTLE, Cause.PEG, State.PEACE, true));
        assertEquals(State.BATTLE, Alarm.next(State.PEACE, Cause.PEG, State.BATTLE, false));
    }

    @Test
    void dawnAndVictoryReturnToPeaceUnlessAHeraldStands() {
        assertEquals(State.PEACE, Alarm.next(State.BATTLE, Cause.OVER, ANY, true));
        assertEquals(State.PEACE, Alarm.next(State.ALERT, Cause.DAWN, ANY, false));
        assertEquals(State.ALERT, Alarm.next(State.BATTLE, Cause.DAWN, ANY, true), "the herald's day is spent on alert");
    }

    @Test
    void aCalmTownStandsDownOnlyFromBattle() {
        assertEquals(State.PEACE, Alarm.next(State.BATTLE, Cause.CALM, ANY, false));
        assertEquals(State.ALERT, Alarm.next(State.BATTLE, Cause.CALM, ANY, true));
        assertEquals(State.ALERT, Alarm.next(State.ALERT, Cause.CALM, ANY, false), "an alert waits for dawn or the peg");
    }

    @Test
    void eachRoleKeepsTheTable() {
        for (Hand h : Hand.values()) assertEquals(Duty.USUAL, Alarm.duty(h, State.PEACE), h + " in peace");
        assertEquals(Duty.NEAR_HOME, Alarm.duty(Hand.CIVILIAN, State.ALERT));
        assertEquals(Duty.SHELTER, Alarm.duty(Hand.CIVILIAN, State.BATTLE));
        assertEquals(Duty.USUAL, Alarm.duty(Hand.WORKER, State.ALERT));
        assertEquals(Duty.SHELTER, Alarm.duty(Hand.WORKER, State.BATTLE));
        assertEquals(Duty.PLANS_FIRST, Alarm.duty(Hand.MENDER, State.ALERT));
        assertEquals(Duty.SAFE_GAPS, Alarm.duty(Hand.MENDER, State.BATTLE));
        assertEquals(Duty.CRATES_FIRST, Alarm.duty(Hand.HAULER, State.ALERT));
        assertEquals(Duty.CRATES_ONLY, Alarm.duty(Hand.HAULER, State.BATTLE));
        assertEquals(Duty.WATCH, Alarm.duty(Hand.GUARD, State.ALERT));
        assertEquals(Duty.HOLD, Alarm.duty(Hand.GUARD, State.BATTLE));
        assertEquals(Duty.USUAL, Alarm.duty(Hand.MEDIC, State.BATTLE));
    }

    @Test
    void sheltererGoesToTheRallyOnlyUnderARoof() {
        assertTrue(Alarm.shelterAtRally(true, true));
        assertFalse(Alarm.shelterAtRally(true, false));
        assertFalse(Alarm.shelterAtRally(false, true));
    }
}
