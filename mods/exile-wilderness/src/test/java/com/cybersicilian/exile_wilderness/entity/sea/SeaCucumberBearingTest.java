package com.cybersicilian.exile_wilderness.entity.sea;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SeaCucumberBearingTest {
    @Test
    void facesUpstreamAndUsesOneBearingInStillWater() {
        assertEquals(180.0, SeaCucumberBearing.yaw(0, 0), 0.0001);
        assertEquals(180.0, SeaCucumberBearing.yaw(0.001, 0), 0.0001);
        assertEquals(90.0, SeaCucumberBearing.yaw(1, 0), 0.0001);
        assertEquals(-90.0, SeaCucumberBearing.yaw(-1, 0), 0.0001);
        assertEquals(180.0, SeaCucumberBearing.yaw(0, 1), 0.0001);
        assertEquals(0.0, SeaCucumberBearing.yaw(0, -1), 0.0001);
    }
}
