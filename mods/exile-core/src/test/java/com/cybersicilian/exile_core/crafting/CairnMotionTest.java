package com.cybersicilian.exile_core.crafting;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CairnMotionTest {
    @Test void pulseTracksTheRealDuration() {
        for (int links=0;links<=7;links++) {
            int duration=RitualRules.channelTicks(120,links);
            int count=0;
            for (int tick=0;tick<duration;tick++) {
                int slot=CairnMotion.beat(tick,duration);
                if (slot>=0) assertEquals(count++,slot);
            }
            assertEquals(12,count);
            assertEquals(-1,CairnMotion.beat(duration,duration));
        }
    }

    @Test void risesFromTheActualLevel() {
        for (float from : new float[]{0,.5f,.996f}) {
            float last=from;
            assertEquals(from,CairnMotion.fill(20,0,from));
            for (int i=0;i<=80;i++) {
                float next=CairnMotion.fill(20-i/4,(i%4)*.25f,from);
                assertTrue(next>=last && next<=1);
                last=next;
            }
            assertEquals(1f,last);
        }
    }

    @Test void releaseIsBriefAndBounded() {
        for (int frame=-1;frame<=20;frame++) {
            int[] count={0};
            CairnMotion.strike(frame/4.,(x,y,z,size)->{
                assertTrue(y>=0 && y<7 && Math.abs(x)<5 && Math.abs(z)<2 && size>0);
                count[0]++;
            });
            if (frame<0 || frame>=20) assertEquals(0,count[0]);
            else assertTrue(count[0]>0 && count[0]<600);
        }
        int[] drops={0};
        CairnMotion.drops(.5f,(x,y,z,size)->{
            assertTrue(y>=0 && y<.8 && Math.hypot(x,z)<.5 && size>0);
            drops[0]++;
        });
        assertTrue(drops[0]>0 && drops[0]<32);
    }
}
