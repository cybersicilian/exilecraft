package com.cybersicilian.exile.rules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RescueWindowTest {
    @Test void onlyAnotherHitAfterARescueRestartsTheClock() {
        RescueWindow body = new RescueWindow();
        body.hit(1, 200);
        assertTrue(body.available(1));
        body.spent(5, 200);
        assertFalse(body.available(5));
        body.hit(204, 200);
        assertFalse(body.available(205));
        body.hit(404, 200);
        assertTrue(body.available(404));
    }

    @Test void reconnectRestoresTheBodyAndDeathResetsIt() {
        RescueWindow a = new RescueWindow();
        a.spent(90, 200);
        RescueWindow b = new RescueWindow();
        assertTrue(b.available(91));
        b.restore(a.until());
        assertFalse(b.available(289));
        assertTrue(b.available(290));
        b.restore(0);
        assertTrue(b.available(100));
    }
}
