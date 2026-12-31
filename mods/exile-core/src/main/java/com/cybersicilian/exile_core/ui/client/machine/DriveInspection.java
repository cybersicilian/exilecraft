package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.PressGuide.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;

/** Resolve an object under glass. This only refines the label on an existing
 * sight. No component gets its own action, inventory access or network request. */
record DriveInspection(Rig rig,ConsoleSkin skin,double turn,boolean moving,
                       boolean loaded,boolean output,boolean fault,boolean heating) {
    static final String WORK="work";

    static DriveInspection of(InstrumentMotion m,MachinePanel p) {
        return new DriveInspection(m.rig,m.skin,m.phase(),m.moving(),MachineDrive.stocked(p.flow().in()),
                MachineDrive.stocked(p.flow().out()),InstrumentMotion.fault(p),m.heating());
    }
    static DriveInspection of(PlateMotion m,Plate p,ConsoleSkin skin) {
        int load=p.glance().load();
        return new DriveInspection(m.rig,skin,m.phase(),m.visibleMotion(),(load&1)!=0,(load&2)!=0,
                PlateMotion.fault(m.state()),m.heating());
    }

    String through(Area box,boolean world,double feeds,double px,double py) {
        if(!box.has(px,py))return WORK;
        var stroke=PressWindow.stroke(rig,skin.radiance(),turn,heating && !fault);
        if(stroke!=null) {
            var fit=world?PressWindow.fit(box).view():DriveView.section(box);
            if(min(fit.sx(),fit.sy())>=.05) {
                var a=fit.local(px,py);
                double tube=Double.isFinite(feeds)?(feeds-fit.y())/fit.sy():37;
                return press(stroke,a.x(),a.y(),world,tube);
            }
        }
        return layers(world?DriveView.housing(box,true):DriveView.cabinet(box),px,py);
    }

    String bank(DriveView view,boolean hand,double px,double py) {
        if(!hand && PressWindow.parts(rig,skin.radiance())!=null)
            return through(view.crop(),false,Double.NaN,px,py);
        return layers(view,px,py);
    }

    String layers(DriveView view,double px,double py) {
        if(view.sx()<=0 || view.sy()<=0)return WORK;
        var pt=view.local(px,py);
        return at(pt.x(),pt.y());
    }

    String at(double x,double y) {
        // Reverse painter order. Air between spokes does not hide the part beneath.
        var parts=rig.layers();
        for(int i=parts.size()-1;i>=0;i--) {
            var l=parts.get(i);
            boolean suspended=l.pin()!=null && rig.linkage()==Linkage.SIEVE;
            if(l.component().isEmpty() && !suspended)continue;
            if(!MachineDrive.active(l,rig,turn,moving,loaded,output,fault,heating))continue;
            var pose=InstrumentPose.of(l,turn*l.speed()+l.offset());
            var p=pose.local(x,y);
            if(!l.component().isEmpty() && DriveMask.contains(l,p.x(),p.y()))return l.component();
            if(suspended && (strap(l,pose,.18,x,y) || strap(l,pose,.82,x,y)))return "part_suspension";
        }
        return WORK;
    }
    private static boolean strap(Layer layer,InstrumentPose pose,double u,double x,double y) {
        var eye=pose.point(u,.09);
        double ax=layer.area().x()+u*layer.area().w(),ay=MachineDrive.PEG;
        double dx=eye.x()-ax,dy=eye.y()-ay;
        double t=clamp(((x-ax)*dx+(y-ay)*dy)/max(.001,dx*dx+dy*dy),0,1);
        return hypot(x-ax-t*dx,y-ay-t*dy)<=2.9;
    }

    /** The press replaces the printed layers with real slides, pane and pipework.
     * A gap between the dies stays a gap throughout the cycle. */
    static String press(PressWindow.Stroke d,double x,double y,boolean world,double feed) {
        double jaw=d.jaw(),dx=abs(x-80),dy=abs(y-37),edge=80-dx;
        if(y>=BASE && y<BASE+15 && dx<66)return "part_bed";
        if(y>=jaw && y<jaw+SHOE && x>=RAM_LEFT && x<RAM_RIGHT)return "part_ram";
        double post=abs(dx-HALF);
        if(y>=jaw+COLLAR_INSET && y<jaw+COLLAR_INSET+COLLAR && post<OUTER)return "part_collar";
        if(y>=CAP && y<FOOT && post<BORE)return "part_guide";
        if(y>=FOOT && y<BASE && post<8.3)return "part_guide";
        if(y>=SEAL && y<jaw && dx<10.8)return "part_piston";
        if(y>=CAP-1 && y<SEAL && dx<16)return "part_seal";
        if(y>=CAP || y<0)return WORK;
        if(hypot(edge-(world?24.1:23.6),dy-(world?21.3:22))<=3.3)return "part_bolt";
        if(dx<d.rx() && dy<d.ry())return "part_glass";
        double rim=world?4.8:8;
        if(dx<d.rx()+rim && dy<d.ry()+rim)return "part_rim";
        if(world) {
            if(edge>=0 && edge<19 && (dy<=6.5 || dy<=10.5 &&
                    (abs(edge-7)<3.3 || abs(edge-17)<3.3)))return "part_pipe";
        } else {
            double seam=clamp(feed,32,53);
            if(edge<=10 && (abs(y-seam)<8 && edge>=0 || abs(y-feed)<6.4 ||
                    edge>=.5 && y>=min(seam,feed) && y<=max(seam,feed)))return "part_pipe";
        }
        return edge>=10 && y>=2?"part_chamber":WORK;
    }
}
