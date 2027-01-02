package com.cybersicilian.exile_core.multiblock.form.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.cybersicilian.exile_core.ui.client.machine.PressTestSite;
import com.cybersicilian.exile_core.ui.client.machine.PressTransfer;
import com.cybersicilian.exile_core.ui.client.machine.StrokeStock;
import com.cybersicilian.exile_core.ui.client.machine.WorkingParts;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Exercise actual renderer submissions without a world, GPU or human operator. */
class PressDeckTest {
    private static PressTransfer shoe;
    private static ProcessRoutes.Route route;
    private static Vec3 dock,release,bed;

    @BeforeAll static void inputs() throws Exception {
        if (net.neoforged.fml.loading.LoadingModList.get()==null)
            net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        shoe=PressTestSite.shoe();
        String file="/assets/exile_core/process_paths.json";
        try (var in=new InputStreamReader(Objects.requireNonNull(PressDeckTest.class.getResourceAsStream(file)),
                                          StandardCharsets.UTF_8)) {
            var doc=JsonParser.parseReader(in).getAsJsonObject().get("exile_core:formed/sintering_furnace");
            route=new Gson().fromJson(doc,ProcessRoutes.Route.class);
        }
        assertTrue(route.valid());
        assertEquals(ProcessRoutes.Action.PRESS,route.action());
        dock=route.bin().at();
        release=route.release().at();
        bed=shoe.at(0,release,dock);
    }

    private record Rect(Vec3 top,double width,double depth) {
        boolean holds(Rect cargo) {
            return Math.abs(top.y-cargo.top.y)<1.e-7
                    && 2*Math.abs(top.x-cargo.top.x)+cargo.width<=width*.966+1.e-7
                    && 2*Math.abs(top.z-cargo.top.z)+cargo.depth<=depth*.966+1.e-7;
        }

        boolean overlaps(Rect b) {
            return 2*Math.abs(top.x-b.top.x)<width+b.width-1.e-7
                    && 2*Math.abs(top.z-b.top.z)<depth+b.depth-1.e-7;
        }
    }

    private static final class Trace implements ProcessDisplay.Sink {
        final List<Rect> plates=new ArrayList<>(),lots=new ArrayList<>();
        int waiting,arriving,taken,heated;
        double peak;
        @Override public void support(PressTransfer actual,Vec3 top,double w,double d,double heat) {
            assertSame(shoe,actual);
            peak=Math.max(peak,heat);
            assertTrue(w>0 && d>0);
            var face=new Rect(top,w,d);
            for (var other:plates) assertFalse(other.overlaps(face),"crossed plates");
            plates.add(face);
        }

        @Override public void seated(Stage stage,Goods item,Vec3 top,float w,float h,float d,boolean glow) {
            assertTrue(w>0 && d>0 && h>0);
            assertFalse(item.empty());
            if (glow) heated+=item.units();
            var base=new Rect(top,w,d);
            assertEquals(1,plates.stream().filter(p->p.holds(base)).count(),"lost support");
            for (var prior:lots) assertFalse(prior.overlaps(base),"intersecting ingots");
            lots.add(base);
            switch (stage) {
                case BIN -> waiting+=item.units();
                case RELEASE -> arriving+=item.units();
                case OUTLET -> taken+=item.units();
                default -> fail("unexpected "+stage);
            }
        }

        @Override public void put(Stage stage,Goods item,Vec3 at,float w,float h,float d,
                                  float twist,float roll,boolean glow) {
            fail("loose discharge instead of a seated product");
        }
    }

    private static Trace draw(double progress,int old,int left,boolean named,Vec3 exit) {
        var item=new ItemStack(Items.IRON_INGOT);
        var saved=item.copy();
        if (named) saved.set(DataComponents.CUSTOM_NAME,Component.literal("Earlier"));
        var bin=new ArrayList<Goods>();
        if (old>0 && named) bin.add(new Goods(saved,old));
        if (left>0 || (!named && old>0)) bin.add(new Goods(item,left+(named?0:old)));
        var paid=new Goods(item,2);
        var due=left==0?List.<Goods>of():List.of(new Goods(item,left));
        var job=new ProcessWork.Job(1200,600,List.of(new Goods(new ItemStack(Items.RAW_IRON),2)),
                List.of(paid),List.of(),List.of(),"TABLE",due,List.of(),List.of());
        var view=new ProcessDisplay.View(new CompoundTag(),Goods.EMPTY,bin,job,List.of(),List.of());
        var p=new WorkingParts.Platen(bed,.1545,1,progress,0,progress==0,true,null,shoe);
        var deck=new PressDeck(shoe);
        // Fitted withdrawals are added before the bin and the moving product.
        if (exit!=null) deck.add(Stage.OUTLET,new Goods(item,2-left),exit,0);
        var sink=new Trace();
        LinkedStock.press(route,view,p,1200,0,sink,deck);
        deck.draw(sink);
        assertEquals(old+(progress>=1?left:0),sink.waiting);
        assertEquals(progress>0 && progress<1?left:0,sink.arriving);
        assertEquals(exit==null?0:2-left,sink.taken);
        assertEquals(2,paid.units());
        return sink;
    }

    private static Trace fitted(CompoundTag data,List<Goods> cold,ProcessWork.Job job,double travel) {
        var registry=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var before=data.copy();
        var stock=StrokeStock.read(data,job,registry);
        var snapshot=new ProcessDisplay.View(data,Goods.EMPTY,cold,job,List.of(),List.of(),stock);
        var pose=new WorkingParts.Platen(bed,.1545,1,travel,0,travel==0,true,null,shoe);
        var deck=new PressDeck(shoe);
        var trace=new Trace();
        LinkedStock.press(route,snapshot,pose,1200,0,trace,deck);
        deck.draw(trace);
        assertEquals(before,data,"rendering must not change a store");
        return trace;
    }

    @Test void separateTraySurvivesOlderIdenticalWithdrawalBlockageAndReload() {
        var registry=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var item=new ItemStack(Items.IRON_INGOT);
        var hot=FormedStock.empty(6);
        assertEquals(0,hot.lay(item.copyWithCount(2)));
        var data=new CompoundTag();
        hot.write(data,"sinter_cooling",registry);
        data.putInt("sinter_heat",43);
        var cold=List.of(new Goods(item,7));
        var paid=new ProcessWork.Job(1200,600,List.of(new Goods(new ItemStack(Items.RAW_IRON),2)),
                List.of(new Goods(item,2)),List.of(),List.of(),"TABLE",List.of(),List.of(),List.of());
        // Even a stale shipped count after an older withdrawal cannot claim the separate tray.
        var inDie=fitted(data,cold,paid,0);
        assertEquals(7,inDie.waiting);
        assertEquals(0,inDie.arriving);
        assertEquals(0,inDie.heated);
        for (double t:new double[]{.01,.5,.91,.99,1}) {
            var trace=fitted(data,cold,paid,t);
            assertEquals(t<1?7:9,trace.waiting);
            assertEquals(t<1?2:0,trace.arriving);
            assertEquals(2,trace.heated);
            assertEquals(.43,trace.peak,1.e-8);
            assertEquals(0,trace.taken);
        }
        var noJob=ProcessWork.Job.read(data,registry);
        var alone=fitted(data.copy(),List.of(),noJob,1);
        assertEquals(2,alone.waiting);
        assertEquals(2,alone.heated);
        assertEquals(1,alone.plates.size());
        data.putInt("sinter_heat",0);
        var blocked=fitted(data.copy(),cold,noJob,1);
        assertEquals(9,blocked.waiting);
        assertEquals(0,blocked.heated);
        data.remove("sinter_cooling");
        data.putInt("sinter_heat",100);
        var merged=fitted(data,List.of(new Goods(item,9)),noJob,1);
        assertEquals(9,merged.waiting);
        assertEquals(0,merged.heated);
        assertTrue(fitted(data,List.of(),noJob,1).plates.isEmpty());
    }

    @Test void occupiedDockRetainsBothSupportsBeyondTheParkedHalfWidth() {
        double length=bed.distanceTo(shoe.raised())+shoe.raised().distanceTo(release)+release.distanceTo(dock);
        double progress=1-.28/length;
        var at=shoe.at(progress,release,dock);
        assertEquals(.28,at.distanceTo(dock),1.e-8);
        assertTrue(Math.abs(at.z-dock.z)>shoe.span()/2 && at.distanceTo(dock)<shoe.width());
        assertEquals(1,draw(progress,0,2,false,null).plates.size());
        var pair=draw(progress,4,2,false,null);
        assertEquals(2,pair.plates.size());
        assertEquals(4,pair.lots.size());
        assertEquals(2,draw(progress,4,2,true,null).plates.size());
        assertEquals(1,draw(1,4,2,false,null).plates.size());
    }

    @Test void consecutiveLotsAndWithdrawalUseDisjointPartsOfTheSameDeck() {
        for (int i=0;i<=1000;i++) {
            double t=i/1000.;
            draw(t,0,2,false,null);
            draw(t,7,2,false,null);
            draw(t,7,2,true,null);
            var exit=dock.add(0,-t*.0625,.31*t);
            draw(t,7,1,false,exit);
            draw(t,7,0,true,exit);
            draw(t,0,0,false,null);
        }
        for (double x:new double[]{0,.001,.03,.08,.15,.28,.328125}) {
            draw(.997,2,1,false,dock.add(x,0,0));
            draw(.997,2,1,true,dock.add(0,0,x));
        }
    }
}
