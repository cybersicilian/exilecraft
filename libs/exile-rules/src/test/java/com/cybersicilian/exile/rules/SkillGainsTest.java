package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SkillGainsTest {
    @Test void fasterActionsAreRatesAndNeverFinishEarly() {
        assertEquals(130, SkillGains.faster(130, FlatBonus.at(.3, 1)));
        assertEquals(100, SkillGains.faster(130, FlatBonus.at(.3, 99)));
        assertEquals(101, SkillGains.faster(131, .3));
        assertEquals(1, SkillGains.faster(1, 100));
        assertEquals(0, SkillGains.faster(0, 1));
        int previous = 1000;
        for (int level = 1; level <= 99; level++) {
            int now = SkillGains.faster(1000, FlatBonus.at(.3, level));
            assertTrue(now > 0 && now <= previous);
            previous = now;
        }
    }

    @Test void smallLotsPayTheConfiguredShareOnAverage() {
        int tips = 0, slabs = 0, dust = 0;
        for (int i = 0; i < 1000; i++) {
            double roll = (i + .5) / 1000;
            tips += SkillGains.whole(.3, roll);
            slabs += SkillGains.whole(2 * .3, roll);
            dust += SkillGains.whole(7 * .3, roll);
        }
        assertEquals(300, tips);
        assertEquals(600, slabs);
        assertEquals(2100, dust);
        assertEquals(0, SkillGains.whole(0, 0));
        assertEquals(2, SkillGains.whole(2, 0));
    }

    @Test void capsDoNotRemoveExistingValueOrBypassMasterwork() {
        assertEquals(21, SkillGains.raised(16, 16 * .3, 256));
        assertEquals(256, SkillGains.raised(255, 80, 256));
        assertEquals(81, SkillGains.raised(80, 24, 81));
        assertEquals(80, SkillGains.raised(80, 24, 20));
        assertEquals(3, SkillGains.raised(2, 2, 3));
        assertEquals(4, SkillGains.raised(4, 2, 3));
        assertEquals(25, SkillGains.raised(25, 0, 100));
    }

    @Test void wageDiscountRespectsTheLastCoin() {
        assertEquals(20, SkillGains.wage(20, 0));
        assertEquals(16, SkillGains.wage(20, .2));
        assertEquals(1, SkillGains.wage(20, 1.2));
        assertEquals(0, SkillGains.wage(0, .2));
    }

    @Test void inspirationCarriesAcrossBarsAndExtendsJustOneSong() {
        double meter = 0;
        for (int bar = 1; bar <= 4; bar++) {
            var song = SkillGains.phrase(meter, .3, 100, .5);
            assertEquals(bar == 4, song.refrain());
            assertEquals(bar == 4 ? 300 : 150, song.ticks());
            meter = song.remaining();
        }
        assertEquals(.2, meter, 1e-9);
        assertEquals(150, SkillGains.phrase(meter, .3, 100, .5).ticks());
        assertEquals(100, SkillGains.phrase(0, 0, 100, 0).ticks());
        assertEquals(200, SkillGains.phrase(4, 0, 100, 0).ticks());
    }
}
