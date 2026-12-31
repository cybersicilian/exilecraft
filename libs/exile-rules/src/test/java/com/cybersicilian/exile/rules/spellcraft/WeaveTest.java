package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.spellcraft.Weave.Vessel;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.Weave.*;

class WeaveTest {
    private static final Strand RAIN = new Strand(List.of(Ward.MONSTER, Ward.RAIN), Vessel.RAIN, 3, 1);
    private static final Strand FLOOR = new Strand(List.of(Ward.GROUND), Vessel.AMBER, 1, 2);
    private static final Weave STORM = new Weave(0,List.of(RAIN,FLOOR));
    private static Signs hit(boolean monster, boolean rain, int drops) {
        return new Signs(monster,!monster,rain,false,false,false,monster,true,drops,2);
    }
    @Test void mutuallyExclusivePaths() {
        assertEquals(0,STORM.match(hit(true,true,2)));
        assertEquals(-1,STORM.match(hit(true,false,3)));
        assertEquals(1,STORM.match(hit(false,true,3)));
        assertEquals(0,RAIN.count(hit(true,true,0)));
        assertEquals(2,RAIN.count(hit(true,true,2)));
        assertEquals(3,RAIN.count(hit(true,true,7)));
        assertEquals(1,FLOOR.count(hit(false,true,0)));
        assertEquals(2,new Strand(List.of(),Vessel.BLOOD,3,2).count(hit(true,false,0)));
    }
    @Test void noCyclesOrUnboundedInput() {
        assertEquals(STORM,Weave.decode(STORM.encode()).orElseThrow());
        for (String s:List.of("", "10/11Aaa", "10/01A", "10/14R", "10/11Aabcd", "10/11A/21A/31A/41A", "10/11Z", "10/11Ai", "0".repeat(10000)))
            assertTrue(Weave.decode(s).isEmpty(),s);
        assertTrue(new Weave(0,List.of(new Strand(List.of(),Vessel.AMBER,1,2),RAIN)).shadowed(1));
        assertTrue(new Strand(List.of(Ward.GROUND,Ward.LIVING),Vessel.AMBER,1,1).impossible());
    }
    @Test void rethreadOnlyAdditionalStrandsAndVessels() {
        assertEquals(List.of(Supply.THREAD, Supply.THREAD, Supply.RAIN, Supply.AMBER), STORM.needed(Optional.empty()));
        assertTrue(new Weave(0,List.of(FLOOR,RAIN)).needed(Optional.of(STORM)).isEmpty());
        assertTrue(new Weave(0,List.of(FLOOR)).needed(Optional.of(STORM)).isEmpty());
        var second = new Strand(List.of(Ward.POWERED), Vessel.AMBER, 3, 2);
        var changed = new Weave(0,List.of(second,FLOOR));
        assertEquals(List.of(Supply.AMBER), changed.needed(Optional.of(STORM)));
        assertEquals(List.of(Supply.THREAD, Supply.AMBER),
                new Weave(0,List.of(second,RAIN,FLOOR)).needed(Optional.of(STORM)));
        assertTrue(new Weave(0,List.of(second,RAIN)).needed(Optional.of(STORM)).isEmpty());
    }

    @Test void workshopWardsUseRealBlockStateAndPreserveOldBooks() {
        assertEquals("10/13Rac/21Ab", STORM.encode());
        for (var ward : List.of(Ward.TURNING, Ward.RESONANT, Ward.POWERED, Ward.RIPE)) {
            var machine = new Strand(List.of(ward), Vessel.AMBER, 1, 1);
            var draft = new Weave(0, List.of(machine,FLOOR));
            assertTrue(draft.encode().startsWith("2"));
            assertEquals(0, draft.match(new Signs(false,true,false,false,false,false,false,true,0,0,Set.of(ward))));
            assertEquals(-1, draft.match(new Signs(true,false,false,false,false,false,true,true,0,0,Set.of(ward))));
            assertEquals(1, draft.match(hit(false,false,0)));
            assertTrue(new Weave(0,List.of(FLOOR,machine)).shadowed(1));
            assertTrue(new Strand(List.of(ward,Ward.WOUNDED),Vessel.AMBER,1,1).impossible());
        }
        assertTrue(Weave.decode("20/11Aa").isEmpty());
        assertTrue(Weave.decode("20/11Am").isEmpty());
    }

    @Test void exponentialCurveAndBounds() {
        var first = new Weave(0,List.of(FLOOR));
        assertEquals(4,first.fee(0,0,25,25,1));
        assertEquals(8,first.fee(0,0,25,75,1));
        assertEquals(16,first.fee(0,0,25,125,1));
        assertEquals(8,first.fee(0,0,25,25,5));
        assertEquals(8,new Weave(0,List.of(RAIN)).fee(0,0,25,25,1));
        assertTrue(STORM.fee(1,-1,25,25,1)>first.fee(0,1,25,25,1));
        assertEquals(262145,STORM.fee(0,Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE,9));
        assertEquals(3,first.fee(0,-1000,25,25,1));
    }
    @Test void everyStoredWardAndVesselRoundTrips() {
        for (Ward ward : Ward.values()) for (Vessel vessel : Vessel.values()) {
            for (int limit=1;limit<=3;limit++) {
                var strand = new Strand(List.of(ward),vessel,limit,9);
                var weave = new Weave(8,List.of(strand));
                assertEquals(weave, Weave.decode(weave.encode()).orElseThrow());
                assertEquals(weave.fee(0,0,25,25,1),
                        new Weave(8,List.of(new Strand(List.of(),vessel,limit,9))).fee(0,0,25,25,1));
            }
        }
    }
    @Test void wholeCurveClimbsWithVersatilityAndPower() {
        for (int n=1;n<=3;n++) {
            var row = new Strand(List.of(Ward.MONSTER),Vessel.AMBER,n,1);
            var one = new Weave(0,List.of(row));
            var two = new Weave(0,List.of(row,FLOOR));
            var three = new Weave(0,List.of(row,FLOOR,new Strand(List.of(),Vessel.BLOOD,1,2)));
            for (int base=25;base<=300;base+=5) {
                for (int level=1;level<=9;level++) {
                    int a = one.fee(0,1,25,base,level);
                    int b = two.fee(0,0,25,base,level);
                    int c = three.fee(0,-1,25,base,level);
                    assertTrue(a<b && b<c);
                    assertTrue(c-b>=b-a);
                    assertTrue(one.fee(0,-1,25,base+50,level)>a);
                    assertTrue(two.fee(0,0,25,base+1,level)>=b);
                }
            }
        }
    }
    @Test void jevIsOptionalAndBounded() {
        assertTrue(Weave.appraise(JudgeService.NONE,"{}").join().isEmpty());
        assertTrue(Weave.appraise((q,s,m)->{throw new IllegalStateException();},"{}").join().isEmpty());
        assertTrue(Weave.appraise((q,s,m)->CompletableFuture.failedFuture(new Exception()),"{}").join().isEmpty());
        for (String choice:List.of("lower","fair","raise","free")) {
            JudgeService judge=(q,s,m)->CompletableFuture.completedFuture(Optional.of(Map.of("surcharge",choice)));
            assertEquals(Optional.ofNullable(Map.of("lower",-1,"fair",0,"raise",1).get(choice)),Weave.appraise(judge,"{}").join());
        }
    }
}
