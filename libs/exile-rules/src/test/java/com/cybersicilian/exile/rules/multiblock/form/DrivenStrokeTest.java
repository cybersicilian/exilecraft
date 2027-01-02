package com.cybersicilian.exile.rules.multiblock.form;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DrivenStrokeTest {
    @Test void noIdleCreditAndNoCatchup() {
        for (int period=1;period<=640;period++) {
            var stroke=DrivenStroke.REST;
            for (int i=0;i<period;i++) {
                assertFalse(stroke.complete());
                assertSame(stroke,stroke.powered(0,period));
                assertSame(stroke,stroke.powered(1,0));
                stroke=stroke.powered(1,period);
            }
            assertTrue(stroke.complete());
            assertEquals(1,stroke.heads());
        }
    }

    @Test void driveRateChangesAndNewToolsWait() {
        var s=DrivenStroke.REST;
        for (int i=0;i<80;i++) s=s.powered(1,160);
        assertEquals(.5f,s.fraction(),.0001f);
        var reloaded=new DrivenStroke(s.angle(),s.heads());
        for (int i=0;i<40;i++) reloaded=reloaded.powered(2,80);
        assertTrue(reloaded.complete());
        assertEquals(1,reloaded.heads());
        assertEquals(1,DrivenStroke.REST.powered(2,10).powered(1,10).powered(2,10).heads());
        assertEquals(DrivenStroke.REST,new DrivenStroke(DrivenStroke.TURN+1,1));
        assertEquals(DrivenStroke.REST,new DrivenStroke(1,0));
    }
}
