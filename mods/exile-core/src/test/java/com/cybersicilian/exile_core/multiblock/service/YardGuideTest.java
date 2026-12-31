package com.cybersicilian.exile_core.multiblock.service;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.BlockChoices;
import com.cybersicilian.exile_core.multiblock.service.YardGuide.Spot;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

final class YardGuideTest {
    private static final ResourceLocation HOST = ResourceLocation.parse("exile_core:machine_shop");
    private static final ResourceLocation LOW = ResourceLocation.parse("minecraft:copper_block");
    private static final ResourceLocation HIGH = ResourceLocation.parse("minecraft:iron_block");
    private static final BlockChoices METAL = new BlockChoices(List.of(LOW,HIGH));
    private static final ServiceYards.Cell FOOT = new ServiceYards.Cell(0,0,1,METAL,"E");
    private static final ServiceYards.Cell END = new ServiceYards.Cell(-1,1,2,METAL,"E");
    private static final ServiceYards.Cell GAP = new ServiceYards.Cell(0,0,2,METAL,"E");
    private static final YardSections SECTION = new YardSections(List.of(List.of(END,GAP)),.25,0,"E",Set.of(HIGH),.5);
    private static final ServiceYards.Plan PLAN = new ServiceYards.Plan("Pressure Bank","condenser",List.of(FOOT),
            List.of(FOOT),SECTION);

    @Test void upgradeChangesStockButNeverCreatesAnOrder() {
        var guide = YardGuide.of(HOST,PLAN,List.of(HIGH));
        var low = guide.diagram(4,0,false);
        var high = guide.diagram(4,1,true);
        assertEquals(LOW.toString(),low.palette().get('E').chosen());
        assertEquals(HIGH.toString(),high.palette().get('E').chosen());
        assertEquals(low.palette().get('E').options(),high.palette().get('E').options());
        assertEquals(2,high.palette().get('E').options().size());
        assertFalse(high.formed());
        assertFalse(high.complete());
        assertNotEquals(HOST,high.id());
        assertEquals(new YardGuide.Size(1,1,1),guide.size(0));
        assertEquals(new YardGuide.Size(3,2,2),guide.size(1));
        assertThrows(IllegalArgumentException.class,() -> guide.size(2));
    }

    @Test void outwardRowsMatchEveryCardinalObserver() {
        var guide = YardGuide.of(HOST,PLAN,List.of(HIGH));
        FrameGuide frame = guide.diagram(4,1,true);
        var core = new BlockPos(2,100,-3);
        for (var side : ServiceLink.SIDES) {
            var link = new ServiceLink(core,core.relative(side.getOpposite(),2),side,HOST);
            assertEquals(END.at(link),frame.position(core.relative(side),side,0,1,0));
            assertEquals(FOOT.at(link),frame.position(core.relative(side),side,1,0,1));
        }
    }

    @Test void onlyCompletedCoursesCanRequireASwap() {
        var partial = SECTION.inspect(PLAN.cells(),c -> c == GAP ? null : c == END ? LOW : HIGH);
        assertEquals(GAP,partial.next());
        assertTrue(partial.upgraded());
        assertEquals(0,partial.sections());
        assertNull(YardReadout.firstSwap(PLAN,partial,c -> c == END ? LOW : HIGH));
        var full = SECTION.inspect(PLAN.cells(),c -> c == END ? LOW : HIGH);
        assertEquals(1,full.sections());
        assertFalse(full.upgraded());
        assertEquals(END,YardReadout.firstSwap(PLAN,full,c -> c == END ? LOW : HIGH));
        assertTrue(YardReadout.status(full,true,true).contains("+1/1"));
        assertFalse(YardReadout.status(partial,true,true).contains("!"));
        var missing = SECTION.inspect(PLAN.cells(),c -> null);
        assertFalse(missing.built());
        assertTrue(YardReadout.status(missing,true,false).contains("?"));
        assertTrue(YardReadout.status(missing,true,true).contains("!"));
        assertNull(YardReadout.firstSwap(PLAN,missing,c -> fail("No load or grade scan on missing base")));
    }

    @Test void usefulSectionsStopAtTheConsumerLimit() {
        var core=new ServiceBook.Tier(1.5,2);
        var fit=SECTION.result(1,true,null);
        assertEquals(new ServiceBook.Tier(2.75,3),ServiceLink.effectiveTier(core,fit,false));
        assertEquals(new ServiceBook.Tier(3.75,3),ServiceLink.effectiveTier(core,fit,true));
        var signal=new YardRating(LOW,YardRating.Measure.SIGNAL,15,10,List.of(15.,15.),List.of());
        assertEquals(0,signal.next(-1,false));
        assertEquals(-1,signal.next(0,false));
        assertTrue(signal.capped(0,false));
        assertEquals("15",signal.measure().figure(signal.at(0,false)));
        var span=new YardRating(HIGH,YardRating.Measure.REACH,8,1,List.of(2.,2.,4.),List.of(3.,3.,4.));
        assertEquals(2,span.next(0,false));
        assertTrue(span.upgrade(0));
        assertFalse(span.upgrade(2));
        assertEquals("+4",span.measure().figure(span.at(2,true)));
        assertEquals("+30%",YardRating.Measure.SPEED.figure(.2*1.5));
        assertEquals("+43.75%",YardRating.Measure.DURATION.figure(.4375));
    }

    @Test void secondaryBenefitsAreNeverShownAsExtraHardware() {
        var signal = new YardRating(LOW,YardRating.Measure.SIGNAL,25,15,List.of(20.,25.),List.of());
        assertEquals(1,signal.next(0,false));
        assertFalse(signal.capped(0,false));
        assertEquals("15 / 5t",signal.measure().figure(signal.at(1,false)));
        assertEquals("+3 / 10t",YardRating.Measure.BATCH.figure(4));
        assertEquals("+4 / +20%",YardRating.Measure.CHAMBERS.figure(6));
        assertEquals("+50% / −10%",YardRating.Measure.DURATION.figure(.625));
    }

    @Test void invalidServiceProjectionsCannotOverrideThePattern() {
        var guide=YardGuide.of(HOST,PLAN,List.of(HIGH));
        var measure=YardRating.Measure.SIGNAL;
        var tier=new YardRating(LOW,measure,15,5,List.of(10.,15.),List.of(15.,15.));
        assertEquals(List.of(tier),guide.withRatings(List.of(tier)).ratings());
        assertThrows(IllegalArgumentException.class,()->guide.withRatings(List.of(tier,tier)));
        assertThrows(IllegalArgumentException.class,()->guide.withRatings(List.of(
                new YardRating(LOW,measure,15,5,List.of(15.),List.of(15.)))));
        assertThrows(IllegalArgumentException.class,()->new YardRating(LOW,measure,15,5,List.of(9.),List.of()));
        assertThrows(IllegalArgumentException.class,()->new YardRating(LOW,measure,15,5,List.of(15.,10.),List.of()));
        assertThrows(IllegalArgumentException.class,()->new YardRating(LOW,measure,15,5,List.of(15.),List.of(10.)));
        assertThrows(IllegalArgumentException.class,()->new YardRating(LOW,YardRating.Measure.DURATION,1,.2,List.of(.5),List.of()));
        assertThrows(IllegalArgumentException.class,()->new YardRating(LOW,measure,15,5,List.of(Double.NaN),List.of()));
    }

    private YardGuide rows(List<Spot> spots) {
        return new YardGuide(HOST,"Bank",List.of(HIGH),spots,Map.of('E',METAL),'E',List.of(HIGH));
    }

    @Test void overlappingMissingOrInterleavedCoursesAreRejected() {
        var a=new Spot(-1,0,1,0,'E');
        var b=new Spot(0,0,2,0,'E');
        assertThrows(IllegalArgumentException.class,() -> rows(List.of(a,a)));
        assertThrows(IllegalArgumentException.class,() -> rows(List.of(a,new Spot(0,0,2,2,'E'))));
        assertThrows(IllegalArgumentException.class,() -> rows(List.of(a,b,new Spot(1,1,1,1,'E'))));
        assertThrows(IllegalArgumentException.class,() -> rows(List.of(a,new Spot(0,0,1,0,'?'))));
        assertThrows(IllegalArgumentException.class,() -> new Spot(Integer.MIN_VALUE,0,1,0,'E'));
        var guide=rows(List.of(a,b));
        assertThrows(IllegalArgumentException.class,() -> new YardArchive(List.of(guide,guide)));
    }
}
