package com.cybersicilian.exile_commons;

import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StationPayTest {
    private final Settlement town = new Settlement(UUID.randomUUID(), "Foundry", 0);
    private final Townsperson hand = new Townsperson(UUID.randomUUID(), null);
    private final UUID boss = UUID.randomUUID();

    private void hire(long pos, UUID employer, long day) {
        town.hire(hand, pos, "minecraft:overworld", employer, day);
    }

    private boolean collect(long day) {
        if (hand.employment.account.paidOn(day)) return false;
        hand.employment.account = hand.employment.account.settle(day, true).account();
        return true;
    }

    @Test void repeatingAnOrderAndMovingBetweenJobsKeepThePaidShift() {
        hire(12, boss, 10);
        assertTrue(collect(10));
        hire(12, boss, 10);
        assertFalse(collect(10));
        hire(53, boss, 10);
        assertEquals(53, hand.employment.station);
        assertFalse(collect(10));
        assertTrue(collect(11));
    }

    @Test void newCharacterDoesNotPayTwiceForTodaysWorker() {
        hire(12, boss, 10);
        assertTrue(collect(10));
        UUID next = UUID.randomUUID();
        hire(34, next, 10);
        assertEquals(next, hand.employment.employer);
        assertFalse(collect(10));
        assertTrue(collect(11));
    }

    @Test void aReleaseCannotSellTheSameShiftAgain() {
        hire(12, boss, 10);
        assertTrue(collect(10));
        town.release(hand);
        town.release(hand);
        assertFalse(hand.employed());
        hire(12, boss, 10);
        assertFalse(collect(10));
        town.release(hand);
        hire(3, boss, 20);
        assertTrue(collect(20));
    }

    @Test void movingAnUnpaidWorkerPreservesTheDeadlineAndLatePayment() {
        hire(1, boss, 10);
        hand.employment.account = hand.employment.account.settle(10, false).account();
        hire(2, boss, 11);
        hand.employment.account = hand.employment.account.settle(11, false).account();
        hire(3, boss, 11);
        assertEquals(2, hand.employment.account.unpaidStreak());
        assertFalse(hand.employment.account.settle(11, false).newMiss());
        assertEquals(Wages.Outcome.QUIT, hand.employment.account.settle(12, false).outcome());
        assertTrue(collect(11));
        assertEquals(0, hand.employment.account.unpaidStreak());
    }

    @Test void anotherWorkerEarnsTheirOwnWageAndAnUnpaidReleaseGivesNoCredit() {
        hire(12, boss, 0);
        town.release(hand);
        hire(12, boss, 0);
        assertTrue(collect(0));
        Townsperson other = new Townsperson(UUID.randomUUID(), null);
        town.hire(other, 12, "minecraft:overworld", boss, 0);
        assertFalse(other.employment.account.paidOn(0));
    }
}
