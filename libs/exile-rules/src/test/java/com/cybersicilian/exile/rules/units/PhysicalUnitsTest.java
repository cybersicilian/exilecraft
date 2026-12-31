package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PhysicalUnitsTest {
    @Test void energyAndPowerAgreeAcrossStoresAndMotors() {
        assertEquals("0 J", PhysicalUnits.stored(0));
        assertEquals("100 J", PhysicalUnits.stored(1));
        assertEquals("608 kJ", PhysicalUnits.stored(6080));
        assertEquals("4 MJ", PhysicalUnits.stored(40_000));
        assertEquals("200 kW", PhysicalUnits.output(100));
        assertEquals("2.56 kW", PhysicalUnits.shaftPower(256));
        assertEquals(PhysicalUnits.output(1), PhysicalUnits.shaftPower(200));
        assertEquals("922.3372036854775807 EJ", PhysicalUnits.stored(Long.MAX_VALUE));
    }

    @Test void exactReadingsChangePrefixOnlyAtTheBoundary() {
        assertEquals("999.9999999999999 PJ", PhysicalUnits.stored(9_999_999_999_999_999L));
        assertEquals("1 EJ", PhysicalUnits.stored(10_000_000_000_000_000L));
        assertEquals("999.99999999999999 PW", PhysicalUnits.shaftPower(99_999_999_999_999_999L));
        assertEquals("1 EW", PhysicalUnits.shaftPower(100_000_000_000_000_000L));
        assertEquals("MW", PhysicalUnits.power(new BigDecimal("499999.999999999999")).symbol());
        assertEquals("GW", PhysicalUnits.power(500_000).symbol());
    }

    @Test void ratiosKeepTheirResolutionAndTheSameScale() {
        assertEquals("0.0001 / 1 MJ", PhysicalUnits.stored(1, 10_000));
        assertEquals("9.999 / 10 MJ", PhysicalUnits.stored(99_990, 100_000));
        assertEquals("-500 W", PhysicalUnits.power(-0.25).show(-0.25, 1));
        assertEquals("0.0005 kW", PhysicalUnits.power(20).show(0.00025, 1));
        assertEquals("? m/s", PhysicalUnits.SPEED.show(Double.NaN, 1));
    }

    @Test void fractionalDisplayStepsMapToWholeNativeAmounts() {
        assertTrue(PhysicalUnits.validStep(new BigDecimal("0.2"), 5));
        assertTrue(PhysicalUnits.validStep(new BigDecimal("21.00"), 5));
        assertFalse(PhysicalUnits.validStep(new BigDecimal("0.1"), 5));
        assertFalse(PhysicalUnits.validStep(new BigDecimal("-1"), 5));
        assertFalse(PhysicalUnits.validStep(new BigDecimal("1e21"), 5));
    }

    @Test void largeStoresDoNotWrap() {
        assertEquals("4.2 GJ", PhysicalUnits.largeStore(java.math.BigInteger.valueOf(42_000_000)));
        assertEquals("10E+21 J", PhysicalUnits.largeStore(java.math.BigInteger.TEN.pow(20)));
    }

    @Test void exactAmountsAndTickBoundaries() {
        assertEquals("101.325 kPa", PhysicalUnits.ATMOSPHERES.show(1));
        assertEquals("0 mB", PhysicalUnits.fluid(0));
        assertEquals("999 mB", PhysicalUnits.fluid(999));
        assertEquals("1 B", PhysicalUnits.fluid(1000));
        assertEquals("1001 mB", PhysicalUnits.fluid(1001));
        assertEquals("1250 mB", PhysicalUnits.fluid(1250));
        assertEquals("3 B", PhysicalUnits.fluid(3000));
        assertEquals("250 mB/s", PhysicalUnits.FLUID_RATE.show(12.5, 1));
        assertEquals("0.5 items/s", PhysicalUnits.ITEM_RATE.show(.025, 2));
        assertEquals("0.05 s", PhysicalUnits.duration(1));
        assertEquals("1 s", PhysicalUnits.duration(20));
        assertEquals("1.05 s", PhysicalUnits.duration(21));
        assertEquals("-2.5 °C", PhysicalUnits.CELSIUS.show(-2.5, 1));
    }
}
