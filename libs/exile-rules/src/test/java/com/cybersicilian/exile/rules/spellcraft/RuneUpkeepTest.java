package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.function.IntSupplier;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile.rules.spellcraft.RuneLogic.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class RuneUpkeepTest {
    private static final IntSupplier NEVER=()->{throw new AssertionError("Dormant or stale signal");};

    @Test void aRechargedSocketHasCurrentPowerRegardlessOfLastTickOrListenerOrder() {
        for(boolean tickFirst:List.of(false,true)){
            var receiver=new RuneLogic();
            assertFalse(receiver.listen(1,80));
            receiver=new RuneLogic(receiver.save());
            assertTrue(receiver.save().sleeping());
            assertFalse(receiver.powered(1));
            assertEquals(2,receiver.fill(receiver.demand(1)));
            if(tickFirst)assertTrue(receiver.listen(1,80));
            assertTrue(receiver.powered(1));
            if(!tickFirst)assertTrue(receiver.listen(1,80));
            assertEquals(2,receiver.power());
            for(int i=1;i<500;i++)receiver.listen(1,80);
            assertFalse(receiver.powered(1));
            assertEquals(DORMANT,receiver.receive(600,1,NEVER));
        }
    }

    @Test void oneBriefOutageCannotResetTheListeningBill() {
        var r=new RuneLogic();
        assertEquals(46,r.demand(45));
        r.fill(45);
        for(int i=0;i<199;i++)assertTrue(r.listen(45));
        assertEquals(1,r.remaining());
        assertEquals(45,r.power());
        r=new RuneLogic(r.save());
        assertFalse(r.listen(45));
        assertEquals(44,r.power());
        assertEquals(1,r.request(45));
        assertEquals(2,r.demand(45));
        for(int i=0;i<10000;i++)assertFalse(r.listen(45));
        assertEquals(44,r.power());
        assertEquals(200,r.remaining());
        assertEquals(DORMANT,r.receive(10001,45,NEVER));
        r.fill(r.demand(45));
        assertTrue(r.listen(45));
        assertEquals(FIRED,r.receive(10002,45,()->45));
        assertEquals(1,r.power());
        assertEquals(199,r.remaining());
        for(int i=0;i<240;i++)assertFalse(r.listen(45));
        r.fill(44);
        for(int i=0;i<198;i++)assertTrue(r.listen(45));
        assertFalse(r.listen(45));
        assertEquals(44,r.power());
    }

    @Test void separateIdleUnitThenFullCastAndAutomaticRefill() {
        RuneLogic r=new RuneLogic();
        assertEquals(46,r.fill(r.demand(45)));
        for(int i=0;i<200;i++)assertTrue(r.listen(45));
        assertEquals(45,r.power());
        assertEquals(FAILED,r.receive(200,45,()->0));
        assertEquals(45,r.power());
        assertEquals(FIRED,r.receive(201,45,()->45));
        assertEquals(0,r.power());
        assertEquals(DORMANT,r.receive(265,45,NEVER));
        r.fill(r.demand(45));
        assertEquals(FIRED,r.receive(280,45,()->45));
        assertTrue(r.powered(1));
        assertFalse(r.powered(45));
    }

    @Test void poweredLogicAlsoConsumesAndStops() {
        var r=new RuneLogic();
        assertEquals(2,r.demand(1));
        r.fill(2);
        for(int i=1;i<=399;i++)assertTrue(r.listen(1));
        assertFalse(r.listen(1));
        assertEquals(0,r.power());
        assertFalse(r.listen(0));
        assertFalse(r.powered(0));
        assertEquals(0,r.demand(451));assertEquals(0,r.demand(-1));
        assertEquals(450,r.demand(450));
        assertEquals(450,r.fill(999));
        assertEquals(0,r.demand(45));
    }

    @Test void wakingDoesNotInventContactOrReplayMissedPulses() {
        var id=UUID.randomUUID();
        for(var mode:RuneLogic.When.values()) {
            var r=new RuneLogic();
            r.configure(mode,0,0,false);
            assertFalse(r.listen(45));
            r=new RuneLogic(r.save());
            r.fill(r.demand(45));
            assertTrue(r.listen(45));
            assertEquals(IDLE,r.sample(500,24000,true,List.of(id),45,NEVER));
            assertEquals(IDLE,r.sample(504,24004,true,List.of(id),45,NEVER));
            assertEquals(IDLE,r.sample(508,24008,false,List.of(),45,NEVER));
            long now=mode==RuneLogic.When.TIMER?700:512;
            long day=switch(mode){case DAWN->48000;case DUSK->36000;default->24012;};
            assertEquals(FIRED,r.sample(now,day,true,List.of(id),45,()->45),mode.name());
            assertEquals(1,r.power());
        }
    }
    @Test void manyBriefChargesAndReloadsConserveEveryUnit() {
        var random=new Random(383810);
        var r=new RuneLogic();
        int supplied=0,spent=0,active=0;
        for(int i=0;i<60000;i++){
            if(random.nextInt(31)==0)r=new RuneLogic(r.save());
            if(random.nextInt(8)==0)supplied+=r.fill(Math.min(random.nextInt(16),r.demand(45)));
            if(r.powered(45))active++;
            if(r.listen(45) && random.nextInt(7)==0 && r.receive(i,45,()->45)==FIRED)spent+=45;
            assertEquals(supplied,r.power()+spent+active/RuneLogic.UPKEEP_TICKS);
        }
        assertTrue(active>1000 && spent>450);
    }
}
