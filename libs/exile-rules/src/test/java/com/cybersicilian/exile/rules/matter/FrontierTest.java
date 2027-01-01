package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile.rules.matter.ResearchAgreements.*;
import com.cybersicilian.exile.rules.matter.SpecimenProcesses.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.Response.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class FrontierTest {
    final Member a=new Member(UUID.randomUUID(),"Pike"), b=new Member(UUID.randomUUID(),"Birch"),
            c=new Member(UUID.randomUUID(),"Oak");
    final ResearchAgreements book=new ResearchAgreements(List.of(),()->{});
    final Setup setup=new Setup(Method.SEPARATE,24,45,2,"minecraft:overworld,air0","glass","none","none",5,2);
    final Lot trace=new Lot("sample:"+UUID.randomUUID(),Phase.MAGIC,Makeup.of(List.of(),List.of("Ve")),1,"CRYSTAL");
    final Lot iron=new Lot("minecraft:iron_ingot",Phase.ITEM,Makeup.of(List.of(),List.of("Fe")),1,"stock");
    final Product block=new Product(List.of("Fe","Si","Al","O"),Material.Form.REFRACTORY,Phase.BLOCK,2);

    @Test void everySeriesIsReversibleAndDisjoint() {
        var symbols=new HashSet<>(Periodic.symbols());
        int made=0;
        for (var seed:Periodic.symbols()) for (int n=1;n<=4;n++) {
            var line=SpectralSeries.candidate(seed,n);
            if (line.isEmpty()) continue;
            var l=line.get();
            assertTrue(symbols.add(l.symbol()));
            assertEquals(line,SpectralSeries.decode(l.symbol()));
            assertEquals(l.family(),Periodic.of(l.symbol()).orElseThrow());
            assertEquals(Periodic.of(seed).orElseThrow().bonds(),l.family().bonds());
            new Product(List.of(l.symbol()),Material.Form.CRYSTAL,Phase.MAGIC,1);
            made++;
        }
        assertTrue(made>400);
        for (String bad:List.of("Qf0","Qf01","Qf999","Qf0001","Qf19","Q","Ve","Cu"))
            assertTrue(SpectralSeries.decode(bad).isEmpty());
        assertTrue(SpectralSeries.candidate("He",1).isEmpty());
    }

    @Test void onlyApprovedLineReplaysAndItCanBecomeStock() throws Exception {
        Run low=new Run(trace,1,iron,1,setup), high=new Run(trace,1,iron,4,setup);
        var first=low.proposal();
        var l=Periodic.of(first.elements().getFirst()).orElseThrow();
        var h=Periodic.of(high.proposal().elements().getFirst()).orElseThrow();
        assertEquals(l.name(),h.name());
        assertTrue(l.stability()<h.stability());
        var judge=LaboratoryTest.answer("STABLE","SUBSTANCE");
        var d=new Discovery(()->{});
        d.observe(low.trial(),true,judge,Runnable::run);
        assertEquals(UNRESOLVED,d.read(low.trial()).result());
        d.observe(low.trial(),true,judge,Runnable::run);
        var copy=Discovery.restore(d.weights(),d.journal(),()->{});
        assertEquals(STABLE,copy.read(low.trial()).result());
        assertEquals(UNRESOLVED,copy.read(high.trial()).result());
        assertEquals(UNRESOLVED,new Discovery(()->{}).read(low.trial()).result());
        var isolate=new Lot("sample:"+UUID.randomUUID(),Phase.MAGIC,Makeup.of(List.of(),first.elements()),1,"CRYSTAL");
        var mix=new Setup(Method.MIX,24,45,1,"air","open","none","none",1,0);
        var compound=new Run(isolate,1,iron,1,mix);
        assertEquals(List.of(first.elements().getFirst(),"Fe"),compound.proposal().elements());
        assertEquals(UNRESOLVED,copy.read(compound.trial()).result());
        assertTrue(copy.rollback());
        assertEquals(UNRESOLVED,copy.read(low.trial()).result());
    }

    @Test void ordinaryGoodsAndMixedSeedsCannotGenerateLines() {
        assertThrows(IllegalArgumentException.class,()->new Run(iron,1,trace,1,setup).trial());
        assertThrows(IllegalArgumentException.class,()->new Run(trace,2,iron,1,setup).trial());
        var mixed=new Lot("minecraft:brick",Phase.ITEM,Makeup.of(List.of(),List.of("Al","Si")),0,"stock");
        assertThrows(IllegalArgumentException.class,()->new Run(trace,1,mixed,1,setup).trial());
    }

    private Product process(Product p,Station station,Conditions env) {
        var plan=SpecimenProcesses.plan(p,station,env).orElseThrow();
        assertEquals(p.elements(),plan.output().elements());
        assertEquals(p.grade(),plan.output().grade());
        assertEquals(p.form(),plan.output().form());
        assertEquals(station==Station.TUB,plan.spendsWater());
        assertEquals(station==Station.CELL,plan.spendsPulse());
        return plan.output();
    }
    @Test void machinesPreserveStockAndRejectMissingServices() {
        var dry=Conditions.COLD;
        var fire=new Conditions(1400,false,false);
        var blaze=new Conditions(1700,false,false);
        var powder=process(block,Station.MILL,dry);
        assertTrue(SpecimenProcesses.plan(powder,Station.MILL,dry).isEmpty());
        assertTrue(SpecimenProcesses.plan(powder,Station.SINTER,blaze).isEmpty());
        assertEquals(block,process(powder,Station.SINTER,new Conditions(1700,false,true)));
        assertTrue(SpecimenProcesses.plan(powder,Station.TUB,dry).isEmpty());
        var solution=process(powder,Station.TUB,new Conditions(0,true,false));
        assertTrue(SpecimenProcesses.plan(solution,Station.CELL,dry).isEmpty());
        var vapor=process(solution,Station.CELL,new Conditions(0,false,true));
        assertEquals(vapor,process(solution,Station.RETORT,fire));
        assertEquals(Phase.LIQUID,process(vapor,Station.RETORT,dry).phase());
        for (var station:List.of(Station.HEARTH,Station.CUPEL,Station.FOUNDRY)) {
            assertTrue(SpecimenProcesses.plan(powder,station,fire).isEmpty());
            var melt=process(powder,station,blaze);
            assertEquals(block,process(melt,Station.PRESS,dry));
            assertEquals(block,process(melt,Station.CUPEL,dry));
            assertTrue(SpecimenProcesses.plan(melt,Station.CUPEL,fire).isEmpty());
        }
    }
    @Test void noStationGeneratesStockFromAnUnsupportedPhase() {
        for (var station:Station.values()) for (var phase:List.of(Phase.MAGIC,Phase.PART)) {
            var sample=new Product(List.of("Ve"),Material.Form.CRYSTAL,phase,1);
            assertTrue(SpecimenProcesses.plan(sample,station,new Conditions(2200,true,true)).isEmpty());
        }
    }

    @Test void bilateralFutureOnlyExpiryAndMultipleCharacters() {
        var invitation=book.offer(a,b,1).orElseThrow();
        assertTrue(book.offer(b,a,2).isEmpty());
        assertTrue(book.sign(c.id(),invitation.id(),2).isEmpty());
        assertTrue(book.sign(a.id(),invitation.id(),2).isEmpty());
        var before=book.active(a.id(),2);
        var signed=book.sign(b.id(),invitation.id(),3).orElseThrow();
        assertTrue(book.recipients(a.id(),before,4).isEmpty());
        var linked=book.active(a.id(),4);
        assertTrue(book.sign(b.id(),invitation.id(),4).isEmpty());
        assertTrue(book.end(c.id(),signed.id(),5).isEmpty());
        var restored=new ResearchAgreements(book.snapshot(),()->{});
        assertEquals(List.of(b),restored.recipients(a.id(),linked,6));
        assertEquals(List.of(a),restored.recipients(b.id(),linked,6));
        assertTrue(restored.recipients(c.id(),linked,6).isEmpty());
        assertTrue(restored.recipients(a.id(),linked,signed.until()).isEmpty());
    }

    @Test void revocationAndRenewalCannotReleaseAnInFlightReport() {
        var first=book.offer(a,b,0).orElseThrow();
        book.sign(b.id(),first.id(),1).orElseThrow();
        var started=book.active(a.id(),2);
        book.end(a.id(),first.id(),3).orElseThrow();
        var next=book.offer(a,b,4).orElseThrow();
        book.sign(b.id(),next.id(),5).orElseThrow();
        assertTrue(book.recipients(a.id(),started,6).isEmpty());
        assertFalse(book.end(b.id(),first.id(),7).isPresent());
        assertTrue(book.end(b.id(),next.id(),8).isPresent());
        assertThrows(IllegalArgumentException.class,()->new ResearchAgreements(List.of(first,next),()->{}));
    }

    @Test void staleOffersAndIndirectPartnersStayPrivate() {
        var stale=book.offer(a,b,0).orElseThrow();
        assertTrue(book.sign(b.id(),stale.id(),stale.until()).isEmpty());
        long now=stale.until()+1;
        book.sign(b.id(),book.offer(a,b,now).orElseThrow().id(),now).orElseThrow();
        book.sign(c.id(),book.offer(b,c,now).orElseThrow().id(),now).orElseThrow();
        assertEquals(List.of(b),book.recipients(a.id(),book.active(a.id(),now),now));
    }

    @Test void aWatcherMustStayAndNeverReadsTheMethodOrVerdict() {
        var run=new Run(trace,1,iron,2,setup);
        var watch=new TrialWatch();
        watch.observe(true,List.of());
        var notes=watch.finish(run).orElseThrow().notes();
        assertTrue(notes.contains("iron_ingot") && notes.contains("SEPARATE"));
        assertFalse(notes.contains("glass") || notes.contains("overworld") || notes.contains("STABLE"));
        assertTrue(watch.finish(run).isEmpty());
        var lost=new TrialWatch();
        assertFalse(lost.observe(false,List.of()));
        assertFalse(lost.observe(true,List.of()));
        assertTrue(lost.finish(run).isEmpty());
    }

    @Test void earlierWitnessesSurviveUntilTheAttemptEnds() {
        var watch=new TrialWatch();
        watch.observe(true,List.of(a.id(),b.id()));
        watch.observe(true,List.of(a.id()));
        watch.observe(true,List.of());
        var result=watch.finish(new Run(trace,1,iron,3,setup)).orElseThrow();
        assertTrue(result.caught());
        assertEquals(List.of(a.id(),b.id()),result.witnesses());
        assertEquals("",result.notes());
    }

    @Test void generatedCrystalCanConductButStillNeedsASeparateRuling() {
        var crystal=new Run(trace,1,iron,2,setup).proposal().material("exile_core:lab_specimen");
        var receiver=new Product(List.of("Si","O"),Material.Form.CRYSTAL,Phase.BLOCK,1).material("minecraft:quartz_pillar");
        assertEquals(0,receiver.conductivity());
        assertTrue(crystal.conductivity()>=.5);
        var contact=crystal.contact(receiver,true,21,40).orElseThrow();
        assertEquals(UNRESOLVED,new Discovery(()->{}).read(contact).result());
        assertTrue(crystal.contact(receiver,false,21,40).isEmpty());
    }
}
