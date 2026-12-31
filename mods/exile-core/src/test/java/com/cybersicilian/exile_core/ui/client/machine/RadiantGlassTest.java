package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

final class RadiantGlassTest {
    static RadiantGlass patch(String s) {
        return RadiantGlass.DEFAULT.patch(JsonParser.parseString(s).getAsJsonObject());
    }

    @Test void noSourceAtRestAndNoLeakFromAnUnpoweredWindow() {
        var glass=patch("{\"press\":true,\"output\":1.4,\"falloff\":12,\"aperture\":0.83}");
        assertTrue(glass.press());
        assertEquals(.83,glass.aperture(),1e-6);
        assertFalse(RadiantGlass.DEFAULT.press());
        var blank=patch("{\"output\":0}");
        for(int i=0;i<=120;i++) {
            double q=i/120.;
            assertNull(glass.emit(false,q,80,37,47,20,78));
            assertNull(blank.emit(true,q,80,37,47,20,78));
            var lamp=glass.emit(true,q,80,37,47,20,78);
            assertTrue(Math.abs(lamp.intensity()-1.4)<=glass.flicker()*1.4+1e-6);
            assertEquals(lamp,glass.emit(true,q,80,37,47,20,78));
        }
    }

    @Test void theBezelFacesHeatTheJawCastsAShadowAndTheTintPreservesAlpha() {
        var glow=patch("{\"colour\":\"ff7512\",\"falloff\":20,\"flicker\":0}").emit(true,.38,80,37,47,20,72);
        double left=glow.strength(28,37,12,1,0,0);
        assertEquals(left,glow.strength(132,37,12,-1,0,0),1e-6);
        assertTrue(left>glow.strength(28,37,12,-1,0,0)*2);
        assertTrue(left>glow.strength(-2,37,12,1,0,0)*2);
        assertTrue(glow.strength(80,72,11,0,-1,0)>glow.strength(80,73,11,0,-1,0)*4);
        var tint=glow.tint(0xa02c2c2c,80,12,14,0,1,0);
        assertEquals(160,tint>>>24);
        assertTrue((tint>>16&255)>(tint>>8&255));
        assertTrue((tint>>8&255)>(tint&255));
        assertEquals(0x962c2c2c,glow.tint(0x962c2c2c,1000,-1000,12,0,1,0));
    }

    @Test void malformedMaterialsAreRejectedWithoutClampingOrPartialChanges() {
        for(var bad:new String[]{"\"falloff\":2","\"colour\":\"#99aa11\"","\"flicker\":1",
                "\"aperture\":1.2","\"output\":3","\"press\":23","\"power\":1"}) {
            assertThrows(IllegalArgumentException.class,()->patch("{"+bad+"}"),bad);
        }
        assertEquals(RadiantGlass.DEFAULT,patch("{}"));
    }
}
