package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneGarden.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFeeding.Food.*;

final class RuneGardenTest {
    @Test void onlyRecordedVacantOrDeadBedsWithStockAndDestination(){
        for(var status:Bed.values())for(int mask=0;mask<16;mask++){
            boolean ready=mask==15 && (status==Bed.DEAD || status==Bed.EMPTY);
            assertEquals(ready,replace(status,(mask&1)>0,(mask&2)>0,(mask&4)>0,
                    (mask&8)==0?STAGGER-1:STAGGER,STAGGER));
        }
    }
    @Test void beginOrResumeOnlyWithBothSeedPetalsAndOutputSpace(){
        Basket full=new Basket(3,3,1,0,1,true);
        assertEquals(Step.WATER,next(full,false,0,0,false));
        assertEquals(Step.WAIT,next(full,false,1,0,false));
        assertEquals(Step.WAIT,next(full,true,0,0,true));
        for(var b:List.of(new Basket(2,3,1,0,1,true),new Basket(3,2,1,0,1,true),
                new Basket(3,3,0,0,1,true),new Basket(3,3,1,STOCK,1,true),
                new Basket(3,3,1,0,1,false),new Basket(3,3,1,0,0,true))){
            assertEquals(Step.WAIT,next(b,false,0,0,false));
        }
        for(int blue=0;blue<=3;blue++)for(int cyan=0;cyan<=3;cyan++){
            var b=new Basket(3-blue,3-cyan,1,0,0,true);
            assertEquals(blue>2 || cyan>2?Step.WAIT:blue<2?Step.BLUE:cyan<2?Step.CYAN:Step.SEED,
                    next(b,true,blue,cyan,false));
        }
    }
    @Test void capacityAndDigestionPreventDiscard(){
        assertTrue(feed(5,0,3150,false,false,true));
        assertFalse(feed(5,1,3150,false,false,true));
        assertFalse(feed(5,0,20000,true,false,true));
        assertFalse(feed(5,0,20000,false,true,true));
        assertFalse(feed(5,0,20000,false,false,false));
        assertFalse(feed(0,0,20000,false,false,true));
    }
    @Test void checkActualDownstreamCapacityAndNeverCreditUndeliveredMana(){
        assertEquals(3150,ceiling(5));
        assertTrue(poolReady(5,10,80,1000,760,5000));
        assertFalse(poolReady(5,10,80,1000,761,5000));
        assertFalse(poolReady(5,0,0,1000,4999,5000));
        assertFalse(poolReady(5,Integer.MAX_VALUE,2,10,0,5000));
        var feed=new RuneFeeding();
        var id=new UUID(7,19);
        feed.offer(id,5);
        assertFalse(feed.accept(id,CARROT,6,0));
        assertTrue(feed.accept(id,CARROT,6,630));
        assertFalse(feed.finish(6,630));
        assertFalse(feed.finish(36,629));
        assertEquals(0,feed.save().mana());
        assertEquals(1,feed.save().gaps());
        assertFalse(feed.finish(40,630));
        assertTrue(feed.retry(48,false,false,CARROT));
        assertEquals(POTATO,feed.next());
    }
    @Test void threeIndividualFeedersObserveOnlyTheirOwnDeliveriesAcrossReload(){
        RuneFeeding[] feeds={new RuneFeeding(),new RuneFeeding(),new RuneFeeding()};
        for(int i=0;i<600;i++){
            int index=i%3;
            RuneFeeding f=feeds[index];
            long t=(i/3)*64L;
            assertTrue(f.retry(t,false,false,null));
            var food=(i/3)%2==0?CARROT:POTATO;
            assertEquals(food,f.next());
            int mana=food==CARROT?630:1750;
            UUID parcel=new UUID(index+1,i);
            f.offer(parcel,t);
            assertThrows(IllegalStateException.class,()->feeds[index].offer(parcel,t));
            assertFalse(feeds[(index+1)%3].accept(parcel,food,t+1,mana));
            assertFalse(f.accept(parcel,food==CARROT?POTATO:CARROT,t+1,mana));
            assertFalse(f.finish(t+1,mana));
            f=new RuneFeeding(f.save());
            assertTrue(f.accept(parcel,food,t+1,mana));assertFalse(f.accept(parcel,food,t+1,mana));
            assertFalse(f.free());assertFalse(f.retry(t+21,false,true,food));
            f=new RuneFeeding(f.save());
            assertTrue(f.finish(t+52,mana));assertFalse(f.finish(t+53,mana));
            assertFalse(f.awake(t+52));assertTrue(f.awake(t+53));
            feeds[index]=new RuneFeeding(f.save());
        }
        for(var f:feeds){
            assertEquals(200,f.save().offers());assertEquals(200,f.save().accepts());
            assertEquals(100,f.save().carrots());assertEquals(100,f.save().potatoes());
            assertEquals(238000,f.save().mana());
            assertEquals(200,f.save().finishes());assertEquals(0,f.save().gaps());
        }
    }
    @Test void missedEventsRecoverWithoutInventingAReceipt(){
        var f=new RuneFeeding();
        UUID item=new UUID(7,8);
        f.offer(item,0);
        assertFalse(f.retry(80,true,false,null));assertFalse(f.retry(100,false,true,null));
        assertTrue(f.retry(120,false,false,CARROT));
        assertEquals(POTATO,f.next());assertEquals(1,f.save().gaps());
        assertEquals(0,f.save().accepts());assertEquals(0,f.save().finishes());
        assertFalse(f.accept(item,CARROT,121,630));
        var next=new UUID(4,9);
        f.offer(next,140);assertTrue(f.accept(next,POTATO,141,1750));
        assertTrue(f.retry(301,false,false,POTATO));assertEquals(CARROT,f.next());
        assertEquals(2,f.save().gaps());assertEquals(0,f.save().finishes());
    }
}
