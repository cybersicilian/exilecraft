package com.cybersicilian.exile.rules.spellcraft;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.ResonanceSources.*;
import static com.cybersicilian.exile.rules.spellcraft.ResonanceSources.Kind.*;

final class ResonanceSourcesTest {
    static Conditions sky(int phase){return new Conditions(true,false,true,true,phase,false,false);}
    static final Conditions SUN=new Conditions(true,true,false,true,0,false,false);
    static final Conditions AIR=new Conditions(false,false,false,false,0,false,false);
    @Test void gatedByBothRequirements(){
        for(var k:Kind.values()){
            assertTrue(k.unlocked(k.act,k.arcana));
            assertFalse(k.unlocked(k.act-1,k.arcana+60));
            assertFalse(k.unlocked(9,k.arcana-1));
        }
    }
    @Test void moonAndSunHaveDifferentClocks(){
        for(int i=0;i<8;i++)assertEquals(new int[]{4,3,2,1,0,1,2,3}[i],yieldAt(LUNAR,sky(i)));
        assertEquals(0,yieldAt(LUNAR,SUN));assertEquals(0,yieldAt(SOLAR,sky(0)));
        assertEquals(0,yieldAt(SOLAR,new Conditions(false,true,false,true,0,false,false)));
        assertEquals(0,yieldAt(SOLAR,new Conditions(true,true,false,false,0,false,false)));
        var first=Tank.EMPTY.load(SOLAR).advance(SOLAR,SUN,20);assertEquals(0,first.liquid());
        assertEquals(first,first.advance(SOLAR,AIR,20));assertEquals(1,first.advance(SOLAR,SUN,20).liquid());
    }
    @Test void materialsAreNeverFreeOrLostDuringSuspension(){
        for(var k:new Kind[]{SOLAR,LUNAR,SOUL,GEOTHERMAL,LEYLINE}){
            var conditions=switch(k){
                case SOLAR -> SUN;case LUNAR -> sky(0);
                default -> new Conditions(false,false,false,false,0,true,true);
            };
            Tank tank=Tank.EMPTY;
            assertEquals(tank,tank.advance(k,conditions,20));tank=tank.load(k);
            var full=new Tank(CAPACITY,k.allowance,0);
            assertEquals(full,full.advance(k,conditions,20));
            if(k!=SOUL)assertEquals(tank,tank.advance(k,AIR,20));
            for(int step=0;step<1000;step++){
                if(tank.fuel()>0)assertEquals(tank,tank.load(k));
                tank=tank.advance(k,conditions,20);
                assertEquals(k.allowance,tank.fuel()+tank.liquid());
            }
            assertEquals(k.allowance,tank.liquid());assertEquals(Tank.EMPTY,tank.drain(999));
        }
    }
    @Test void stormNeedsCopperRodAndCapacity(){
        var primed=Tank.EMPTY.load(LIGHTNING);
        assertEquals(Tank.EMPTY,Tank.EMPTY.lightning(true,true));
        assertEquals(primed,primed.lightning(false,true));assertEquals(primed,primed.lightning(true,false));
        var blocked=new Tank(211,240,0);assertEquals(blocked,blocked.lightning(true,true));
        var fired=blocked.drain(1).lightning(true,true);
        assertEquals(new Tank(450,0,0),fired);assertEquals(fired,fired.lightning(true,true));
    }
    @Test void reclamationIsBoundedAndNeverConsumesPartialGear(){
        assertEquals(0,reclaim(0));assertEquals(12,reclaim(1));assertEquals(96,reclaim(25));
        var partial=new Tank(440,0,0);
        assertEquals(partial,partial.reclaimGear(1));assertEquals(450,partial.drain(2).reclaimGear(1).liquid());
        assertThrows(IllegalArgumentException.class,()->new Tank(-1,4,0));
    }
}
