package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.ResonanceGrid.*;
import static com.cybersicilian.exile.rules.spellcraft.ResonanceGrid.Role.*;

final class ResonanceGridTest {
    static final class Port implements Face {
        int value,limit=1000,taken,put,real=1000,provided=1000;
        Port(int value){this.value=value;}
        public int available(int max){return Math.min(max,value);}
        public int stored(){return value;}
        public int room(int max){return Math.min(max,limit-value);}
        public int take(int max){
            int n=available(Math.min(provided,max));value-=n;taken+=n;return n;
        }
        public int put(int max){
            int n=room(Math.min(real,max));value+=n;put+=n;return n;
        }
    }
    final Port jar=new Port(0),water=new Port(0),tank=new Port(0),altar=new Port(100);
    final Port[] ports={jar,water,null,null,tank,altar};
    ResonanceGrid grid=new ResonanceGrid();
    Movement step(long tick){return grid.route(tick,ports).orElse(null);}
    @Test void cutsFromWaterToStockToBloodAndBackWithoutBackflow(){
        water.value=27;tank.value=12;
        assertEquals(FIRST,step(0).priority());assertEquals(FIRST,step(5).priority());assertEquals(27,jar.value);
        jar.value=12;
        for(int i=10;i<85;i+=5)assertNull(step(i));
        assertEquals(12,tank.value);assertEquals(100,altar.value);
        assertEquals(RESERVE,step(85).priority());assertEquals(24,jar.value);
        grid=read(grid.save());
        assertNull(step(160));assertEquals(LAST,step(165).priority());assertEquals(36,jar.value);
        assertEquals(88,altar.value);
        jar.value=35;assertNull(step(170));
        jar.value=10;water.value=8;
        assertEquals(FIRST,step(175).priority());assertEquals(88,altar.value);
        for(int t=180;t<255;t+=5)assertNull(step(t));
        assertEquals(0,altar.put+tank.put+water.put+jar.taken);
    }
    @Test void coldStartDoesNotStackDelaysAndHighMarkPreventsChatter(){
        assertNull(step(0));assertNull(step(75));
        assertEquals(20,step(80).amount());assertEquals(16,step(85).amount());
        for(int t=90;t<=190;t+=5){jar.value--;assertNull(step(t));}
        jar.value=LOW;assertEquals(20,step(195).amount());
        water.value=50;assertEquals(20,step(200).amount());
        assertEquals(56,altar.taken);
    }
    @Test void noPumpedBloodAndMeteredCreditCannotBeStranded(){
        for(int i:new int[]{0,3,4,5})assertEquals(0,grid.fill(i,1,true));
        assertEquals(120,grid.fill(1,500,false));assertEquals(0,grid.held(1));
        assertEquals(120,grid.fill(1,500,true));assertEquals(0,grid.fill(1,1,true));
        assertFalse(grid.set(1,OFF));assertFalse(grid.set(1,LAST));assertEquals(FIRST,grid.role(1));
        ports[1]=null;
        for(int i=0;i<6;i++){assertEquals(20,step(i*5).amount());grid=read(grid.save());}
        assertEquals(120,jar.value);assertTrue(grid.set(1,OFF));
        assertEquals(100,altar.value);
    }
    @Test void partialAndFailedDeliveryPersistExactlyThroughReload(){
        water.value=60;water.provided=17;jar.real=0;
        assertNull(step(0));assertEquals(17,grid.held(1));assertEquals(43,water.value);
        grid=read(grid.save());jar.real=6;
        assertEquals(6,step(5).amount());assertEquals(11,grid.held(1));
        ports[0]=null;assertNull(step(10));
        ports[0]=jar;jar.real=99;assertEquals(11,step(15).amount());assertEquals(0,grid.held(1));
        assertEquals(17,jar.value);assertEquals(43,water.value);
    }
    @Test void storageMustNeedPowerAndOutletsHaveStrictPriority(){
        grid.set(3,AUX);ports[3]=new Port(0);jar.value=13;
        assertNull(step(0));assertEquals(3,step(80).to());
        jar.value=12;assertEquals(0,step(85).to());assertEquals(0,step(90).to());
        assertEquals(3,step(95).to());assertNull(step(100));
        assertEquals(HIGH,jar.value);assertEquals(HIGH,ports[3].value);
        water.value=10;assertEquals(0,step(105).to());
    }
    @Test void customPriorityAndRoundRobinSurviveReload(){
        ports[2]=new Port(40);water.value=40;ports[3]=new Port(0);grid.set(3,OUT);
        assertEquals(new Movement(1,0,20,FIRST),step(0));
        grid=read(grid.save());assertEquals(new Movement(2,3,20,FIRST),step(5));
        assertTrue(grid.set(1,OFF));assertTrue(grid.set(2,LAST));assertTrue(grid.set(5,FIRST));
        grid=read(grid.save());assertEquals(5,step(10).from());
        assertEquals(LAST.turn(-1),RESERVE);assertEquals(OFF,FIRST.turn(-1));assertEquals(FIRST,OFF.turn(1));
    }
    @Test void noTransferIntoFullOrSameTank(){
        jar.value=jar.limit;water.value=50;assertNull(step(0));ports[0]=water;
        assertNull(step(5));assertEquals(0,water.taken);assertEquals(0,altar.taken);
    }
    @Test void finiteWaterSupportsElevenMetersThenTwoPaidBloodHarvestsBeforeWaterReturns(){
        // Model the actual listening rates, demands, a jar, and finite pumped bursts. The outside
        // boundaries here are liquid entering from Create and a successful 15 R harvest every 12 s.
        for(int phase=0;phase<20;phase++){
            var supply=new ResonanceGrid();
            int[] rate={100,90,80,70,65,80,65,65,80,65,80};
            assertEquals(840,Arrays.stream(rate).sum());
            var runes=new RuneLogic[rate.length];
            Arrays.setAll(runes,i->new RuneLogic());
            Port output=new Port(0),blood=new Port(500);
            Port[] sides={output,null,null,null,null,blood};
            int waterIn=0,firstBlood=-1,changes=0,last=-1,paid=0,idle=0,fromBlood=0,afterRestore=0;
            int bloodBeforeReturn=0,whenFirstEnds=0;
            for(int t=0;t<=3600;t++){
                if(t==2200)bloodBeforeReturn=blood.value;
                if(t%20==0 && (t<400 || t>=2200))waterIn+=supply.fill(1,5,true);
                if(t%5==0){
                    var tx=supply.route(t,sides).orElse(null);
                    if(tx!=null){
                        assertEquals(0,tx.to());
                        if(last!=-1 && tx.from()!=last)changes++;
                        last=tx.from();
                        if(last==1 && firstBlood<0)whenFirstEnds=t;
                        if(last==5 && firstBlood<0){
                            firstBlood=t;
                            assertTrue(t>=whenFirstEnds+REST && output.value-tx.amount()<=LOW);
                        }
                        if(last==5)assertTrue(t<2200 && output.value<=HIGH);
                    }
                }
                int available=(t%20==phase)?Math.min(20,output.value):0;
                for(int i=0;i<rate.length;i++){
                    var r=runes[i];
                    int price=i==1?15:1;
                    int got=r.fill(Math.min(available,r.demand(price)));
                    available-=got;output.value-=got;
                    int before=r.power();r.listen(price,rate[i]);idle+=before-r.power();
                }
                if(t>240 && t%240==0){
                    assertEquals(RuneLogic.Result.FIRED,runes[1].receive(t,15,()->15));
                    paid+=15;
                    // Require turnover of more than every available buffered unit since the change.
                    if(last==5 && blood.taken>70)fromBlood++;
                    if(last==1 && t>2200)afterRestore++;
                }
                if(t%389==0){
                    supply=read(supply.save());
                    Arrays.setAll(runes,i->new RuneLogic(runes[i].save()));
                }
                int stored=output.value+supply.held(1)+supply.held(5);
                for(var rune:runes)stored+=rune.power();
                assertEquals(waterIn+blood.taken,stored+paid+idle);
            }
            assertEquals(2,changes);assertEquals(1,last);
            assertTrue(fromBlood>=2 && afterRestore>=2);
            assertEquals(bloodBeforeReturn,blood.value);assertEquals(0,blood.put+output.taken);
        }
    }
    @Test void badBalancesCannotCreateLiquid(){
        var s=grid.save();
        for(int n:new int[]{-1,121})assertThrows(IllegalArgumentException.class,()->read(
                new Saved(s.modes(),List.of(0,n,0,0,0,0),0,s.after(),0,0)));
        assertThrows(IllegalArgumentException.class,()->read(
                new Saved(s.modes(),List.of(1,0,0,0,0,0),0,s.after(),0,0)));
    }
    @Test void conservationWithInterruptedTransactionsReconfigurationAndReload(){
        var rng=new Random(35173);ports[2]=new Port(0);ports[3]=new Port(0);grid.set(3,AUX);
        int initial=altar.value,added=0,used=0;
        for(int tick=0;tick<100000;tick+=5){
            if(rng.nextBoolean())added+=grid.fill(2,rng.nextInt(7),true);
            if(rng.nextInt(8)==0){var at=ports[1+rng.nextInt(5)];int n=at.room(19);at.value+=n;added+=n;}
            if(rng.nextInt(10)==0)grid.set(1+rng.nextInt(5),Role.values()[rng.nextInt(6)]);
            if(rng.nextInt(7)==0)grid=read(grid.save());
            for(var p:ports){p.provided=rng.nextInt(21);p.real=rng.nextInt(21);}
            int n=Math.min(jar.value,rng.nextInt(17));jar.value-=n;used+=n;
            var movement=step(tick);
            if(movement!=null){
                assertTrue(grid.role(movement.to()).output());assertTrue(grid.role(movement.from()).input());
                assertTrue(movement.amount()>0 && movement.amount()<=SLICE);
            }
            int balance=0;
            for(int i=0;i<PORTS;i++){
                assertTrue(ports[i].value>=0 && ports[i].value<=ports[i].limit);
                balance+=ports[i].value+grid.held(i);
            }
            assertEquals(initial+added,used+balance);
        }
    }
}
