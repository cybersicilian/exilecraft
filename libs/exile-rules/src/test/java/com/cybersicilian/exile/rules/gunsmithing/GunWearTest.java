package com.cybersicilian.exile.rules.gunsmithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import org.junit.jupiter.api.Test;

class GunWearTest {
    @Test
    void aBarrelHoldsItsDurabilityInShots() {
        assertEquals(250, GunWear.shots(250));
        assertEquals(GunWear.MIN_SHOTS, GunWear.shots(10));
    }

    @Test
    void anIngotMendsAQuarter() {
        assertEquals(63, GunWear.mendPerIngot(250));
        assertEquals(1, GunWear.mendPerIngot(1));
    }

    @Test
    void onlyARoughLockMisfiresAtItsRate() {
        assertTrue(GunWear.misfires(ForgeQuality.ROUGH, 0, 100, 0.1));
        assertFalse(GunWear.misfires(ForgeQuality.ROUGH, 0, 100, 0.2));
        assertFalse(GunWear.misfires(ForgeQuality.PLAIN, 0, 100, 0.0));
    }

    @Test
    void aWornThroughGunAlwaysJams() {
        assertTrue(GunWear.misfires(ForgeQuality.MASTERWORK, 100, 100, 0.99));
        assertFalse(GunWear.misfires(ForgeQuality.MASTERWORK, 99, 100, 0.0));
    }
}
