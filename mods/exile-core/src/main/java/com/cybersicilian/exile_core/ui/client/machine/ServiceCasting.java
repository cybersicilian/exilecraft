package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.ServiceLayout.Joint;

/** One case around the working parts. Feed lines behind the hardware leave the numbered
 * scales and title rails clear. All drives use the actual machine clock, including holds. */
final class ServiceCasting {
    private ServiceCasting() {}

    static void open(InstrumentCanvas ink,Area body,ServiceLayout.Drawing layout,
                     MachinePanel panel,InstrumentMotion motion) {
        ink.shared=true;
        int stock=WorldInk.shade(motion.skin.casting(),.48);
        if (ink instanceof CabinetInk gui) {
            gui.frame(LEDGER,body.x(),body.y(),body.w(),body.h());
            BenchMetal.stock(gui,motion.skin,body.x()+5,body.y()+5,body.w()-10,body.h()-10,stock);
        } else if (ink instanceof WorldInk w) {
            ink.recess(body);
            w.slab(body.x()+4,body.y()+4,body.w()-8,body.h()-8,1,1.46,w.stock.rim(),stock);
            w.stockFace(body.x()+4,body.y()+4,body.w()-8,body.h()-8,1.51,stock);
            w.plane(1.6);
            for(int y:new int[]{body.y()+8,body.bottom()-8}) for(int x:new int[]{body.x()+8,body.end()-8}) {
                w.plane(2.4);
                ink.die(SCREW,x-4.3,y-4.3,8.6,8.6);
            }
        } else ink.die(RackSprite.FASCIA,body.x(),body.y(),body.w(),body.h());
        if (layout==null) return;
        EtchedLinks.fit(ink,layout,panel,motion);
        for(int x:layout.columns()) {
            if (ink instanceof WorldInk w) w.plane(2.15);
            shaft(ink,x,body.y()+12,body.bottom()-12);
        }
        if(layout.joint()>0) {
            int y=layout.joint();
            if (ink instanceof WorldInk w) w.plane(2.25);
            score(ink,body.x()+10,y,body.w()-20);
        }
        if (layout.window()!=null) {
            Area a=layout.window();
            aperture(ink,sight(a),a.cy(),panel,motion);
            if (a.h()>=108) scale(ink,a,motion);
        }
    }

    static Area sight(Area a) {
        return new Area(a.x(),a.y(),a.w(),a.h()-(a.h()>=108?24:1));
    }

    static void seat(InstrumentCanvas ink,Area box) {
        if (!ink.shared) {
            ink.recess(box);
            ink.die(RackSprite.FASCIA,box.x(),box.y(),box.w(),box.h());
        } else if (ink instanceof WorldInk w) w.plane(3.6);
    }

    private static void aperture(InstrumentCanvas ink,Area a,double feeds,MachinePanel p,InstrumentMotion motion) {
        var rig=motion.rig;
        boolean ready=motion.moving(),loaded=MachineDrive.stocked(p.flow().in());
        boolean output=MachineDrive.stocked(p.flow().out()),fault=InstrumentMotion.fault(p);
        double turn=motion.phase();
        if (ink instanceof WorldInk w) {
            PlateFrame.engine(w,rig,a,turn,ready,loaded,output,fault,motion.heating(),motion.glass);
            return;
        }
        if (ink instanceof CabinetInk gui && PressCutaway.draw(gui,motion,p,a,feeds))return;
        int x=a.x(),y=a.y(),width=a.w(),height=a.h();
        ink.tile(x+1,y+2,width,height,0xff0c0806);
        ink.box(x,y,width,height,2.75,0xff683817);
        ink.box(x+.55,y+.45,width-1.3,height-1.4,.92,0xffcf9350);
        ink.box(x+2.7,y+2.75,width-5.4,height-5.55,2.8,0xff0b0604);
        ink.tile(x+4.5,y+4.5,width-9,height-9,0xff19100b);
        ink.tile(x+4.5,y+4.5,width-9,4.8,0x90000000);
        for(int edge:new int[]{x+4,x+width-13}) {
            ink.die(SCREW,edge,y+3.3,8,8);
            ink.die(SCREW,edge,y+height-11.3,8,8);
        }
        if (motion.heating()) ink.shade(HALO,x+3,y+2,width-6,height-4,0xff751d,.46);
        DriveView.cabinet(a).push(ink);
        MachineDrive.mechanism(ink,rig,turn,ready,loaded,output,fault,motion.heating(),motion.glass);
        ink.pop();
        ink.rule(x+6,y+5,x+width-6,y+5,.72,0x68ffe3b8);
        ink.rule(x+5,y+height-4,x+width-6,y+height-4,.66,0x568b6030);
    }

    private static void scale(InstrumentCanvas ink,Area box,InstrumentMotion motion) {
        double x=box.x()+1,y=box.bottom()-17,w=box.w()-49;
        if (ink instanceof WorldInk world) world.plane(4);
        ink.die(BATTERY,x,y,w,14);
        double v=clamp(motion.progress(),0,1);
        int cells=clamp((int)floor((w-12)/6.1),10,24);
        double pitch=(w-13)/cells;
        for(int i=0;i<cells;i++) {
            double fraction=clamp(v*cells-i,0,1);
            if (fraction>0) ink.die(CELL,x+6.6+pitch*i,y+3.8,(pitch-.65)*fraction,6.3);
        }
        ink.die(CURSOR,x+2+v*(w-13),y-4.3,9,13.3);
        int percent=v>=1?100:min(99,(int)floor(v*100+1e-5));
        ink.text(percent+"%",box.end()-21,y+6.5,39,12,CREAM);
    }

    private static void fitting(InstrumentCanvas ink,double x,double y,double w,Joint link) {
        switch(link) {
            case PIPE, CHUTE -> ink.die(PIPE,x,y-9,w,18);
            case SHAFT -> ink.die(ROD,x,y-5,w,10);
            case BELT -> {
                ink.die(BELTING,x,y-5,w,10);
                ink.die(ROLLER,x+w*.5-6,y-6,12,12);
            }
            case WIRE -> {
                for(int k:new int[]{-1,1}) {
                    ink.tile(x,y+4*k-2.2,w,5.4,0xff0d0806);
                    ink.tile(x,y+4*k-1.8,w,3.5,k<0?0xff9e4820:0xff684432);
                    ink.tile(x,y+4*k-1.55,w,.8,k<0?0xffffbe6b:0xffbe9670);
                }
                ink.die(WIRE,x+w*.5-9,y-7.5,18,15);
            }
            case RAIL -> score(ink,x,y,w);
        }
    }

    static void score(InstrumentCanvas ink,double x,double y,double width) {
        ink.tile(x,y-1.1,width,2.35,0xff120c08);
        ink.tile(x,y+.33,width,.8,0xff7a5229);
        ink.tile(x+5,y+.4,width*.22,.55,0xffac763b);
    }

    private static void shaft(InstrumentCanvas ink,double x,double top,double bottom) {
        ink.tile(x-2.4,top,5.9,bottom-top,0xff0e0805);
        ink.tile(x-1.45,top,2.9,bottom-top,0xff825123);
        ink.tile(x-.9,top,.87,bottom-top,0xffebad57);
        for(double y:new double[]{top,bottom}) ink.die(SCREW,x-4.5,y-4.5,9,9);
    }

    /** Route to the actual port under the mounted instrument. The numbers on
     * a thermometer or a tank belong on the side opposite the connector. */
    static boolean connect(InstrumentCanvas ink,ServiceLayout.Drawing layout,
                           RackLayout.Mount<ServiceRack.Item> mount,MeterMotion meter) {
        Area window=layout.window(),tile=mount.tile();
        if (window==null || tile.y()>=window.bottom()) return false;
        boolean left=tile.cx()<window.cx();
        double end=left?window.x():window.end();
        double fit=RackLayout.Plane.fit(tile,1).scale();
        double y=tile.cy();
        double radius=switch(mount.value().source().kind()) {
            case INPUT,OUTPUT -> 26*min(1.28,fit);
            case GAUGE -> .46*min(127,min(tile.w()-14,tile.h()-14));
            case PORT,CHANNEL -> 15*fit;
            default -> 39*fit;
        };
        boolean glass=false,pipeSample=false;
        if (meter!=null) {
            var dial=meter.sample.dial();
            fit*=dial.scale();
            double reach=switch(dial.face()) {
                case TANK -> 36;
                case HEAT -> left?23:29;
                case FLOW -> 47;
                case CHARGE -> 46;
                case LOAD,BALANCE -> 40;
                case BATCH_SUPPLY -> 34;
                case HISTORY -> 47;
                default -> 32;
            };
            radius=reach*fit;
            glass=dial.face()==InstrumentRack.Face.TANK || dial.face()==InstrumentRack.Face.HEAT;
            pipeSample=dial.face()==InstrumentRack.Face.FLOW || dial.face()==InstrumentRack.Face.TANK;
        }
        double start=tile.cx()+(left?radius:-radius);
        double width=abs(end-start),x=min(start,end);
        if (width<=2 || left!=(end>start)) return left && glass;
        if (ink instanceof WorldInk w) w.plane(2.15);
        fitting(ink,x,y,width,layout.coupling());
        if (layout.coupling()==Joint.PIPE && pipeSample && width>11) {
            // Only an actual sampled medium may fill the viewing section. A tank's
            // surface agitation is not evidence of flow through the pipe.
            double turn=meter.sample.dial().face()==InstrumentRack.Face.FLOW?meter.turn():0;
            MediumArt.pipe(ink,meter.medium,x+3.5,y-3,width-7,6,turn);
        }
        if (layout.coupling()!=Joint.RAIL) {
            double size=min(6.5,width*.5);
            double x0=left?end-size:end,h=min(22,tile.h()*.29);
            if (ink instanceof WorldInk world)
                world.mould.shoe(x0,y-h*.5,size,h,1.7,4.1,world.stock.rim(),world.stock.face());
            ink.tile(x0,y-h*.5,size,h,0xff5d3115);
            ink.tile(x0+size*.22,y-h*.46,size*.63,h*.92,0xffab6129);
            ink.tile(x0+size*.31,y-h*.44,size*.21,h*.86,0xffefbc78);
            ink.tile(x0+.5,y-h*.31,size-1,.95,0xffffda86);
        }
        return left && glass;
    }
}
