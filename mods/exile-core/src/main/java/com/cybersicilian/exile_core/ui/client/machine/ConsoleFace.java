package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.ui.client.machine.DisplayPlan.Bay;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import java.util.List;
import net.minecraft.network.chat.Component;

/** A process, a readout bank and one working station share a case. All other
 * stations are real, separately paid islands with their own local coordinates. */
final class ConsoleFace {
    static final int FOOT=78;
    private ConsoleFace() {}

    /** The precise details move into the unused lower apron, outside the control sweep. */
    static void rail(WorldInk ink,Era era,Kind kind,double progress) {
        int metal=alloy(ink);
        ink.mould.shoe(66,383,444,52,1.2,4,0x291c16,metal);
        ink.mould.band(68,385,440,48,4,4.1,2,5.3,shade(metal,.65));
        lamp(ink,37,408,kind,1.02);
    }

    private static Component state(Plate plate,Kind kind) {
        return plate.lever()==Lever.HOLD?tr("setting.run.1"):tr("state."+kind.id());
    }

    /** The same cutouts, live bindings and lamp in first person and in the enlarged wall. */
    static void operate(WorldInk ink,MachinePanel panel,InstrumentMotion motion,SwitchBoard handles,
                        List<Hit> hits,long now,GripPlane contacts) {
        CabinetCase.mount(ink,panel.era());
        var controls=ConsoleStation.pick(motion.windows.displays(),handles::control);
        if (controls.isEmpty()) {
            diagnostics(ink,InstrumentMotion.status(panel),panel.state().kind());
            BatchReadout.draw(ink,380,panel,motion.progress());
            return;
        }
        ConsoleStation.draw(ink,panel.era(),controls,(h,plane)->{
            if(contacts!=null) contacts.track(ink,h,plane);
            handles.station(ink,hits,h,plane,now);
        });
        BatchReadout.draw(ink,380,panel,motion.progress());
    }

    static void glance(WorldInk ink,Component name,Plate plate,Kind kind,PlateMotion m,boolean moving) {
        var era=plate.era();
        CabinetCase.mount(ink,era);
        var plan=m.book.windows().forRig(m.rig.id()).displays();
        if(m.tileIndex==0 && ink.shape.joined()) {
            var controls=m.station(plate).controls();
            if(!controls.isEmpty()) {
                ConsoleStation.draw(ink,era,controls,(h,plane)->{
                    plane.enter(ink);
                    SwitchArt.draw(ink,h,-1,-1);
                    ink.pop();
                });
                var label=state(plate,kind);
                if (m.progress()>0) label=label.copy().append("  "+BatchReadout.percent(m.progress())+"%");
                status(ink,label,kind);
                return;
            }
            // A fitted station without a public actuator must never impersonate a switch.
            diagnostics(ink,state(plate,kind),kind);
            return;
        }
        var bay=m.tileIndex==0?Bay.GAUGES:plan.bay(m.tileIndex);
        switch(bay) {
            case DRIVE -> motor(ink,name,plate,m,kind,moving);
            case GAUGES -> gauges(ink,plate,kind,m);
            case STOCK -> stock(ink,plate,kind);
            case STATE -> diagnostics(ink,state(plate,kind),kind);
            case CYCLE -> cycle(ink,plate,kind,m.progress());
            case VENT -> vent(ink,era);
        }
    }

    private static void status(WorldInk ink,Component label,Kind kind) {
        ink.mould.shoe(81,383,366,51,1.4,5,0x211916,iron(ink));
        ink.mould.band(84,386,360,45,5,5.1,2.2,6,alloy(ink));
        ink.plane(12);
        ink.text(label,W*.5,408,328,ink.em(35,42),CREAM);
        lamp(ink,45,406,kind,1.05);
    }

    static Area driveBox(ConsoleSkin skin) {
        return skin.radiance().press()?new Area(19,10,490,346):new Area(48,27,432,317);
    }

    private static void motor(WorldInk ink,Component name,Plate plate,PlateMotion m,Kind kind,boolean moving) {
        var era=plate.era();
        int brass=alloy(ink),cast=iron(ink);
        if (ink.close && ink.joins(PanelShape.TOP))
            ink.mould.shoe(20,-50,488,55,1.4,6,0x211916,cast);
        ink.plane(8);
        ink.text(name,W*.5,-22,471,39,CREAM);
        if(ink.close && !ink.shell.skin().radiance().press()) {
            CaseFittings.well(ink,33,12,462,347,16,32,12,cast,shade(brass,.79));
            EtchedBus.drive(ink);
            int pipe=era==Era.HEARTH?cast:brass;
            for(int i=0;i<2;i++) {
                double x=i==0?1:W-67;
                if(PanelHardware.coupling(ink,i==0)) continue;
                tube(ink,x,151,66,42,pipe);
                ink.mould.shoe(i==0?12:W-40,136,28,72,2.5,21,pipe,shade(pipe,1.42));
                ink.mould.shoe(i==0?42:W-58,144,16,56,2.5,16,shade(pipe,.79),pipe);
            }
        }
        int load=plate.glance().load();
        boolean heating=m.rig.firebox() && kind==Kind.WORKING && plate.lever()!=Lever.HOLD;
        var view=driveBox(ink.shell.skin());
        engine(ink,m.rig,view,m.phase(),moving,(load&1)!=0,(load&2)!=0,
                PlateMotion.fault(kind),heating,m.glass);
        CaseFittings.well(ink,38,370,452,58,10,16,6.7,cast,shade(brass,.86));
        PanelHardware.gauge(ink,m.progress(),kind);
    }

    private static void gauges(WorldInk ink,Plate plate,Kind kind,PlateMotion m) {
        int count=min(MAX_GAUGES,plate.gauges().size());
        if(count==0) {
            diagnostics(ink,state(plate,kind),kind);
            return;
        }
        double seat=count==1?357:count==2?326:242;
        if(ink.close) {
            if (m.sights.isEmpty())
                EtchedBus.dials(ink,dialBox(count,0),dialBox(count,count-1),seat);
            SightRail.draw(ink,plate,m,count);
        }
        for(int i=0;i<count;i++) {
            var box=dialBox(count,i);
            if(ink.close) CaseFittings.dialSeat(ink,box.cx(),box.cy(),box.w(),seat);
            PanelMeters.console(ink,box,m.scale(i,plate.gauges().get(i)),m.travel(i),m.needle(i));
        }
    }

    static void tube(WorldInk ink,double x,double y,double w,double h,int copper) {
        ink.slab(x,y,w,h,1.3,9,shade(copper,.45),shade(copper,.71));
        ink.solid(x,y+h*.14,w,h*.63,9.22,copper,ink.light);
        ink.solid(x,y+h*.2,w,h*.18,9.41,shade(copper,1.58),ink.print);
        ink.solid(x,y+h*.75,w,h*.1,9.5,shade(copper,.52),ink.light);
    }

    private static void diagnostics(WorldInk ink,Component label,Kind kind) {
        lamp(ink,W*.5,135,kind,4.18);
        ink.plane(14);
        ink.text(label,W*.5,297,434,42,CREAM);

    }

    static Area stockBox(int side) { return new Area(50+side*250,80,178,208); }

    private static void stock(WorldInk ink,Plate plate,Kind kind) {
        int load=plate.glance().load();
        if(ink.close) EtchedBus.stock(ink,stockBox(0));
        for(int i=0;i<2;i++) {
            boolean present=(load&(1<<i))!=0;
            var box=stockBox(i);
            double x=box.cx();
            ink.plane(4);
            ink.text(i==0?tr("side.in"):tr("side.out"),x,19,206,30,CREAM);
            ink.mould.shoe(box.x(),box.y(),box.w(),box.h(),1.2,4.2,0x160e0c,ink.stock.rim());
            ink.mould.band(x-84,85,168,198,7,4.3,4,9,ink.stock.face());
            if(present) {
                ink.slab(x-46,141,92,91,4.4,8,ink.stock.rim(),ink.stock.face());
                ink.solid(x-40,147,81,10,8.2,ink.stock.accent(),ink.print);
                ink.solid(x-5,142,10,89,8.3,ink.stock.accent(),ink.print);
            } else ink.solid(x-33,182,66,7,5,ink.stock.face(),ink.light);
            if(ink.close) ink.pane(x-78,91,156,186,10);
        }
        status(ink,state(plate,kind),kind);
    }

    private static void cycle(WorldInk ink,Plate plate,Kind kind,double share) {
        int metal=alloy(ink);
        for(int i=0;i<20;i++) {
            double a=round(i*15.5);
            ink.pivot(264,183,a-147);
            ink.slab(257,4,14,41,1.2,6,ink.stock.rim(),i<share*20?metal:shade(metal,.25));
            ink.pop();
        }
        lamp(ink,264,183,kind,2.2);
        ink.plane(14);
        ink.text(state(plate,kind),264,389,428,30,CREAM);
    }

    private static void vent(WorldInk ink,Era era) {
        int metal=iron(ink);
        ink.mould.shoe(54,11,420,362,1.1,4.4,shade(metal,.52),metal);
        for(int i=0;i<6;i++){
            double y=54+i*49;
            ink.solid(105,y,318,27,4.7,0xff100d0b,ink.light);
            ink.slab(103,y,322,10,4.8,12.2,shade(metal,.52),metal);
            ink.solid(104,y,320,2,12.4,shade(metal,1.25),ink.print);
        }
    }

    static void distant(WorldInk ink,Plate plate,Kind kind,InstrumentBook book,InstrumentBook.Rig rig,int index) {
        CabinetCase.mount(ink,plate.era());
        var plan=book.windows().forRig(rig.id()).displays();
        if((index==0 && !ink.shape.joined() || index>0 && plan.bay(index)==Bay.GAUGES) && !plate.gauges().isEmpty()) {
            var layout=book.layouts().get(rig.layout());
            int n=min(MAX_GAUGES,plate.gauges().size());
            for(int i=0;i<n;i++) PanelMeters.distant(ink,distantGauge(n,i),PlateMotion.gaugePart(layout,i).travel(),
                    InstrumentResponse.bounded(plate.gauges().get(i).share()));
        } else if(index>0 && plan.bay(index)==Bay.VENT) vent(ink,plate.era());
        else {
            lamp(ink,264,145,kind,3.75);
            progress(ink,42,303,444,34,plate.glance().stroke()/255.,kind);
        }
    }

    static Area dialBox(int count,int i) {
        int size=count==1?356:count==2?248:218;
        int x=count==3 && i<2?(i==0?133:395):264;
        int y=count==1?183:count==2?(i==0?61:320):(i==2?314:76);
        return new Area(x-size/2,y-size/2,size,size);
    }
}
