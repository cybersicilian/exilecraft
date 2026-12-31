package com.cybersicilian.exile_core.multiblock.form;

import com.crist.celestech.procesado.ProcesadoBE;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.fluids.FluidStack;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Compare what a new client actually receives with the real machine.
 * The server never reuses the presentation data to choose a recipe. */
final class NativeSightTest {
    private NativeSightTest() {}

    static NativeWindow read(GameTestHelper h,NativeFrameTest.Face face) {
        var level=h.getLevel();
        var part=(FormedPartBlockEntity)level.getBlockEntity(face.at());
        var data=part.getUpdateTag(level.registryAccess());
        return NativeWindow.read(data,level.registryAccess());
    }

    static NativeWindow inspect(GameTestHelper h,NativeFrameTest.Face panel,float measured,int tick) {
        var level=h.getLevel();
        var window=read(h,panel);
        h.assertTrue(window!=null && window.bed()!=null,"No native work view at "+tick);
        float phase=window.phase(level.getGameTime(),1);
        h.assertTrue(Math.abs(phase-measured)<=.5/240+.00001,"Wrong position at "+tick+" got "+phase+" controller "+measured);
        if (tick==2) {
            var part=(FormedPartBlockEntity)level.getBlockEntity(panel.at());
            h.assertFalse(part.saveWithoutMetadata(level.registryAccess()).contains("native_window"),"Visuals persisted as inventory");
        }
        return window;
    }

    static void stock(GameTestHelper h,NativeFrameTest.Face panel,int tick,String name,Item source,Item target,
                      int before,int after,float observed) {
        var w=inspect(h,panel,observed,tick);
        var b=w.bed();
        int feed=0,products=0;
        for (var good:b.stock()) {
            h.assertTrue(good.sample().is(source),"Unrelated input on bed");
            feed+=good.units();
        }
        for (var good:b.products()) {
            h.assertTrue(good.sample().is(target),"Unrelated product on bed");
            products+=good.units();
        }
        h.assertTrue(feed==before && products==after && b.inlet()!=null && b.outlet()!=null,
                "Wrong visual balance "+feed+"/"+products+" at "+tick);
        System.out.println("M3845-NATIVE-VIEW "+name+","+tick+","+b.action()+","+feed+","+products+","
                +Math.round(w.phase(h.getLevel().getGameTime(),1)*240));
    }

    static void wet(GameTestHelper h,NativeFrameTest.Face panel,int tick,ProcesadoBE be) {
        var w=inspect(h,panel,be.progreso(),tick);
        var b=w.bed();
        int water=0,gas=0,oxygen=0;
        for (var tank:b.wet()) {
            h.assertTrue(tank.getFluid()==net.minecraft.world.level.material.Fluids.WATER,"Misrouted reagent");
            water+=tank.getAmount();
        }
        for (var tank:b.gases()) switch (BuiltInRegistries.FLUID.getKey(tank.getFluid()).toString()) {
            case "chemlib:hydrogen_fluid" -> gas+=tank.getAmount();
            case "chemlib:oxygen_fluid" -> oxygen+=tank.getAmount();
            default -> throw new IllegalStateException("Unexpected gas "+tank);
        }
        h.assertTrue(water==be.agua().getFluidAmount() && gas==be.hidrogeno().getFluidAmount()
                && oxygen==be.oxigeno().getFluidAmount() && b.inlet()!=null && b.outlet()!=null,
                "Wrong tank view at "+tick+" amount "+water+"/"+gas+"/"+oxygen);
        System.out.println("M3845-NATIVE-VIEW pem,"+tick+","+b.action()+","+water+","+gas+","+oxygen+","
                +Math.round(w.phase(h.getLevel().getGameTime(),1)*240));
    }

    static void passage(GameTestHelper h,NativeFrameTest.Face face,Item item,FluidStack fluid,int count) {
        var w=read(h,face);
        h.assertTrue(w!=null,"Missing passage "+face);
        var list=face.role()==Role.INPUT || face.role()==Role.FLUID?w.incoming():w.outgoing();
        var now=h.getLevel().getGameTime();
        var event=list.stream().filter(e->e.start()==now && e.side()==face.side()).findFirst().orElseThrow();
        if (fluid!=null) h.assertTrue(FluidStack.isSameFluidSameComponents(fluid,event.liquid())
                && event.liquid().getAmount()==count,"Tank transfer did not match visual "+event);
        else h.assertTrue(event.cargo().sample().is(item) && event.cargo().units()==count,"Visual parcel "+event);
        h.assertTrue(event.phase(now,0)==0 && event.phase(now+10,0)==1,"Stale parcel");
    }
}
