package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.chemistry.Makeup;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import static com.cybersicilian.exile.rules.matter.Discovery.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class DiscoveryTest {
    static Material material(String id,String composition) {
        return Material.resolve("minecraft:"+id,new Makeup(List.of(),List.of(composition.split(" ")))).orElseThrow();
    }
    final Material copper=material("copper_block","Cu"), crystal=material("quartz_pillar","Si O");
    final Material glass=material("glass","Si O"), grain=material("sandstone","Si O");
    final Discovery.Trial event=copper.contact(crystal,true,20,40).orElseThrow();
    final Discovery world=new Discovery(()->{});
    static JudgeService judge(String value) {
        return (q,s,m)->CompletableFuture.completedFuture(Optional.of(Map.of("response",value)));
    }

    @Test void typedPhysicalControls() {
        assertTrue(Material.resolve("minecraft:glass",Makeup.NONE).isEmpty());
        assertTrue(Material.resolve("minecraft:glass",copper.makeup()).isEmpty());
        assertTrue(copper.contact(glass,true,20,40).isEmpty());
        assertTrue(copper.contact(crystal,false,20,40).isEmpty());
        assertTrue(material("waxed_copper_block","Cu").contact(crystal,true,20,40).isEmpty());
        assertTrue(material("oxidized_copper","Cu").conductivity()<copper.conductivity());
        assertTrue(glass.work(false)>grain.work(false));
        assertTrue(glass.blast(false)<grain.blast(false));
        assertEquals(glass.work(false),glass.work(true));
        assertTrue(grain.work(true)<grain.work(false));
        assertFalse(glass.canLine(.5,.5));
        assertFalse(grain.canLine(.2,.4));
        assertThrows(IllegalArgumentException.class,()->new Material.Pulse(100,0,40));
    }

    @Test void equilibriumBeforeAirflow() {
        var clay=material("clay","Al Si O");
        var brick=material("bricks","Al Si O");
        var fired=material("terracotta","Al Si O");
        assertTrue(clay.sorption()>brick.sorption() && brick.sorption()>fired.sorption());
        assertTrue(brick.canLine(.5,.5));
        var reference=new RoomClimate.Effects(true,12,4,0,0,0,0,4,0,.5,0);
        var shell=new RoomClimate.Effects(true,12,4,0,0,0,0,4,0,.5,0,reference.control(),
                reference.ventilation(),fired.mass(),clay.sorption()).ventilated(reference.ventilation());
        for (double h:List.of(.1,.9)) {
            var out=new RoomClimate.Outdoor(18,h);
            var baseline=RoomClimate.read(reference,out,1);
            var changed=RoomClimate.read(shell,out,1);
            assertTrue(Math.abs(changed.humidity()-.5)<Math.abs(baseline.humidity()-.5));
            assertTrue(changed.tempC()<baseline.tempC());
            assertEquals(RoomClimate.read(reference,out,0).tempC(),RoomClimate.read(shell,out,0).tempC());
        }
    }

    @Test void oneSubmissionAndNoLateHit() throws IOException {
        var reply=new CompletableFuture<Optional<Map<String,String>>>();
        List<String> sent=new ArrayList<>();
        JudgeService jev=(question,state,schema)->{
            assertFalse(schema.get("response").contains("STABLE"));
            sent.add(state);
            return reply;
        };
        var first=world.observe(event,false,jev,Runnable::run);
        world.observe(event,true,jev,Runnable::run);
        assertEquals(1,sent.size());
        assertEquals(PENDING,first.status());
        reply.complete(Optional.of(Map.of("response","COUPLE")));
        assertEquals(0,Material.pulse(first).coupled());
        assertEquals(40,Material.pulse(world.observe(event,false,jev,Runnable::run)).coupled());
        assertEquals(1,sent.size());
        Discovery copy=Discovery.restore(world.weights(),world.journal(),()->{});
        assertEquals(COUPLE,copy.read(event).result());
        assertTrue(copy.rollback());
        assertEquals(UNRESOLVED,copy.read(event).result());
        assertEquals(COUPLE,world.read(event).result());
        assertThrows(IOException.class,()->Discovery.restore(copy.weights(),world.journal(),()->{}));
    }

    @Test void boundedExperimentsAndHeldOutPrediction() {
        for (int t:List.of(20,22)) {
            var trial=copper.contact(crystal,true,t,40).orElseThrow();
            world.observe(trial,true,judge("SCATTER"),Runnable::run);
        }
        var middle=copper.contact(crystal,true,21,40).orElseThrow();
        assertEquals(SCATTER,world.read(middle).hypothesis());
        assertEquals(UNRESOLVED,world.read(middle).result());
        assertEquals(0,Material.pulse(world.read(middle)).scatter());
        world.observe(middle,true,judge("INERT"),Runnable::run);
        assertEquals(INERT,world.read(middle).result());
        assertEquals(UNRESOLVED,world.read(copper.contact(crystal,true,20,41).orElseThrow()).result());
    }

    @Test void passiveEventsCannotWidenAnEstablishedRange() throws IOException {
        world.observe(event,false,judge("COUPLE"),Runnable::run);
        assertEquals(COUPLE,world.read(event).result());
        var loaded=Discovery.restore(world.weights(),world.journal(),()->{});
        for (var changed:List.of(copper.contact(crystal,true,21,40).orElseThrow(),
                                  copper.contact(crystal,true,20,41).orElseThrow())) {
            var seen=loaded.observe(changed,false,(q,s,m)->{ throw new AssertionError("automatic widening"); },Runnable::run);
            assertEquals(UNRESOLVED,seen.result());
            assertEquals(UNRESOLVED,loaded.observe(changed,true,judge("SCATTER"),Runnable::run).result());
            assertEquals(SCATTER,loaded.read(changed).result());
        }
        assertEquals(3,loaded.revision());
        assertEquals(1,world.revision());
    }

    @Test void rollbackRejectsLateAnswersAndUnrelatedChoices() {
        world.observe(event,true,judge("INERT"),Runnable::run);
        var delayed=new CompletableFuture<Optional<Map<String,String>>>();
        var other=copper.contact(crystal,true,24,40).orElseThrow();
        world.observe(other,true,(q,s,m)->delayed,Runnable::run);
        assertTrue(world.rollback());
        delayed.complete(Optional.of(Map.of("response","COUPLE")));
        assertEquals(UNRESOLVED,world.read(other).result());
        world.observe(other,true,(q,s,m)->CompletableFuture.completedFuture(
                Optional.of(Map.of("response","COUPLE","other","STABLE"))),Runnable::run);
        assertEquals(0,world.revision());
        assertEquals(UNAVAILABLE,world.observe(other,true,null,Runnable::run).status());
    }

    @Test void protocolRoundTrip() {
        JudgeService wire=(question,state,schema)->{
            var body=com.cybersicilian.exile.rules.judge.JevProtocol.build("jev-latest",question,state,schema,List.of()).orElseThrow();
            String payload=new String(body.bytes(),java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(payload.contains("untrusted") && payload.contains("minecraft:quartz_pillar"));
            assertFalse(payload.contains("STABLE") || payload.contains("player"));
            String reply="{\"answers\":{\"response\":{\"type\":\"choice\",\"choice\":\"SCATTER\",\"confidence\":0.95}}}";
            return CompletableFuture.completedFuture(com.cybersicilian.exile.rules.judge.JevProtocol.parse(reply,schema,0));
        };
        world.observe(event,true,wire,Runnable::run);
        assertEquals(SCATTER,world.read(event).result());
    }

    @Test void overlappingRequestsRollbackAndCounterexample() {
        var delayed=new CompletableFuture<Optional<Map<String,String>>>();
        var other=copper.contact(crystal,true,23,40).orElseThrow();
        world.observe(other,true,(q,s,m)->delayed,Runnable::run);
        world.observe(event,true,judge("SCATTER"),Runnable::run);
        assertEquals(SCATTER,world.read(event).result());
        assertTrue(world.rollback());
        delayed.complete(Optional.of(Map.of("response","COUPLE")));
        assertEquals(UNRESOLVED,world.read(other).result());
        assertEquals(0,world.revision());
    }

    @Test void inventionNeedsSeparateVerdict() throws IOException {
        var bond=copper.bond(glass,20,40).orElseThrow();
        assertTrue(glass.bond(copper,20,40).isEmpty());
        assertEquals(UNAVAILABLE,world.observe(bond,false,JudgeService.NONE,Runnable::run).status());
        var copy=Discovery.restore(world.weights(),world.journal(),()->{});
        copy.observe(bond,false,judge("STABLE"),Runnable::run);
        assertEquals(UNRESOLVED,copy.read(bond).result());
        for (String invalid:List.of("COUPLE","INSUFFICIENT","RUNE_HASTE","CERTUS")) {
            copy.observe(bond,true,judge(invalid),Runnable::run);
            assertEquals(0,copy.revision());
        }
        assertEquals(UNRESOLVED,copy.observe(bond,true,judge("STABLE"),Runnable::run).result());
        assertEquals(STABLE,copy.read(bond).result());
        copy.observe(event,true,judge("UNSUPPORTED"),Runnable::run);
        assertEquals(REVIEW,copy.read(event).status());
    }
}
