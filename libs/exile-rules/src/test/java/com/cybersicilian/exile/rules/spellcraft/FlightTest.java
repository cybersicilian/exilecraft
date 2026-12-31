package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.Flight.*;
import com.cybersicilian.exile.rules.spellcraft.FlightField.*;
import com.cybersicilian.exile.rules.spellcraft.FlightPath.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Mod.*;
import static com.cybersicilian.exile.rules.spellcraft.FlightRange.Target.*;

final class FlightTest {
    private static final Flight PLAIN=Flight.DEFAULT;
    private static final V3 ZERO=FlightRange.ORIGIN, FORWARD=FlightRange.AIM;
    private record Run(List<Trace> strokes,List<Contact> results,int time,int hit) {}
    private static Run run(Flight f,FlightRange.Target target,int distance) {
        var range=new FlightRange(f,Glyphs.PLAIN,distance,target);
        List<Trace> strokes=new ArrayList<>();
        while (!range.done()) {
            var frame=range.step();
            assertTrue(frame.size()<=64);
            assertTrue(range.age()<=FlightPath.LIFE);
            assertTrue(range.results().size()<=FlightPath.MAX_HITS);
            for (var t:frame) {
                assertTrue(Double.isFinite(t.from().length()+t.to().length()));
                assertTrue(t.lane()>=0 && t.lane()<FlightPath.MAX_PATHS);
            }
            strokes.addAll(frame);
        }
        return new Run(strokes,range.results(),range.age(),range.lastHit());
    }

    @Test void eachExampleHasADamagingOrUtilityImpactAtThePracticeMark() {
        assertEquals(6,FlightExample.values().length);
        for (var e:FlightExample.values()) {
            var r=run(e.flight,DUMMY,10);
            assertTrue(r.hit()>0,e.title);
            assertTrue(e.flight.fee(45)>0);
            assertTrue(e.flight.circle(1)>1);
            assertEquals(e.flight,Flight.decode(e.flight.encode()).orElseThrow());
            assertEquals(8,e.flight.look().due(FlightLook.PLAIN).size());
            assertTrue(FlightStock.bill(PLAIN,e.flight).size()>=8);
            assertEquals(r,run(e.flight,DUMMY,10));
        }
    }
    @Test void allFormsAndModPairsAreBounded() {
        assertEquals(13,Form.values().length);
        assertEquals(30,Mod.values().length);
        for (var form:Form.values()) {
            var f=PLAIN.choose(form);
            assertTrue(run(f,DUMMY,10).hit>0,form.name());
            for (var m:Mod.values()) for (var mode:FlightRange.Target.values()) {
                var a=f.toggle(m);
                var b=Flight.decode(a.encode()).orElseThrow();
                assertEquals(a,b);
                assertEquals(f,a.toggle(m));
                assertTrue(a.fee(45)>0);
                run(a,mode,10);
            }
        }
        for (var a:Mod.values()) for (var b:Mod.values()) {
            var f=PLAIN.toggle(a).toggle(b);
            assertEquals(f,Flight.decode(f.encode()).orElseThrow());
            run(f,GROUP,10);
        }
    }
    @Test void glyphAndFormModifiersStackWithoutRecursiveLaneMultiplication() {
        var f=PLAIN.choose(Form.SWARM).toggle(CONSTELLATION).toggle(FRAGMENT).toggle(PIERCE)
                .toggle(CHAIN).toggle(PULSE).toggle(HOMING).toggle(FUSE).toggle(ORBIT);
        assertThrows(IllegalArgumentException.class,()->f.toggle(BOUNCE));
        var glyphs=new Glyphs(99,99,99,Double.NaN,true);
        assertEquals(1,glyphs.speed());
        assertEquals(4,glyphs.split());
        var range=new FlightRange(f,glyphs,10,GROUP);
        Set<Integer> lanes=new HashSet<>();
        while (!range.done()) {
            var frame=range.step();
            for (var t:frame) lanes.add(t.lane());
            assertTrue(frame.size()<=64);
            if (range.age()==1) assertEquals(8,lanes.size());
        }
        assertTrue(lanes.size()<=FlightPath.MAX_PATHS);
        assertTrue(range.results().size()<=FlightPath.MAX_HITS);
        assertEquals(Integer.MAX_VALUE,f.fee(Integer.MAX_VALUE));
        assertEquals(Circles.MAX,f.circle(9));
    }
    @Test void conflictingKnobsSwitchInEditorAndFailOnTheWire() {
        for (var pair:List.of(List.of(BOUNCE,STICK),List.of(DRILL,BOUNCE),List.of(ACCELERATE,DECELERATE),
                List.of(RETURN,BOOMERANG),List.of(FAN,RING),List.of(CORKSCREW,SPIRAL))) {
            var next=PLAIN.toggle(pair.getFirst()).toggle(pair.getLast());
            assertEquals(Set.of(pair.getLast()),next.mods());
            assertThrows(IllegalArgumentException.class,()->new Flight(Form.BOLT,Set.copyOf(pair),FlightLook.PLAIN));
        }
        for (String code:List.of("","F0","F1A80000000AAAAAAAZ","F1Ac0000000AAAAAAAA","F1A00000000AAAAAAAA"))
            assertTrue(Flight.decode(code).isEmpty());
        assertTrue(Flight.decode(null).isEmpty());
    }

    @Test void changedLooksNeedActualIngredientsButNeverChangeMotionOrResonance() {
        var f=FlightExample.THUNDERLOOM.flight.finish(FlightLook.PLAIN);
        for (int i=0;i<8;i++) {
            var values=f.look().choices().get(i).getDeclaringClass().getEnumConstants();
            for (int j=1;j<values.length;j++) {
                var changed=f.finish(f.look().with(i,j));
                assertEquals(1,FlightStock.bill(f,changed).size());
                assertTrue(FlightStock.bill(changed,f).isEmpty());
                assertTrue(FlightStock.bill(changed,changed).isEmpty());
                assertEquals(f.fee(67),changed.fee(67));
                assertEquals(f.circle(1),changed.circle(1));
                assertEquals(run(f,GROUP,10),run(changed,GROUP,10));
                assertEquals(changed,Flight.decode(changed.encode()).orElseThrow());
                var p=new FlightProgram(FlightProgram.example(FlightExample.THUNDERLOOM).page(),changed);
                assertEquals(p,FlightProgram.recall(p.inscription(false)).orElseThrow());
            }
        }
        assertEquals(0,PLAIN.finish(FlightExample.DRAGONFLY.flight.look()).fee(90));
        assertEquals(1,PLAIN.finish(FlightExample.DRAGONFLY.flight.look()).circle(1));
        assertEquals(List.of("minecraft:spider_eye"),FlightStock.bill(PLAIN,PLAIN.toggle(POISON)));
    }
    @Test void stockPlanningIsAllOrNothingEvenWhenTwoSettingsUseTheSameItem() {
        var two=PLAIN.finish(FlightLook.PLAIN.with(4,1).with(5,1));
        var bill=FlightStock.bill(PLAIN,two);
        assertEquals(List.of("minecraft:white_dye","minecraft:white_dye"),bill);
        var ids=List.of("minecraft:white_dye","minecraft:black_dye","minecraft:white_dye");
        int[] inventory={1,64,0};
        assertNull(FlightStock.pick(bill,inventory,ids));
        assertArrayEquals(new int[]{1,64,0},inventory);
        int[] picks=FlightStock.pick(bill,new int[]{1,64,1},ids);
        Arrays.sort(picks);
        assertArrayEquals(new int[]{0,2},picks);
        assertArrayEquals(new int[]{0,0},FlightStock.pick(bill,new int[]{2,64,0},ids));
        assertEquals(0,FlightStock.pick(List.of(),inventory,ids).length);
    }
    @Test void coverTargetsAndTimingMatter() {
        assertTrue(run(PLAIN.choose(Form.NEEDLE),DUMMY,10).hit<run(PLAIN,DUMMY,10).hit);
        assertTrue(run(PLAIN.toggle(ACCELERATE),DUMMY,10).hit<run(PLAIN,DUMMY,10).hit);
        assertTrue(run(PLAIN.toggle(DECELERATE),DUMMY,10).hit>run(PLAIN,DUMMY,10).hit);
        assertTrue(run(PLAIN,DUMMY,24).hit>run(PLAIN,DUMMY,10).hit);
        assertEquals(-1,run(PLAIN, COVER,10).hit);
        assertTrue(run(PLAIN.choose(Form.SERPENT),COVER,10).hit>0);
        assertTrue(run(PLAIN.choose(Form.SWARM).toggle(AVOID_ALLIES),GROUP,10).results.stream().noneMatch(h -> h.id()==2));
        assertEquals(1,run(PLAIN.toggle(SEEK_WEAKEST),GROUP,10).results.getFirst().id());
        assertTrue(run(PLAIN.toggle(INTERCEPT),MOVING,10).hit>0);
        assertTrue(run(PLAIN.choose(Form.DISC),DUMMY,10).strokes.stream().anyMatch(t -> t.mark()==Mark.TURN));
        assertTrue(run(PLAIN.choose(Form.LANCE),DUMMY,10).strokes.stream().anyMatch(t -> t.mark()==Mark.BEAM));
        assertTrue(run(PLAIN.choose(Form.ORB),DUMMY,10).strokes.stream().anyMatch(t -> t.mark()==Mark.BEAT));
        assertTrue(run(FlightExample.FIREWORKS.flight,DUMMY,10).strokes.stream().mapToInt(Trace::lane).max().orElseThrow()>=6);
        assertEquals(3,run(PLAIN.toggle(DRILL),COVER,10).results.size());
    }
    @Test void theMineWaitsForARealTargetAndTheOrbPersistsAfterContact() {
        var mine=PLAIN.choose(Form.MINE);
        var far=new FlightRange(mine,Glyphs.PLAIN,14,DUMMY);
        var original=far.bodies();
        while(!far.done()) far.step();
        assertEquals(original,far.bodies());
        assertTrue(far.results().isEmpty());
        assertEquals(FlightPath.LIFE,far.age());
        assertTrue(run(mine,DUMMY,10).hit>0);
        var orb=run(PLAIN.choose(Form.ORB),DUMMY,10);
        assertTrue(orb.time>orb.hit);
        assertEquals(1,orb.results.stream().filter(hit -> !hit.solid()).count());
    }

    @Test void deniedImpactCannotStartAnotherEffectOrChild() {
        int[] asked={0};
        FlightField blocked=new FlightField() {
            public List<Body> nearby(V3 p,double r) { return List.of(); }
            public Contact wall(V3 a,V3 b) { return new Contact(-1,a.lerp(b,.5),new V3(0,0,-1)); }
            public boolean resolve(Contact contact) { asked[0]++; return false; }
        };
        var path=new FlightPath(FlightExample.FIREWORKS.flight,ZERO,FORWARD,Glyphs.PLAIN);
        var frame=path.step(blocked);
        assertEquals(1,asked[0]); assertEquals(0,path.hits()); assertTrue(path.done());
        assertTrue(frame.stream().allMatch(t -> t.mark()==Mark.TRAVEL));
        assertTrue(path.step(blocked).isEmpty());
    }

    @Test void geometryIsFiniteAndDependsOnTheSelectedSilhouette() {
        class Pen implements FlightArt.Pen {
            final List<Integer> result=new ArrayList<>();
            public V3 right() { return new V3(1,0,0); }
            public V3 up() { return new V3(0,1,0); }
            public void line(V3 a,V3 b,double w,int color) {
                assertTrue(Double.isFinite(a.length()+b.length()+w) && w>0);
                result.add(Objects.hash(a,b,w,color));
            }
        }
        var trace=new Trace(0,ZERO,ZERO.add(FORWARD),Mark.TRAVEL);
        Set<List<Integer>> kinds=new HashSet<>();
        for (var f:Form.values()) {
            var pen=new Pen();
            var plan=PLAIN.choose(f);
            FlightArt.draw(pen,plan,trace,3,.5);
            assertFalse(pen.result.isEmpty());
            kinds.add(pen.result);
        }
        assertEquals(Form.values().length,kinds.size());
        for (var ex:FlightExample.values()) {
            var pen=new Pen();
            var shot=run(ex.flight,DUMMY,10);
            for (var s:shot.strokes) for (double t:new double[]{0,.8,4,8.5})
                FlightArt.draw(pen,ex.flight,s,4,t);
            assertFalse(pen.result.isEmpty());
        }
    }
}
