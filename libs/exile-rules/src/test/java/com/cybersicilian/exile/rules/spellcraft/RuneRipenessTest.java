package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneRipeness.Stage.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneLogic.Result.*;

final class RuneRipenessTest {
    @Test void noTimerAndNoEightOfNineShortcut(){
        for(int mask=0;mask<512;mask++){
            int cells=mask;
            var s=new RuneRipeness(1,0);
            s.reconcile(i->RuneAccess.plotReady("carrot",(x,z)->
                    (cells&(1<<(3*x+z+4)))!=0?"carrot":null)?RIPE:GROWING);
            assertEquals(mask==511,s.pending());
            assertEquals(mask==511,s.eligible(0));
            assertFalse(s.needsCheck());
        }
        var s=new RuneRipeness(3,0);
        s.reconcile(i->GROWING);
        var calls=new AtomicInteger();
        for(int t=0;t<72000;t++)s.reconcile(i->{calls.incrementAndGet();return RIPE;});
        assertEquals(0,calls.get());assertFalse(s.pending());
    }
    @Test void growthBetweenTicksCannotStrandOrRepeatAPaidPlot(){
        var s=new RuneRipeness(2,0);
        s.reconcile(i->RIPE);
        s.harvested(0,true);  // The resolver observed a new plant.
        s.harvested(1,false); // The spell fired but protection kept the mature crop.
        assertFalse(s.pending());
        assertEquals(2L,s.taken());
        s=new RuneRipeness(2,s.taken());
        s.reconcile(i->RIPE); // A growth accelerator ran before the next Rune tick.
        assertTrue(s.eligible(0));assertFalse(s.eligible(1));
        s.harvested(0,false);s.reconcile(i->RIPE);
        assertFalse(s.pending());
    }
    @Test void exactCellOnlyAndDuplicateWritesCoalesce(){
        var index=new RuneRipeness.Index();
        var survey=new RuneRipeness(3,0);
        survey.reconcile(i->GROWING);
        for(int i=0;i<27;i++)index.watch(5,i,survey,i/9);
        index.changed(4,8);index.changed(5,27);
        assertFalse(survey.needsCheck());
        for(int i=0;i<100;i++)index.changed(5,11);
        index.changed(5,16);
        var called=new ArrayList<Integer>();
        survey.reconcile(i->{called.add(i);return RIPE;});
        assertEquals(List.of(1),called);assertEquals(1,survey.count());
        index.changed(5,16);
        assertFalse(survey.eligible(1)); // During an in-progress write the previous snapshot is unsafe.
        survey.reconcile(i->GROWING);
        assertFalse(survey.pending());
        for(int i=0;i<27;i++)index.unwatch(5,i,survey,i/9);
        assertTrue(index.empty());
        index.changed(5,12);index.boundary(5);
        assertFalse(survey.needsCheck());
    }
    @Test void overlappingSurveysRevalidateAndNeverShareClaims(){
        var index=new RuneRipeness.Index();
        var a=new RuneRipeness(1,0);var b=new RuneRipeness(1,0);
        index.watch(0,7,a,0);index.watch(0,7,b,0);
        a.reconcile(i->RIPE);b.reconcile(i->RIPE);
        a.harvested(0);index.changed(0,7);
        assertFalse(b.pending());
        a.reconcile(i->GROWING);b.reconcile(i->GROWING);
        assertFalse(a.pending());assertFalse(b.pending());
        index.unwatch(0,7,a,0);index.changed(0,7);
        assertFalse(a.needsCheck());assertTrue(b.needsCheck());
    }
    @Test void staleClaimsCannotBillTwiceOnProtectionFailureOrReload(){
        var s=new RuneRipeness(3,0);
        s.reconcile(i->i==2?RIPE:GROWING);s.harvested(2);
        assertFalse(s.pending());assertEquals(4,s.taken());
        s=new RuneRipeness(3,s.taken());
        s.reconcile(i->UNLOADED);
        assertFalse(s.pending());assertEquals(4,s.taken());
        s.changed(2);s.reconcile(i->RIPE);
        assertFalse(s.pending());assertEquals(4,s.taken());
        s.changed(2);s.reconcile(i->GROWING);
        assertEquals(0,s.taken());s.changed(2);s.reconcile(i->RIPE);
        assertTrue(s.eligible(2));
    }
    @Test void chunkLifecycleIsScopedAndOnlyRechecksItsPlots(){
        var index=new RuneRipeness.Index();
        var s=new RuneRipeness(3,0);
        index.watch(3,100,s,0);index.watch(4,101,s,0);
        index.watch(4,102,s,1);index.watch(7,103,s,2);
        s.reconcile(i->RIPE);index.boundary(4);s.reconcile(i->UNLOADED);
        assertEquals(1,s.count());assertTrue(s.eligible(2));
        index.boundary(4);s.reconcile(i->i==1?RIPE:GROWING);
        assertEquals(2,s.count());assertFalse(s.eligible(0));
        assertTrue(s.eligible(1));assertTrue(s.eligible(2));
        var otherLevel=new RuneRipeness.Index();
        otherLevel.changed(7,103);assertFalse(s.needsCheck());
    }
    @Test void threeSimultaneousPlotsShareOneCasterWithFairCooldown(){
        var s=new RuneRipeness(3,0);
        s.reconcile(i->RIPE);
        var logic=new RuneLogic();logic.fill(257);
        var served=new ArrayList<Integer>();
        int cursor=1;
        for(long t=0;t<400;t++){
            int i=RuneAccess.ready(List.of(0,1,2),cursor,s::eligible);
            if(i<0)continue;
            var result=logic.receive(t,85,()->85);
            if(result==FIRED){s.harvested(i);cursor=(i+1)%3;served.add(i);}
            else assertEquals(COOLING,result);
        }
        assertEquals(List.of(1,2,0),served);
        assertEquals(2,logic.power());assertFalse(s.pending());
    }
    @Test void stockOrPowerFailureStaysPendingWithoutChargingOrAdvancing(){
        var s=new RuneRipeness(1,0);
        var logic=new RuneLogic();
        s.reconcile(i->RIPE);
        assertEquals(DORMANT,logic.receive(1,85,()->fail("unpowered")));
        assertTrue(s.pending());assertEquals(0,s.taken());
        logic.fill(85);
        assertEquals(FAILED,logic.receive(2,85,()->0));
        assertTrue(s.pending());assertEquals(85,logic.power());
        s.changed(0);s.reconcile(i->GROWING);assertFalse(s.pending());
        s.changed(0);s.reconcile(i->RIPE);
        assertEquals(FIRED,logic.receive(3,85,()->85));s.harvested(0);
        assertFalse(s.pending());assertEquals(0,logic.power());
    }
    @Test void signedBitAndEmptySurveyAreSafe(){
        var all=new RuneRipeness(64,0);all.reconcile(i->RIPE);
        assertEquals(64,all.count());all.harvested(63);assertEquals(63,all.count());
        var again=new RuneRipeness(64,all.taken());again.reconcile(i->RIPE);
        assertFalse(again.eligible(63));assertTrue(again.eligible(0));
        assertFalse(new RuneRipeness(0,-1L).pending());
        assertThrows(IllegalArgumentException.class,()->new RuneRipeness(65,0));
        assertThrows(IndexOutOfBoundsException.class,()->all.changed(64));
    }
}
