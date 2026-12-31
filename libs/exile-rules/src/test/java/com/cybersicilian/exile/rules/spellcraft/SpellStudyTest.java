package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.scene.V3;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.SpellStudy.*;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Mod.*;

final class SpellStudyTest {
    static final class Learner {
        final Set<String> firsts=new HashSet<>();
        int writing,casting;
        void pay(List<Award> awards){
            for(var grant:awards)if(!grant.unique() || firsts.add(grant.first())){
                if(grant.track()==Track.ARCANA)writing+=grant.amount();
                else casting+=grant.amount();
            }
        }
    }
    static Function bolt(Flight.Form form,Logic logic){
        return new Function("ars_nouveau:glyph_projectile","ars_nouveau:glyph_harm",form,logic);
    }
    @Test void failurePreviewMachineAndMissHaveNoReceipts(){
        var one=new Attempt();var f=bolt(Flight.Form.BOLT,null);
        for(int flags=0;flags<7;flags++)
            assertTrue(one.resolve(new Evidence(1,(flags&1)>0,(flags&2)>0,(flags&4)>0,Result.FOUGHT,f)).isEmpty());
        for(int circle:new int[]{0,10})assertTrue(one.resolve(new Evidence(circle,true,true,true,Result.FOUGHT,f)).isEmpty());
        assertTrue(one.resolve(new Evidence(1,true,true,true,Result.NONE,f)).isEmpty());
        assertEquals(3,one.resolve(new Evidence(1,true,true,true,Result.HEALED,f)).size());
    }
    @Test void oneDrawTwelveRaysThreeEchoesAndReloadedFirsts(){
        var owner=new Learner();var draw=new Attempt();
        for(int n=0;n<12;n++)owner.pay(draw.resolve(new Evidence(3,true,true,true,Result.DEFEATED,bolt(Flight.Form.SHARD,null))));
        for(int n=0;n<3;n++)owner.pay(draw.resolve(new Evidence(1,true,true,true,Result.HEALED,bolt(Flight.Form.NEEDLE,Logic.LOOP))));
        assertEquals(310,owner.casting);assertEquals(600,owner.writing);
        var copy=new Learner();copy.firsts.addAll(owner.firsts);
        copy.pay(new Attempt().resolve(new Evidence(3,true,true,true,Result.FOUGHT,bolt(Flight.Form.SHARD,null))));
        copy.pay(List.of(challenge(Logic.LOOP),commission(Work.JOIN),commission(Work.JOIN)));
        assertEquals(60,copy.casting);assertEquals(1500,copy.writing);
        assertNotEquals(bolt(Flight.Form.COMET,null).key(),bolt(Flight.Form.DISC,null).key());
        assertThrows(IllegalArgumentException.class,()->new Function("Title","anything goes",Flight.Form.BOLT,null));
    }
    @Test void firedStrandsOnly(){
        var ward=new Weave.Strand(List.of(Weave.Ward.MONSTER),Weave.Vessel.AMBER,3,1);
        assertEquals(Logic.WARD,weave(ward,0,1).orElseThrow());
        assertEquals(Logic.FALLBACK,weave(ward,1,1).orElseThrow());
        assertEquals(Logic.LOOP,weave(ward,0,2).orElseThrow());
        assertTrue(weave(new Weave.Strand(List.of(),Weave.Vessel.AMBER,1,2),0,1).isEmpty());
    }
    private static Logic traced(Flight flight){
        var empty=new FlightField(){
            public Contact wall(V3 a,V3 b){return null;}
            public List<Body> nearby(V3 a,double r){return List.of();}
            public boolean resolve(Contact c){return false;}
        };
        var path=new FlightPath(flight,V3.ZERO,new V3(0,0,1),FlightPath.Glyphs.PLAIN);
        while(!path.done()){
            path.step(empty);
            var found=flight(path);
            if(found.isPresent())return found.get();
        }
        return null;
    }
    @Test void realTrajectoriesExposeThirteenDistinctChallengesBeforeCircleFour(){
        var all=EnumSet.noneOf(Logic.class);
        for(var m:List.of(SPIRAL,ZIGZAG,WAVE,CORKSCREW,GRAVITY,ACCELERATE,DECELERATE,
                FAN,RING,HELIX,WALL,SCATTER,CONSTELLATION)){
            var flight=new Flight(Flight.Form.SWARM,Set.of(m),FlightLook.PLAIN);
            assertEquals(3,flight.circle(1));assertTrue(all.add(traced(flight)));
        }
        assertEquals(13,all.size());
        assertNotNull(traced(new Flight(Flight.Form.WISP,Set.of(PULSE),FlightLook.PLAIN)));
        assertNull(traced(new Flight(Flight.Form.BOLT,Set.of(CHAIN),FlightLook.PLAIN)));
        assertNull(traced(new Flight(Flight.Form.BOLT,Set.of(BOUNCE),FlightLook.PLAIN)));
    }
    @Test void compareThreeNeutralPhasesWithActualCurve(){
        var learner=new Learner();
        int[] runs={80,160,320},newFunctions={6,10,16},challenges={0,4,12},works={0,1,7};
        int[] arcana={2000,8100,27800},channel={1850,8500,27950},levels={13,25,37};
        int[] expected={1833,7842,27473};
        int logics=0,commissioned=0,word=0;
        for(int phase=0;phase<3;phase++){
            int circle=phase+1;
            assertEquals(circle,Circles.capAt(XpCurve.levelForXp(learner.casting)));
            learner.writing+=100*(2<<phase);
            for(int n=0;n<runs[phase];n++){
                if(n<newFunctions[phase])word++;
                var key=new Function("test:method","test:effect_"+word,Flight.Form.BOLT,null);
                learner.pay(new Attempt().resolve(new Evidence(circle,true,true,true,Result.FOUGHT,key)));
            }
            for(int n=0;n<challenges[phase];n++)learner.pay(List.of(challenge(Logic.values()[logics++])));
            for(int n=0;n<works[phase];n++)learner.pay(List.of(commission(Work.values()[commissioned++])));
            assertEquals(expected[phase],XpCurve.xpForLevel(levels[phase]));
            assertEquals(arcana[phase],learner.writing);
            assertEquals(channel[phase],learner.casting);
            assertEquals(levels[phase],XpCurve.levelForXp(learner.writing));
            assertEquals(levels[phase],XpCurve.levelForXp(learner.casting));
            System.out.printf("Level %d: writing %,d casting %,d threshold %,d%n",levels[phase],
                    learner.writing,learner.casting,expected[phase]);
        }
        assertEquals(10,XpCurve.levelForXp(1200));
        assertEquals(15,XpCurve.levelForXp(1200+81*15));
        assertEquals(37,XpCurve.levelForXp(learner.writing+81*15));
    }
}
