package com.cybersicilian.exile.rules.sky;

import com.cybersicilian.exile.rules.body.Hydration;
import static com.cybersicilian.exile.rules.sky.CelestialEvents.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class FeatMechanicsTest {
    @Test void tideMatchesWaterMotion() {
        for(int phase=0;phase<8;phase++){
            assertEquals(Current.HIGH,current(12000,phase));
            assertEquals(Current.LOW,current(6000,phase));
            assertTrue(tide(0,phase)>tide(6000,phase));
            for(int t=-5999;t<6000;t++) if(t!=0)
                assertEquals(tide(t+1,phase)>tide(t-1,phase)?Current.FLOOD:Current.EBB,current(t,phase));
        }
        assertTrue(tide(0,0)>tide(0,2));
    }
    @Test void eclipsesRequireVisibleOverlap() {
        Dir up=Dir.UP;
        double aligned=obscured(up,up);
        assertEquals(Math.pow(MOON_RADIUS/SUN_RADIUS,2),aligned,1e-9);
        assertEquals(0,obscured(up.scale(-1),up.scale(-1)));
        assertEquals(0,obscured(up,new Dir(Math.sin(.55),Math.cos(.55),0)));
        double partial=obscured(up,new Dir(Math.sin(.3),Math.cos(.3),0));
        assertTrue(partial>0 && partial<aligned);
        var miss=new Sky.Moment(0,0,0,0,0,0,.55,SkyCalibration.FALL);
        assertEquals(0,obscuredByOrbit(miss));
    }
    @Test void waterReserve() {
        var dry=new Hydration(0,0);
        var full=dry.drink(10,true);
        assertEquals(full,full.change(24009,true,-500));
        assertEquals(full,full.salt(11,true,false));
        assertTrue(full.change(24010,true,-500).water()<full.water());
        var ordinary=dry.drink(10,false);
        assertTrue(ordinary.salt(11,false,false).water()<ordinary.water());
        assertEquals(ordinary,ordinary.salt(11,false,true));
        assertEquals(0,ordinary.change(11,false,-50000).water());
        assertEquals(ordinary,ordinary.change(11,false,5000));
    }
}
