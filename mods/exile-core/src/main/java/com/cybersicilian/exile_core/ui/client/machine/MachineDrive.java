package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;

/** A crank pin, a connecting rod and a suspended tray share one phase. No motion depends on frame rate. */
final class MachineDrive {
    private MachineDrive() {}

    static final double PEG=13;

    static DriveView view(InstrumentMotion motion,MachinePanel panel) {
        var v=motion.layout.get("drive").area();
        var crank=motion.layout.get("action.stroke");
        double clear=InstrumentMotion.crank(panel)?crank.area().x()-v.x()+6:panel.gauges().isEmpty()?v.w()-5:v.w()-65;
        return DriveView.bank(v,clear);
    }

    static void draw(CabinetInk ink, InstrumentMotion motion, MachinePanel panel) {
        var v=motion.layout.get("drive").area();
        var crank=motion.layout.get("action.stroke");
        boolean hand=InstrumentMotion.crank(panel);
        var view=view(motion,panel);
        double x=view.x(),y=view.y(),width=view.sx()*160,height=view.sy()*112;
        // A closed or refused crank gives under the operator's hand, without driving the rod.
        double angle=motion.phase()*2*PI;
        ink.clip(v);
        if (!hand && PressCutaway.draw(ink,motion,panel,
                view.crop(),Double.NaN)) {
            ink.unclip();
            return;
        }
        view.push(ink);
        var pin=mechanism(ink,motion.rig,motion.phase(),motion.moving(),stocked(panel.flow().in()),
                stocked(panel.flow().out()),InstrumentMotion.fault(panel),motion.heating(),motion.glass);
        ink.pop();
        if (hand) {
            var a=crank.area();
            double cx=a.x()+26,cy=a.y()+min(63.5,a.h()-30.5);
            double ax=pin==null ? x+width*.84 : x+width*pin.x()/160;
            double ay=pin==null ? y+height*.5 : y+height*pin.y()/112;
            crank(ink,cx,cy,ax,ay,angle,motion.pressure(crank),crank.travel().reach(),motion.rig.reach());
            ink.text(tr("hardware.crank"),a.end()-18,a.y()+8,30,8,CREAM);
            ink.die(TURN,a.end()-25,a.y()+13,15,15);
        }
        ink.unclip();
    }

    private static void hang(InstrumentCanvas ink,double x,double y,double u,double v) {
        ink.pivot(x,y,toDegrees(atan2(x-u,v-y)));
        ink.die(SHACKLE,x-3.3,y-2,6.6,hypot(u-x,v-y)+4);
        ink.pop();
    }

    /** The same kinematic chain draws the room-scale mechanism and the inspection window. */
    static InstrumentPose.Point mechanism(InstrumentCanvas ink, Rig rig, double turn, boolean moving,
                                           boolean loaded, boolean output, boolean fault) {
        return mechanism(ink,rig,turn,moving,loaded,output,fault,rig.firebox() && moving);
    }

    static InstrumentPose.Point mechanism(InstrumentCanvas ink, Rig rig, double turn, boolean moving,
                                           boolean loaded, boolean output, boolean fault, boolean heating) {
        return mechanism(ink,rig,turn,moving,loaded,output,fault,heating,null);
    }

    static InstrumentPose.Point mechanism(InstrumentCanvas ink,Rig rig,double turn,boolean moving,
                                           boolean loaded,boolean output,boolean fault,boolean heating,FaceGlass glass) {
        InstrumentPose.Point pin=null;
        var layers=rig.layers();
        WorldInk world=ink instanceof WorldInk w && w.close?w:null;
        double pitch=world==null?0:DriveCasting.pitch(layers.size(),world.finish.relief()*world.shell.projection());
        for (int index=0;index<layers.size();index++) {
            var layer=layers.get(index);
            if(!active(layer,rig,turn,moving,loaded,output,fault,heating))continue;
            double phase=turn*layer.speed()+layer.offset();
            if (layer.motion()==Motion.FALL) {
                if (world!=null) world.station(index,pitch,56);
                if (moving) falling(ink,layer,phase);
                continue;
            }
            var pose=InstrumentPose.of(layer,phase);
            if (layer.pin()!=null) {
                pin=pose.point(layer.pin().u(),layer.pin().v());
                if (rig.linkage()==Linkage.SIEVE) {
                    for(double u:new double[]{.18,.82}) {
                        var eye=pose.point(u,.09);
                        hang(ink,layer.area().x()+u*layer.area().w(),PEG,eye.x(),eye.y());
                    }
                }
            }
            if (pose.angle()!=0) ink.pivot(pose.cx(),pose.cy(),pose.angle());
            if (world!=null) world.drive(layer,pose,index,pitch);
            else ink.layer(layer,pose.x(),pose.y(),pose.w(),pose.h());
            if(layer.vessel()!=null && glass!=null)glass.vial(ink,pose,layer.vessel());
            if (pose.angle()!=0) ink.pop();
        }
        // The cover clears even the last keyed nut. A missing output or a
        // burst of particles must never move the glass towards the observer.
        if (world!=null) world.plane(DriveCasting.cover(world));
        return pin;
    }

    static boolean active(Layer layer,Rig rig,double turn,boolean moving,boolean loaded,
                          boolean output,boolean fault,boolean heating) {
        // A coasting shaft must never relight a furnace under a hold or fault.
        boolean thermal=layer.motion()==Motion.HEAT || rig.firebox() && layer.motion()==Motion.PULSE;
        if(!visible(layer,thermal?heating && !fault:moving,loaded,output,fault))return false;
        if(layer.motion()!=Motion.IMPACT)return layer.motion()!=Motion.FALL || moving;
        double phase=turn*layer.speed()+layer.offset();
        return moving && phase-floor(phase)<=.12;
    }

    static boolean visible(Layer layer,boolean moving,boolean loaded,boolean output,boolean fault) {
        if ((layer.motion()==Motion.HEAT || layer.motion()==Motion.PULSE) && !moving) return false;
        return switch(layer.when()) {
            case ALWAYS -> true;
            case WORKING -> moving;
            case LOADED -> moving || loaded;
            case OUTPUT -> output;
            case FAULT -> fault;
        };
    }

    static boolean stocked(java.util.List<MachinePanel.Buffer> wells) {
        for (var well:wells) if (!well.stack().isEmpty() || well.fill()>0) return true;
        return false;
    }

    private static void falling(InstrumentCanvas ink,Layer layer,double phase) {
        var a=layer.area();
        int n=Math.clamp(a.w()/2,12,56);
        for(int i=0;i<n;i++) {
            double drop=phase*1.63+(i*13%43)*.0232558;
            double t=drop-floor(drop);
            double size=.85+(i*19%7)*.24;
            double x=a.x()+a.w()*(.06+.88*((i*29)%47)/47.)+sin((phase-t)*2*PI)*2.1;
            double y=a.y()+t*t*(a.h()-size);
            ink.layer(layer,x,y,size,size);
        }
    }

    private static void crank(InstrumentCanvas ink,double cx,double cy,double x,double y,double a,double pressure,double travel,double reach) {
        double r=21;
        ink.die(FLYWHEEL,cx-22,cy-24,46,49);
        double radius=min(16,reach*3);
        double px=cx+sin(a+.87)*radius,py=cy+cos(a+.87)*radius;
        // The coupler follows the transformed eye of the driven part.
        rod(ink,x,y,px,py,6);
        ink.die(BOLT,x-4.5,y-4.55,9,9);
        ink.die(BOLT,px-4.5,py-4.55,9,9);
        double theta=a+toRadians(pressure*travel*.035);
        double hx=cx+4+cos(theta+.18)*r,hy=cy+sin(theta+.18)*r;
        rod(ink,cx+4,cy,hx,hy,9.6);
        ink.die(HUB,cx-3.8,cy-7.5,15,15);
        ink.mounted(RackSprite.CRANK,hx-4,hy-7.6,24.8,15.2,12);
    }

    private static void rod(InstrumentCanvas ink,double x,double y,double u,double v,double height) {
        double span=hypot(v-y,u-x);
        ink.pivot(x,y,toDegrees(atan2(v-y,u-x)));
        ink.die(ROD,x-span*.092,y-height*.5,span*1.184,height);
        ink.pop();
    }

    static void firebox(CabinetInk ink,double x,double y,double w,double h,InstrumentMotion m) {
        ink.push(x,y,w/84,h/42);
        ink.die(CHAMBER,0,0);ink.die(GLASS,15,11);
        if (m.heating()) {
            double phase=m.phase()*2*PI;
            double light=.89+.08*sin(14*phase)+.03*cos(19*phase);
            ink.shade(FIRE,15,11,54,21,0xffffff,light);
            ink.shade(HALO,9,4,65,34,0xffb446,.57);
            if (m.moving()) for(int i=0;i<17;i++) {
                double f=m.phase()*(5+i%4)+i*.971;
                double u=18+(i*23%46)+sin(f*PI)*.95;
                double b=f-floor(f);
                double edge=1.65+1.24*cos(f*2);
                ink.tile(u,28-14*b,edge,edge,(int)(213*(1-b))<<24|0xffee47);
            }
        }
        ink.pop();
    }
}
