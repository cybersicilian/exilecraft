package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cybersicilian.exile.rules.world.Geo.Frame;
import com.cybersicilian.exile.rules.world.Geo.Position;
import org.junit.jupiter.api.Test;

class GeoTest {
    /** The overworld: pi x 3,189 to the south pole, sea level 63. */
    static final Frame CRUST = new Frame(Math.PI * 3189, 63);
    static final double EPS = 1e-9;

    @Test
    void latitudeFallsEvenlyFromTheFoundryToTheRim() {
        assertEquals(90, Geo.at(CRUST, 0, 63, 0).latitude(), EPS);
        assertEquals(0, Geo.at(CRUST, 0, 63, CRUST.pole() / 2).latitude(), EPS);
        assertEquals(-90, Geo.at(CRUST, 0, 63, CRUST.pole()).latitude(), EPS);
        assertEquals(45, Geo.at(CRUST, CRUST.pole() / 4, 63, 0).latitude(), EPS);
    }

    @Test
    void longitudeRunsEastFromTheMeridianDueSouthOfTheFoundry() {
        assertEquals(0, Geo.at(CRUST, 0, 63, 1000).longitude(), EPS);
        assertEquals(90, Geo.at(CRUST, 1000, 63, 0).longitude(), EPS);
        assertEquals(-90, Geo.at(CRUST, -1000, 63, 0).longitude(), EPS);
        assertEquals(180, Geo.at(CRUST, 0, 63, -1000).longitude(), EPS);
        assertEquals(180, Geo.at(CRUST, -0.0, 63, -1000).longitude(), EPS);
        assertEquals(0, Geo.at(CRUST, 0, 63, 0).longitude(), EPS);
    }

    @Test
    void pastTheRimIsShortOfItOnTheOppositeBearing() {
        Position p = Geo.at(CRUST, 0, 63, CRUST.pole() + 100);
        Position q = Geo.at(CRUST, 0, 63, -(CRUST.pole() - 100));
        assertEquals(q.latitude(), p.latitude(), EPS);
        assertEquals(q.longitude(), p.longitude(), EPS);
        assertEquals(90, Geo.at(CRUST, -(CRUST.pole() + 10), 63, 0).longitude(), EPS);
    }

    @Test
    void altitudeIsHeightAboveTheDatum() {
        assertEquals(0, Geo.at(CRUST, 0, 63, 0).altitude(), EPS);
        assertEquals(37, Geo.at(CRUST, 0, 100, 0).altitude(), EPS);
        assertEquals(-127, Geo.at(CRUST, 0, -64, 0).altitude(), EPS);
    }

    @Test
    void aScaledLayerReadsTheSameUnderTheSameSpot() {
        Frame nether = CRUST.scaled(0.125, 32);
        Position up = Geo.at(CRUST, 2000, 63, -3000);
        Position down = Geo.at(nether, 250, 32, -375);
        assertEquals(up.latitude(), down.latitude(), EPS);
        assertEquals(up.longitude(), down.longitude(), EPS);
    }

    @Test
    void textNamesTheHemispheresAndNeverShowsMinusZero() {
        assertEquals("12.35° N", Geo.latitude(12.345678, 2));
        assertEquals("0.00°", Geo.latitude(-0.001, 2));
        assertEquals("90° S", Geo.latitude(-90, 0));
        assertEquals("45.68° E", Geo.longitude(45.6789, 2));
        assertEquals("3.100° W", Geo.longitude(-3.1, 3));
        assertEquals("180.0°", Geo.longitude(-179.99, 1));
        assertEquals("0°", Geo.longitude(0.2, 0));
        assertEquals("42 m", Geo.altitude(42.4, 0));
        assertEquals("-12.5 m", Geo.altitude(-12.5, 1));
        assertEquals("0 m", Geo.altitude(-0.3, 0));
        assertEquals("45.00° N, 90.00° E, 37 m", Geo.text(Geo.at(CRUST, CRUST.pole() / 4, 100, 0), 2, 0));
    }

    @Test
    void aFrameNeedsAPole() {
        assertThrows(IllegalArgumentException.class, () -> new Frame(0, 63));
        assertThrows(IllegalArgumentException.class, () -> new Frame(Double.NaN, 63));
    }
}
