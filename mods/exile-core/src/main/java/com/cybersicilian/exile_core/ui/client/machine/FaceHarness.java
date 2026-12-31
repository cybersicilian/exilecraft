package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.FaceLayout.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.ArrayList;
import java.util.List;

/** Connections cut into an individual face. A lead ends at a physical case.
 * No indication of flow or automatic port access is implied by the conduit. */
final class FaceHarness {
    private FaceHarness() {}

    record Link(Pocket left,Pocket right,double top,double bottom) {}

    /** Resolve separately for each row, even when a tall meter serves two short banks.
     * Only straight, unobstructed runs are allowed. A disconnected fitting still blocks a run. */
    static List<Link> cut(List<Pocket> parts) {
        var result=new ArrayList<Link>();
        for(var left:parts)for(var right:parts) {
            Area a=left.box(),b=right.box();
            if(a.end()>b.x() || !left.wired() || !right.wired())continue;
            double top=max(a.y(),b.y())+12;
            double bottom=min(clear(left),clear(right))-12;
            if(bottom-top<12)continue;
            if(parts.stream().anyMatch(p->p!=left && p!=right && p.box().x()<b.x() && p.box().end()>a.end()
                    && p.box().y()<bottom+9 && p.box().bottom()>top-9))continue;
            result.add(new Link(left,right,top,bottom));
        }
        return List.copyOf(result);
    }

    private static double clear(Pocket p) {
        return p.box().bottom()-switch(p.style()) {
            case CONTROL -> legend(p.box());
            case CARVED -> 25;
            case ENAMEL,ROUND -> 17;
            case REGISTER -> 7;
            case GLASS,CELLS -> SupplyFace.band(p.box());
            default -> 0;
        };
    }

    static int legend(Area b) { return clamp(b.h()/6,16,23); }

    static void fit(WorldInk ink,FaceLayout face,Era era,boolean press) {
        int metal=DisplayCircuit.metal(era);
        boolean lit=ink.energized && era==Era.STAR;
        for(var join:face.links()) {
            var a=join.left();
            var b=join.right();
            var engine=a.style()==Style.APERTURE?a:b.style()==Style.APERTURE?b:null;
            var gauge=a==engine?b:a;
            double x=terminal(a,1),end=terminal(b,-1);
            double y=(join.top()+join.bottom())*.5;
            if(press && engine!=null) {
                var fit=PressWindow.fit(engine.box());
                double port=fit.outlet(engine==a?1:-1);
                double axis=fit.axis();
                // Never extend a pipe across a label if the aperture is moved.
                if(axis>=join.top() && axis<=join.bottom()) {
                    if(engine==a)x=port;else end=port;
                    y=axis;
                    if(gauge.style()==Style.GLASS) {
                        conduit(ink,x,end,y,fit.scale(),engine==a);
                        continue;
                    }
                }
            }
            if(end-x>=5) {
                pair(ink,x,end,y,metal,lit,era==Era.HEARTH);
                tap(ink,a,x,y,metal);
                tap(ink,b,end,y,metal);
            }
        }
    }

    private static double terminal(Pocket p,int sign) {
        var box=p.box();
        double edge=switch(p.style()) {
            case GLASS -> box.w()>=83?min(92,box.w()-10)*.5-3:18;
            case CELLS -> box.w()*.5-12;
            case CONTROL -> min((box.h()-legend(box)-10)*.62,box.w()*.34);
            case APERTURE -> box.w()*.5-3;
            case ROUND -> PanelMeters.diameter(box)*.407;
            case METER -> min(box.w()*.23,box.h()*.34);
            default -> box.w()*.5-6;
        };
        return box.cx()+sign*edge;
    }

    // An off-axis terminal must return to the actual dial, including a single
    // tall gauge coupled to a pair of smaller instruments in adjacent rows.
    private static void tap(WorldInk ink,Pocket p,double x,double y,int metal) {
        if(p.style()!=Style.ROUND || !ink.close)return;
        double centre=p.box().cy()-PanelMeters.diameter(p.box())*.018;
        if(abs(y-centre)<PanelMeters.diameter(p.box())*.20)return;
        DisplayCircuit.path(ink,1,metal,3,false,x,y-8,x,y+8);
        DisplayCircuit.path(ink,1,metal,3,false,x,y,x,centre);
        DisplayCircuit.pad(ink,x,y,metal,3.3);
    }

    private static void pair(WorldInk ink,double start,double end,double y,int metal,boolean lit,boolean timber) {
        double middle=(start+end)*.5;
        double cut=min(11,(end-start)*.33);
        int count=timber || !ink.close?1:2;
        for(int i=0;i<count;i++) {
            double d=count==1?0:i==0?-1:1;
            double a=y+3.2*d,b=y+7*d;
            boolean glow=lit && i==0;
            int tone=glow?0xff5edccc:i==0?metal:shade(metal,.79);
            if(!ink.close)DisplayCircuit.path(ink,1,tone,3.6,glow,start,y,end,y);
            else DisplayCircuit.path(ink,1,tone,timber?3.6:2,glow,start,a,middle-cut,a,
                    middle-cut*.53,b,middle+cut*.53,b,middle+cut,a,end,a);
        }
        if(!ink.close || end-start<19)return;
        double h=timber?5.3:10.4;
        int alloy=alloy(ink);
        ink.mould.shoe(middle-3.6,y-h,7.2,h*2,1.7,3.8,iron(ink),alloy);
        ink.solid(middle-2.1,y-h+.5,1.2,h*2-1,3.89,shade(alloy,1.55),ink.print);
        ink.solid(middle-1.6,y-1.5,3.2,3,4.03,0xff271b14,ink.light);
        ink.solid(middle-.83,y-.8,1.66,1.33,4.1,shade(alloy,1.62),ink.print);
    }

    private static void conduit(WorldInk ink,double x,double end,double y,double scale,boolean output) {
        double len=end-x;
        if(len<.5)return;
        double h=clamp(13*scale,6,16);
        int brass=alloy(ink),metal=iron(ink);
        ink.solid(x,y-h*.39,len,h+3,1.18,shade(metal,.31),ink.light);
        ConsoleFace.tube(ink,x,y-h*.5,len,h,shade(brass,.88));
        if(!ink.close || len<13)return;
        double sleeve=output?end-10:x+4;
        ink.mould.shoe(sleeve,y-h*.82,6,h*1.64,2,10.6,shade(metal,.69),brass);
        ink.solid(sleeve+1,y-h*.71,1.7,h*1.42,10.78,shade(brass,1.54),ink.print);
        if(len>35) {
            double mid=x+len*.5;
            for(int sign:new int[]{-1,1}) {
                double clamp=mid+sign*3.2-1.5;
                ink.slab(clamp,y-h*.65,3,h*1.3,4,10.24,metal,shade(metal,1.3));
                ink.solid(clamp+.26,y-h*.55,.8,h*1.05,10.38,shade(brass,1.43),ink.print);
            }
        }
    }
}
