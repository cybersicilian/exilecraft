package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.chemistry.*;
import com.cybersicilian.exile.rules.judge.JevProtocol;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import static com.cybersicilian.exile.rules.matter.Discovery.Status.*;

class LaboratoryTest {
    final Lot metal=new Lot("minecraft:iron_ingot",Phase.ITEM,Makeup.of(List.of(),List.of("Fe")),0,"metal");
    final Lot clay=new Lot("minecraft:brick",Phase.ITEM,Makeup.of(List.of(),List.of("Al","Si","O")),1,"brick");
    final Setup heat=new Setup(Method.FIRE,1100,48,1,"overworld,air0","ceramic","none","none",5,0);
    final Run run=new Run(metal,1,clay,2,heat);
    final Discovery d=new Discovery(()->{});
    final Discovery.Trial t=run.trial();
    static JudgeService answer(String value,String kind) {
        return (q,data,fields)->{
            assertEquals("material_interaction_v1",q);
            assertTrue(data.contains("minecraft:iron_ingot"));
            assertFalse(data.contains("author"));
            assertTrue(fields.get("finding").contains("TECHNIQUE"));
            assertFalse(fields.get("response").contains("COUPLE"));
            var body=JevProtocol.build("jev-latest",q,data,fields,List.of()).orElseThrow();
            assertTrue(new String(body.bytes(),java.nio.charset.StandardCharsets.UTF_8).contains("Classify only"));
            return CompletableFuture.completedFuture(Optional.of(Map.of("response",value,"finding",kind)));
        };
    }
    @Test void priorEvidenceDoesNotManufacture() throws Exception {
        var judge=answer("STABLE","INVENTION");
        assertEquals(REPEAT,d.observe(t,true,judge,Runnable::run).status());
        assertEquals(0,d.revision());
        var pending=Discovery.restore(d.weights(),d.journal(),()->{});
        assertEquals(REPEAT,pending.read(t).status());
        assertEquals(UNRESOLVED,pending.observe(t,true,judge,Runnable::run).result());
        assertEquals(STABLE,pending.read(t).result());
        var saved=Discovery.restore(pending.weights(),pending.journal(),()->{});
        assertEquals(Discovery.Finding.INVENTION,saved.finding(t).orElseThrow());
        assertEquals(STABLE,WorldWeights.load(saved.weights()).forward(t.input()));
        assertEquals(STABLE,saved.observe(t,true,JudgeService.NONE,Runnable::run).result());
        assertEquals(1,saved.revision());
        assertEquals(UNRESOLVED,d.read(t).result());
        assertTrue(saved.rollback());
        assertEquals(UNRESOLVED,saved.read(t).result());
        assertTrue(saved.finding(t).isEmpty());
    }
    @Test void orderDoseAndExposureNeverInterpolate() throws Exception {
        var judge=answer("STABLE","INVENTION");
        d.observe(t,true,judge,Runnable::run);
        d.observe(t,true,judge,Runnable::run);
        for (var v:List.of(new Run(clay,2,metal,1,heat),new Run(metal,2,clay,1,heat),
                new Run(metal,1,clay,2,new Setup(Method.FIRE,1100,48,2,"overworld,air0","ceramic","none","none",5,0)),
                new Run(metal,1,clay,2,new Setup(Method.FIRE,1100,48,1,"overworld,air0","ceramic","none","none",15,0)))) {
            assertEquals(STABLE,d.read(v.trial()).hypothesis());
            assertEquals(UNRESOLVED,d.read(v.trial()).result());
        }
        assertEquals(UNRESOLVED,WorldWeights.load(d.weights()).forward(t.input().at(1101)));
        assertThrows(IllegalArgumentException.class,()->new Run(metal,5,clay,1,heat));
    }
    @Test void incompleteAndContradictoryFindingsCannotTrain() {
        d.observe(t,true,JudgeService.NONE,Runnable::run);
        d.observe(t,true,JudgeService.NONE,Runnable::run);
        assertEquals(UNAVAILABLE,d.read(t).status());
        d.observe(t,true,answer("STABLE","INSUFFICIENT"),Runnable::run);
        d.observe(t,true,answer("COUPLE","TECHNIQUE"),Runnable::run);
        d.observe(t,true,answer("STABLE","CONTRADICTION"),Runnable::run);
        assertEquals(REVIEW,d.read(t).status());
        d.observe(t,true,answer("STABLE","INVENTION"),Runnable::run);
        assertEquals(0,d.revision());
    }
    @Test void nativeControlsAndElementFamilies() {
        assertEquals(127,Periodic.symbols().size());
        assertTrue(Periodic.of("Xx").isEmpty());
        assertEquals(Periodic.of("Na"),Periodic.of("K"));
        assertNotEquals(Periodic.of("U235"),Periodic.of("U238"));
        assertNotEquals(Periodic.of("Rs"),Periodic.of("Nl"));
        assertTrue(metal.assay().contains("RUSTS"));
        assertEquals(Corrosion.Kind.RESISTS,Corrosion.of(List.of("Fe","Cr")));
        assertEquals(0,Hydroactive.chancePerSecond(3,Hydroactive.Wet.DRY));
        assertEquals(1,Hydroactive.chancePerSecond(3,Hydroactive.Wet.WATER));
        assertEquals(Material.Form.REFRACTORY,run.proposal().form());
        assertTrue(run.proposal().material("test").canLine(.7,.2));
    }
    @Test void phaseControlRetainsSolids() {
        var original=run.proposal();
        var powder=original.change(Change.GRIND,false,false,false).orElseThrow();
        assertTrue(powder.change(Change.DISSOLVE,false,true,false).isEmpty());
        var solution=powder.change(Change.DISSOLVE,false,true,true).orElseThrow();
        assertTrue(solution.change(Change.EVAPORATE,true,false,false).isEmpty());
        var gas=solution.change(Change.EVAPORATE,true,true,false).orElseThrow();
        var liquid=gas.change(Change.CONDENSE,false,true,false).orElseThrow();
        assertEquals(original.elements(),liquid.elements());
        var melt=powder.change(Change.MELT,true,true,false).orElseThrow();
        assertEquals(original,melt.change(Change.CAST,false,true,false).orElseThrow());
    }
    @Test void noTraceSeparationOutsideTheEnd() {
        var pearl=new Lot("minecraft:ender_pearl",Phase.ITEM,Makeup.of(List.of(),List.of("Nl","Ca","C","O")),0,"stock");
        var dust=new Lot("exile_core:prismium_dust",Phase.POWDER,Makeup.of(List.of(),List.of("Px")),1,"stock");
        var end=new Setup(Method.SEPARATE,20,30,2,"minecraft:the_end,air0","glass","none","none",5,2);
        assertEquals(List.of("Ve"),new Run(pearl,1,dust,1,end).proposal().elements());
        var ordinary=new Setup(Method.SEPARATE,20,30,2,"overworld,air0","glass","none","none",5,2);
        assertThrows(IllegalArgumentException.class,()->new Run(pearl,1,dust,1,ordinary).trial());
    }
}
