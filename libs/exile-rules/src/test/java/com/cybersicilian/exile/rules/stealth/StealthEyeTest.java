package com.cybersicilian.exile.rules.stealth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StealthEyeTest {
    @Test
    void theEyeGoesHiddenCautionDetected() {
        assertEquals(StealthEye.State.HIDDEN, StealthEye.state(0));
        assertEquals(StealthEye.State.HIDDEN, StealthEye.state(0.1));
        assertEquals(StealthEye.State.CAUTION, StealthEye.state(0.2));
        assertEquals(StealthEye.State.DETECTED, StealthEye.state(Notice.SEEN));
    }

    @Test
    void theLidsPartStepByStep() {
        assertEquals(0, StealthEye.openness(0.1));
        assertEquals(StealthEye.CAUTION_OPEN, StealthEye.openness(StealthEye.HIDDEN), 1e-9);
        assertTrue(StealthEye.openness(0.4) > StealthEye.openness(0.2));
        assertTrue(StealthEye.openness(0.49) <= StealthEye.CAUTION_WIDE);
        assertEquals(1, StealthEye.openness(0.6));
    }

    @Test
    void aHunterOrAnAlertHostileOpensIt() {
        assertEquals(1, StealthEye.watcher(0, 0, true));
        assertEquals(StealthEye.State.DETECTED, StealthEye.state(StealthEye.watcher(0, 1, false)));
        assertEquals(StealthEye.State.CAUTION, StealthEye.state(StealthEye.watcher(0, Alert.SUSPICIOUS, false)));
        assertEquals(StealthEye.State.HIDDEN, StealthEye.state(StealthEye.watcher(0.05, 0, false)));
    }
}
