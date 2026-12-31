package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Plane;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Positions are in the original 528 by 384 aim plane, even on a stepped case.
 * The bank stays fixed when a viewer approaches or enlarges the wall. */
final class ConsoleStation {
    private static final List<List<Area>> SOCKETS=List.of(
            List.of(new Area(54,74,420,270)),
            List.of(new Area(18,84,243,247),new Area(267,84,243,247)),
            List.of(new Area(14,55,249,166),new Area(265,55,249,166),new Area(107,221,314,157)));
    private ConsoleStation() {}

    static List<SwitchMotion> pick(DisplayPlan plan,Function<String,SwitchMotion> lookup) {
        var out=new ArrayList<SwitchMotion>(3);
        for(var name:plan.station()) {
            var handle=lookup.apply(name);
            if(handle!=null) out.add(handle);
            if(out.size()==3) break;
        }
        return List.copyOf(out);
    }

    static void draw(WorldInk ink,Era era,List<SwitchMotion> controls,BiConsumer<SwitchMotion,Plane> painter) {
        if(controls.isEmpty()) return;
        var sockets=SOCKETS.get(controls.size()-1);
        int gold=alloy(ink),iron=iron(ink);
        if (ink.close && controls.size()==3) {
            boolean paired=StationLink.paired(controls);
            EtchedBus.switchRail(ink,paired);
            CaseFittings.well(ink,15,52,498,174,14,28,10.3,shade(iron,.7),shade(iron,1.21));
            if(paired)StationLink.draw(ink,era,controls.getFirst());
        }
        for(int i=0;i<controls.size();i++) {
            var h=controls.get(i);
            var box=sockets.get(i);
            var plane=fit(ink,h,box);
            if (ink.close && controls.size()<=2 && h.binding.spec().shape()==ControlRack.Shape.RUN_HOLD)
                EtchedBus.lever(ink,plane,i==0,i==controls.size()-1);
            painter.accept(h,plane);
            if (ink.close && (i<2 || controls.size()<3)) {
                var name=h.binding.title();
                boolean bank=controls.size()==3;
                boolean stacked=ink.joins(PanelShape.TOP);
                // A separate service island also has page keys at y=10..52.
                // Its two legends flank the contact rail instead of sitting under the keys.
                boolean keys=ink.console() && !ink.shape.joined();
                boolean side=keys && bank;
                double x=side?(i==0?62:PlateFrame.W-62):box.cx();
                double y=keys?-25:bank?23:14;
                double height=keys?28:bank?ink.em(36,51):ink.em(28,42);
                double width=side?94:box.w()-18;
                if (bank || stacked || keys) {
                    // The writing sits on opaque enamel. The conductor can still
                    // run behind it, clear of the contacts and their aiming planes.
                    double span=stacked?box.w()-4:
                            min(width+14,CabinetType.fit(ink.font.width(name),0,0,width,height,false).width()+22);
                    double left=x-span*.5, half=min(28,height*.5+5);
                    ink.mould.shoe(left,y-half,span,2*half,1.94,6,shade(iron,.31),shade(gold,.88));
                    ink.mould.band(left,y-half,span,2*half,5.5,5.03,2.3,6.2,shade(gold,.72));
                }
                ink.plane(8);
                ink.text(name,x,y,width,height,CabinetInk.CREAM);
            }
        }
    }

    private static void collar(WorldInk ink,Area box,double scale,int iron,double shift) {
        double r=29.6*scale;
        double cx=box.cx()+shift*scale;
        double cy=box.cy();
        double lip=min(ink.capDepth(6.35,scale),13.5+4.2*ink.shell.skin().recess());
        ink.mould.ring(cx+2,cy+3.8,r+3,r+3,1.61,0,1.61,0x0a0706);
        ink.mould.ring(cx,cy,r,r,1.65,.98,lip-3.6,shade(iron,.46));
        ink.mould.ring(cx,cy,r*.98,r*.98,lip-3.6,.947,lip,shade(iron,1.5));
        ink.mould.ring(cx,cy,r*.928,r*.928,lip,.969,lip-.48,alloy(ink));
        ink.mould.ring(cx,cy,r*.899,r*.899,lip-.48,.95,3.3,0x140f0b);
    }

    private static void socket(WorldInk ink,Area box,double scale,int metal,int gold,ControlRack.Shape shape) {
        int iron=shade(metal,.72);
        double w=scale*99,h=scale*60;
        double x=box.cx()-w*.5,y=box.cy()-h*.5;
        // The top of the Roman scale is only 3.6 units inside the occupied field.
        // Keep the return wall outside it, even on a narrow single-module socket.
        double side=clamp((box.w()-w)*.5,.5,10),lip=clamp((box.h()-h)*.5,.5,11);
        double edge=min(9.25,min(side+scale*4.6,lip+scale*.84));
        CaseFittings.well(ink,x-side,y-lip,w+2*side,h+lip+min(6,lip),
                edge,edge+7,7.5,iron,shade(metal,1.3));
        // Shoulder screws flank the axle, leaving room for every selector legend.
        for(int i=0;i<2;i++)
            stud(ink,x+9+i*(w-18),y+h*.65,min(6.8,w*.03),metal);
        double cx=box.cx(),cy=box.cy()+scale*switch(shape) {
            case SELECTOR -> RotaryDrive.SELECTOR_Y-30;
            case VALVE -> RotaryDrive.VALVE_Y-30;
            default -> 0;
        };
        double rim=min(15.2,ink.capDepth(5.1,scale));
        ink.mould.ring(cx,cy,scale*22.3,scale*22.3,1.5,.96,rim-2.2,shade(iron,.71));
        ink.mould.ring(cx,cy,scale*21.41,scale*21.41,rim-2.2,.93,rim,shade(metal,1.35));
        ink.mould.ring(cx,cy,scale*19.91,scale*19.91,rim,.949,rim-.2,gold);
        ink.mould.ring(cx,cy,scale*18.89,scale*18.89,rim-.2,.93,2.53,0x160e08);
    }

    static Plane placement(SwitchMotion h,Area box) {
        var spec=h.binding.spec();
        double span=switch(spec.shape()) {
            case START -> 85;
            case STOP -> 78;
            default -> 100;
        };
        double scale=min(1.,spec.scale())*min((box.w()-4)/span,(box.h()-4)/60.);
        return new Plane(box,scale);
    }

    static Plane fit(WorldInk ink,SwitchMotion h,Area box) {
        int gold=alloy(ink),iron=iron(ink);
        var spec=h.binding.spec();
        var plane=placement(h,box);
        double scale=plane.scale();
        if(ink.close) {
            switch(spec.shape()) {
                case START,STOP,RESET -> collar(ink,box,scale,iron,spec.shape()==ControlRack.Shape.START?-10.5:0);
                case SELECTOR,FINE_TUNE,VALVE -> socket(ink,box,scale,iron,gold,spec.shape());
                default -> {}
            }
        }
        ink.plane(3);
        return plane;
    }
}
