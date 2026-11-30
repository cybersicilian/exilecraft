package com.cybersicilian.exile.rules.gunsmithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import org.junit.jupiter.api.Test;

class GunStatsTest {
    private static final GunStats.Barrel IRON = new GunStats.Barrel(2.0, 6.0);
    private static final GunStats.Barrel COPPER = new GunStats.Barrel(0.5, 4.0);
    private static final GunStats.Barrel STEEL = new GunStats.Barrel(3.0, 7.0);

    @Test
    void anIronGunOfPlainPartsIsTheModsOwn() {
        GunStats.Scale s = GunStats.of(IRON, ForgeQuality.PLAIN, GunStats.Stock.PLAIN, ForgeQuality.PLAIN);
        assertEquals(GunStats.Scale.NONE, s);
    }

    @Test
    void theBarrelSetsDamageAndSpeed() {
        GunStats.Scale copper = GunStats.of(COPPER, ForgeQuality.PLAIN, GunStats.Stock.PLAIN, ForgeQuality.PLAIN);
        GunStats.Scale steel = GunStats.of(STEEL, ForgeQuality.PLAIN, GunStats.Stock.PLAIN, ForgeQuality.PLAIN);
        assertEquals(0.5, copper.damage(), 1e-9);
        assertEquals(4.0 / 3.0, steel.damage(), 1e-9);
        assertTrue(copper.bulletSpeed() < 1 && steel.bulletSpeed() > 1);
    }

    @Test
    void theLockSetsRateAndReload() {
        GunStats.Scale fine = GunStats.of(IRON, ForgeQuality.SUPERIOR, GunStats.Stock.PLAIN, ForgeQuality.PLAIN);
        assertEquals(1.16, fine.fireRate(), 1e-9);
        assertEquals(1 / 1.16, fine.reload(), 1e-9);
        GunStats.Scale rough = GunStats.of(IRON, ForgeQuality.ROUGH, GunStats.Stock.PLAIN, ForgeQuality.PLAIN);
        assertTrue(rough.fireRate() < 1 && rough.reload() > 1);
    }

    @Test
    void theStockSetsSpreadAndRecoil() {
        GunStats.Scale s = GunStats.of(IRON, ForgeQuality.PLAIN, new GunStats.Stock(0.25, 0.1), ForgeQuality.PLAIN);
        assertEquals(0.8, s.spread(), 1e-9);
        assertEquals(1 / 1.1, s.recoil(), 1e-9);
    }

    @Test
    void gradeLiftsDamageAndEveryFactorIsClamped() {
        GunStats.Scale m = GunStats.of(IRON, ForgeQuality.PLAIN, GunStats.Stock.PLAIN, ForgeQuality.MASTERWORK);
        assertEquals(1.15, m.damage(), 1e-9);
        GunStats.Scale wild = GunStats.of(new GunStats.Barrel(40, 100), ForgeQuality.MASTERWORK,
                new GunStats.Stock(-0.99, -0.99), ForgeQuality.MASTERWORK);
        assertEquals(GunStats.MAX, wild.damage());
        assertEquals(GunStats.MAX, wild.spread());
        GunStats.Scale none = GunStats.of(new GunStats.Barrel(0, 0), ForgeQuality.ROUGH, GunStats.Stock.PLAIN,
                ForgeQuality.ROUGH);
        assertEquals(GunStats.MIN, none.bulletSpeed());
    }
}
