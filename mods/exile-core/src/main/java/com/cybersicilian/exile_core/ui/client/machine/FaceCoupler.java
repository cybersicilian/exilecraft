package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.FaceLayout.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.ArrayList;
import java.util.List;

/** The short runs between rows and the shaft in an unoccupied crank bay.
 * No label is allowed between an upper fitting and its return. */
final class FaceCoupler {
    private FaceCoupler() {}

    record Drop(Pocket from,Pocket to,double x,double end) {}

    static List<Drop> routes(List<Pocket> parts) {
        var drops=new ArrayList<Drop>();
        for(var upper:parts) {
            if(!upper.wired() || upper.style()!=Style.APERTURE &&
                    upper.style()!=Style.GLASS && upper.style()!=Style.CELLS)continue;
            for(var lower:parts) {
                if(!lower.wired() || lower.style()!=Style.CONTROL)continue;
                var a=upper.box();
                var b=lower.box();
                double top=a.bottom(),bottom=b.y();
                if(top>bottom)continue;
                double left=max(a.x(),b.x())+14,right=min(a.end(),b.end())-14;
                if(right-left<13)continue;
                if(parts.stream().anyMatch(q->q!=upper && q!=lower && q.box().x()<right+8 &&
                        q.box().end()>left-8 && q.box().y()<bottom && q.box().bottom()>top))continue;
                double x=upper.style()==Style.GLASS?a.cx():clamp(b.cx(),left,right);
                double end=clamp(x,b.cx()-b.w()*.18,b.cx()+b.w()*.18);
                if(x>=left && x<=right && end>=left && end<=right)drops.add(new Drop(upper,lower,x,end));
            }
        }
        return List.copyOf(drops);
    }

    static void draw(WorldInk ink,FaceLayout face,Era era,boolean press) {
        if(!ink.close)return;
        boolean light=era==Era.STAR && ink.energized;
        int copper=DisplayCircuit.metal(era);
        for(var d:face.drops()) {
            var a=d.from().box();
            var b=d.to().box();
            double x=d.x(),end=d.end();
            double y=a.bottom()-10;
            if(press && d.from().style()==Style.APERTURE) {
                var fit=PressWindow.fit(a);
                x=clamp(x,a.cx()-57*fit.across(),a.cx()+57*fit.across());
                y=a.cy()+42*fit.scale();
            }
            double v=b.y()+(b.h()-FaceHarness.legend(b))*.45;
            double knee=min(v-6,y+max(7,(v-y)*.4));
            double turn=min(knee-y-1,min(v-knee-1,abs(x-end)*.5));
            int lanes=era==Era.HEARTH?1:2;
            for(int i=0;i<lanes;i++) {
                double u=lanes==1?0:i==0?-3.4:3.4;
                boolean lit=light && i==0;
                int tone=lit?0x69e8dc:i==0?copper:shade(copper,.73);
                double width=lanes==1?3.8:2.1;
                DisplayCircuit.path(ink,1,tone,width,lit,x+u,y,x+u,knee-turn,end+u,knee+turn,end+u,v);
            }
            if(a.bottom()+9<=b.y())DisplayCircuit.pad(ink,x,a.bottom()+3.2,alloy(ink),3.2);
        }
    }

    /** Occupies only the bare metal between the aperture edge and its crank.
     * The actual crank stroke drives both wheels. A preview drag exerts pressure
     * on the knob, without turning the transmission. */
    static void transmission(WorldInk ink,FaceLayout face,SwitchMotion handle) {
        if(!ink.close || handle==null || handle.binding.spec().shape()!=ControlRack.Shape.CRANK)return;
        Area engine=null,drive=null;
        for(var p:face.pockets()) {
            if(!p.wired())continue;
            if(p.style()==Style.APERTURE)engine=p.box();
            if(p.source().equals("control.drive"))drive=p.box();
        }
        if(engine==null || drive==null || engine.bottom()!=drive.y() || engine.end()!=drive.end())return;
        int span=drive.x()-engine.x();
        if(span<90)return;
        var area=new Area(engine.x(),drive.y(),span,drive.h());
        for(var other:face.pockets())if(area.touches(other.box()))return;
        var socket=ConsoleStation.placement(handle,FaceInstruments.bay(drive));
        double cy=socket.tile().cy();
        double r=SwitchJoints.RIM_RADIUS*socket.scale();
        if(span<r*2.95 || cy-r<area.y()+6)return;
        double cx=area.cx()-span*.12;
        int steel=iron(ink),gold=alloy(ink);
        // A keyed bearing under the mechanism, coupled to the hand wheel by
        // two runs of a tensioned belt with a fixed distance between centers.
        double axle=socket.tile().cx()+(SwitchJoints.RIM_X-50)*socket.scale();
        double left=min(r*.45,13);
        ink.mould.shoe(cx-left,area.y()-6,2*left,cy-area.y()+8,1.34,3.8,steel,shade(steel,1.23));
        ink.stockFace(cx-left*.25,area.y()+4,left*.50,cy-area.y()-6,3.86,gold);
        for(int sign=-1;sign<=1;sign+=2) {
            double line=cy+sign*r*.78;
            ink.slab(cx,line-2.5,axle-cx,5,1.3,1.95,0x1b1009,0x28150e);
            ink.solid(cx,line-1,axle-cx,1.45,2,shade(gold,.84),ink.light);
        }
        ink.plane(4);
        double a=handle.stroke()*360;
        ink.pivot(cx,cy,a);
        ink.push(cx-50*socket.scale(),cy-30*socket.scale(),socket.scale(),socket.scale());
        double radius=SwitchJoints.RIM_RADIUS;
        ink.mounted(RackSprite.FLYWHEEL,50-radius,30-radius,2*radius,2*radius,5.2);
        ink.pop();
        ink.pop();
        stud(ink,cx,cy,min(7,r*.2),steel);
        double x=area.x()+span*.78;
        ink.mould.shoe(x-5,cy-r-7,10,2*r+14,2.2,4.1,steel,shade(gold,.67));
        for(int sign=-1;sign<=1;sign+=2)stud(ink,x,cy+sign*(r+2),2.7,gold);
        ink.plane(3);
    }
}
