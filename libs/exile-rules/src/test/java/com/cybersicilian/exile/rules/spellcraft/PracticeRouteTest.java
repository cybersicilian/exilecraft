package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.scene.V3;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.SpellStudy.*;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Form.*;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Mod.*;

/** Neutral arithmetic plus a collision check for each named build. No generated game receipts. */
final class PracticeRouteTest {
    private static final String PROJ="ars_nouveau:glyph_projectile",HARM="ars_nouveau:glyph_harm";
    private static final class Range implements FlightField {
        private final boolean bank;
        private final List<Body> mobs;
        boolean hit;
        Range(boolean bank,double x){
            this.bank=bank;
            mobs=List.of(new Body(1,new V3(x,0,bank?-4:8),V3.ZERO,.30,.9,20,true,false));
        }
        public Contact wall(V3 a,V3 b){
            if(!bank || a.z()>=3 || b.z()<3)return null;
            return new Contact(-1,a.lerp(b,(3-a.z())/(b.z()-a.z())),new V3(0,0,-1));
        }
        public List<Body> nearby(V3 p,double radius){return mobs;}
        public boolean resolve(Contact c){hit|=!c.solid();return true;}
    }
    private static Function demonstrate(int circle,Flight.Form form,Flight.Mod... mods){
        var f=new Flight(form,Set.of(mods),FlightLook.PLAIN);
        assertEquals(circle,f.circle(Circles.ofSentence(1,0)));
        assertTrue(25+f.fee(25)<=100);
        for(double x:new double[]{0,.25,-.25,.5,-.5,1,-1,1.5,-1.5}){
            var range=new Range(f.has(BOUNCE),x);
            var path=new FlightPath(f,V3.ZERO,new V3(0,0,1),FlightPath.Glyphs.PLAIN);
            while(!path.done())path.step(range);
            if(!range.hit)continue;
            if(mods.length==0)assertTrue(path.demonstrated().isEmpty());
            else assertEquals(Optional.of(mods[0]),path.demonstrated());
            return new Function(PROJ,HARM,form,flight(path).orElse(null));
        }
        throw new AssertionError("No contact with "+f);
    }
    private static List<Function> functions(int circle){
        List<Function> rows=new ArrayList<>();
        switch(circle){
            case 1->{
                for(String id:List.of("firebolt","icicle","guiding_bolt","firecracker")){
                    assertEquals(1,Circles.ofNamed(0,Circles.upperHalf(1,1,2)));
                    rows.add(new Function("irons_spellbooks:cast","irons_spellbooks:"+id,BOLT,null));
                }
                rows.add(new Function(PROJ,HARM,BOLT,null));
                rows.add(new Function("ars_nouveau:glyph_touch",HARM,BOLT,null));
            }
            case 2->{
                for(var form:List.of(NEEDLE,COMET,DISC,SWARM,ORB,LANCE))rows.add(demonstrate(2,form));
                for(var mod:List.of(SPIRAL,ZIGZAG,WAVE,ACCELERATE))rows.add(demonstrate(2,BOLT,mod));
            }
            case 3->{
                for(var mod:List.of(SPIRAL,ZIGZAG,WAVE,ACCELERATE,GRAVITY,CORKSCREW,DECELERATE,
                        FAN,RING,HELIX,WALL,SCATTER,CONSTELLATION,BOUNCE))rows.add(demonstrate(3,SWARM,mod));
                rows.add(demonstrate(3,WISP,PULSE));
                rows.add(demonstrate(3,ORB,FRAGMENT));
            }
            default->throw new IllegalArgumentException();
        }
        return rows;
    }
    @Test void thirtyTwoFlightAndNamedFunctionsWithSixteenProvenOperations(){
        int arcana=0,channeling=0;
        var history=new Progress();
        var works=List.of(Work.POWERED_CAST,Work.DISTRIBUTION,Work.CONDUIT,Work.GATHER,
                Work.CLOSED_CIRCLE,Work.RELAY,Work.JOIN,Work.CONDITION);
        for(int circle=1;circle<=3;circle++){
            var rows=functions(circle);
            for(int n=0;n<(80<<(circle-1));n++){
                assertTrue(Circles.capAt(XpCurve.levelForXp(channeling))>=circle);
                assertTrue(Circles.capAt(XpCurve.levelForXp(arcana))>=circle);
                if(circle==1 && n==4){
                    assertEquals(10,XpCurve.levelForXp(arcana));
                    arcana+=81*15;
                    assertEquals(15,XpCurve.levelForXp(arcana));
                }
                var awards=new Attempt().resolve(new Evidence(circle,true,true,true,Result.FOUGHT,rows.get(n%rows.size())));
                for(var award:awards){
                    if(award.unique() && history.seen(award.first()))continue;
                    if(award.unique())history.first(award.first());
                    if(award.track()==Track.ARCANA)arcana+=award.amount();else channeling+=award.amount();
                }
            }
            // One commission in II, seven more in III. Reading all eight again pays no repeats.
            if(circle>1)for(var work:works.subList(0,circle==2?1:8)){
                var award=commission(work);
                if(history.seen(award.first()))continue;
                history.first(award.first());
                arcana+=award.amount();
            }
            arcana+=(200<<(circle-1));
            var restored=new Progress();
            history.firsts().forEach(restored::restoreFirst);
            assertEquals(history.firsts(),restored.firsts());
            history=restored;
            assertEquals(new int[]{0,3215,9315,29015}[circle],arcana);
            assertEquals(new int[]{0,1850,8500,27950}[circle],channeling);
            System.out.printf("After %d, Arcana %,d (level %d), Channeling %,d (level %d)%n",
                    circle,arcana,XpCurve.levelForXp(arcana),channeling,XpCurve.levelForXp(channeling));
        }
        assertEquals(32+16+8+3,history.firsts().size());
        assertEquals(37,XpCurve.levelForXp(arcana));
        assertEquals(37,XpCurve.levelForXp(channeling));
    }
    @Test void aReturningDiscIsNotABounceAndMultipleMotesDoNotProveAChain(){
        for(var f:List.of(new Flight(DISC,Set.of(BOUNCE),FlightLook.PLAIN),
                new Flight(SWARM,Set.of(CHAIN),FlightLook.PLAIN),
                new Flight(SWARM,Set.of(PIERCE),FlightLook.PLAIN),
                new Flight(ORB,Set.of(PULSE),FlightLook.PLAIN))){
            var range=new Range(false,0);
            var path=new FlightPath(f,V3.ZERO,new V3(0,0,1),FlightPath.Glyphs.PLAIN);
            while(!path.done())path.step(range);
            assertTrue(range.hit);
            assertTrue(path.demonstrated().isEmpty(),f.toString());
        }
    }
}
