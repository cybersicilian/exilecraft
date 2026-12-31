package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.ServiceLayout.Joint;
import com.cybersicilian.exile_core.ui.client.machine.ServiceTab.SourceKind;

/** The backplane is cut before the devices are fitted. A break in the casting,
 * a window or a rib terminates a run. Each bank has its own lugs. No hit regions. */
final class EtchedLinks {
    private EtchedLinks() {}

    static void fit(InstrumentCanvas ink,ServiceLayout.Drawing layout,MachinePanel panel,InstrumentMotion motion) {
        var mounts=layout.panel().entries();
        if (mounts.size()<2) return;
        if (!layout.columns().isEmpty()) {
            for (var mount:mounts) {
                var a=mount.tile();
                for (var rib:layout.columns()) {
                    if(rib==a.x()-2 || rib==a.end()+2)
                        branch(ink,a,rib,land(mount,motion,rib>a.cx()),panel);
                }
            }
            return;
        }
        for(var left:mounts) for(var right:mounts) {
            Area a=left.tile(),b=right.tile();
            if(b.x()<a.end() || b.x()-a.end()>12 || abs(a.cy()-b.cy())>2 || min(a.h(),b.h())<60)continue;
            double start=a.cx()+land(left,motion,true);
            double end=b.cx()-land(right,motion,false);
            double joint=(a.end()+b.x())*.5;
            if (joint-start<12 || end-joint<12) continue;
            connect(ink,start,end,joint,(a.cy()+b.cy())*.5,layout.coupling(),panel);
        }
    }

    /** Land under actual fittings. Scale follows the gesture, including per-device overrides. */
    private static double land(RackLayout.Mount<ServiceRack.Item> mount,InstrumentMotion motion,boolean right) {
        var source=mount.value().source();
        Area tile=mount.tile();
        double s=RackLayout.Plane.fit(tile,1).scale();
        if(source.kind()==SourceKind.CONTROL)for(var sw:motion.fittings)if(sw.id().equals(source.key())) {
            double reach=switch(sw.shape()) {
                case PULL_CORD -> right?27:1;
                case PLUNGER -> right?30:23;
                case CRANK,REVERSER,SLIDE_GATE,SELECTOR,FEED_RATE,LIMITS,THUMBWHEELS -> 36;
                default -> 30;
            };
            return s*sw.scale()*reach;
        }
        if(source.kind()==SourceKind.METER)for(var dial:motion.gauges)if(dial.id().equals(source.key())) {
            double reach=switch(dial.face()) {
                case TANK -> 13;
                case HEAT -> 8;
                case PRESSURE,SPEED,CYCLE -> 22;
                case SIGNAL,FLOW,CHARGE,OUTPUT,HISTORY,LOAD,BALANCE -> 32;
                default -> 21;
            };
            return s*dial.scale()*reach;
        }
        return switch(source.kind()) {
            case PORT,CHANNEL -> 12*s;
            case INPUT,OUTPUT -> 16*min(1.28,s);
            case GAUGE -> .34*min(127,min(tile.w()-14,tile.h()-14));
            default -> 19*s;
        };
    }

    /** A pair of etched conductors crimped into one side of a rib. A steady
     * inlay is structural. It does not advertise state or cross an independent lane. */
    private static void branch(InstrumentCanvas ink,Area a,int rib,double land,MachinePanel panel) {
        double sign=rib<a.cx()?1:-1;
        double end=a.cx()-sign*land,space=(end-rib)*sign;
        if(space<6)return;
        int metal=DisplayCircuit.metal(panel.era());
        int wires=panel.era()==Era.HEARTH || space<22 ? 1 : 2;
        double join=rib+sign*min(12,space*.27),y=a.cy();
        for(int i=0;i<wires;i++) {
            double d=wires==1?0:i==0?-1:1;
            int colour=shade(metal,i==0?.78:.51);
            run(ink,colour,1.22,false,rib+1*sign,y+d*7,join,y+d*7,
                 join+sign*min(5,space*.09),y+d*2.73,end,y+d*2.73);
        }
        if(space<18)return;
        if(ink instanceof WorldInk w)w.plane(2.13);
        double cx=rib+sign*5.75;
        ink.tile(cx-3,y-10,6,20,0xff0c0806);
        ink.tile(cx-2.3,y-9,4.6,18,shade(metal,.6));
        ink.tile(cx-1.96,y-9,.88,18,shade(metal,1.23));
        for(int k=0;k<wires;k++) {
            double yy=y+(wires==1?0:k==0?-7:7);
            ink.tile(cx-2.5,yy-1.27,5.1,2.54,shade(metal,1.2));
            ink.tile(cx-1.4,yy-.15,4.2,1.32,shade(metal,.7));
        }
        if(wires>1)ink.die(InstrumentSprite.SCREW,cx-2.72,y-2.72,5.44,5.44);
    }

    private static void connect(InstrumentCanvas ink,double x,double end,double centre,double y,
                                Joint joint,MachinePanel panel) {
        boolean lit=panel.era()==Era.STAR && InstrumentMotion.running(panel);
        int copper=DisplayCircuit.metal(panel.era());
        int lanes=panel.era()==Era.HEARTH?1:2;
        double pitch=joint==Joint.WIRE?3.6:4.8;
        for(int k=0;k<lanes;k++) {
            double dy=lanes==1?0:k==0?-pitch:pitch;
            boolean glow=lit && k==0;
            int metal=glow?0xff58cec1:k==0?copper:shade(copper,.72);
            double bend=centre+(k==0?-1.5:1.5),h=y+dy*1.32;
            double level=lanes==1?h:y+dy*.54;
            double width=joint==Joint.WIRE?1.08:1.55;
            run(ink,metal,width,glow,x,level,bend-9,level,bend-5,h,bend+5,h,bend+9,level,end,level);
        }
        // A retaining strap catches the cut ends. It does not signal a server connection.
        double h=lanes==1?4.6:pitch*1.32+3.7;
        if(ink instanceof WorldInk w)w.plane(w.close?2.44:1.64);
        ink.tile(centre-3.6,y-h,7.2,2*h,0xff110c09);
        ink.tile(centre-2.6,y-h+.8,5.2,2*h-1.6,shade(copper,.68));
        ink.tile(centre-2.2,y-h+.95,1,2*h-2,shade(copper,1.36));
        ink.tile(centre-1,y-1.3,2.5,2.5,0xff29180b);
        if(lanes==2 && (!(ink instanceof WorldInk w) || w.close))for(int sign:new int[]{1,-1})
            ink.tile(centre-3.3,y+sign*pitch*1.32-.58,6.6,1.16,shade(copper,1.12));
        ink.tile(centre-.75,y-1,1.7,.9,shade(copper,1.4));
    }

    private static void run(InstrumentCanvas ink,int metal,double width,boolean glow,double... v) {
        for(int i=2;i<v.length;i+=2) {
            double x=v[i-2],y=v[i-1],dx=v[i]-x,dy=v[i+1]-y;
            double len=hypot(dx,dy);
            if(len<.05)continue;
            ink.pivot(x,y,toDegrees(atan2(dy,dx)));
            if(ink instanceof WorldInk w)w.plane(1.82);
            ink.tile(x-.3,y-width*.5-.85,len+.6,width+2,0xff0b0908);
            ink.tile(x-.25,y-width*.5,len+.5,width,shade(metal,.77));
            ink.tile(x-.25,y-width*.5,len+.5,width*.46,shade(metal,1.28));
            if(glow && ink instanceof WorldInk w)w.solid(x,y-.25,len,.54,2.04,metal,0xf000f0);
            ink.pop();
        }
    }
}
