package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.world.phys.Vec3;

/** Track, plunge and kerf share one paid pass. Preserve the authored guide
 * trough under the rotating tooth, including its swept corner radius. */
final class MasonryRig {
    private MasonryRig() {}
    static double lower(double t) { return stroke(t,.225,.297,.625,.677); }
    static double advance(double t) {
        return WorkStroke.SCREEN.progress(t,.289,.634)*(1-during(t,.70,.956));
    }

    static CarrierPose draw(WorkshopFrame f,double t) {
        double cut=advance(t),reach=lower(t);
        double spindle=TAU*4*WorkStroke.SCREEN.progress(t,.135,.724);
        var axis=f.on("advance",cut);
        double drop=-reach*f.limit("plunge");
        var centre=axis.add(0,drop,0);
        var drive=f.at("drive");
        var joint=new Vec3(centre.x,centre.y,drive.z);
        var elbow=new Vec3(drive.x,centre.y,drive.z);
        // Telescoping splines carry the drive to the moving arbor.
        f.m.rod(f.m.frame,drive,elbow,.55);
        f.m.rod(f.m.shaft,elbow,joint,.43);
        f.m.rod(f.m.edge,joint,centre,.42);
        f.s.wheel(f.m.shaft,joint,X,Y,2.18,.46,spindle,0);
        if (f.s.detail) f.s.wheel(f.m.edge,elbow,X,Y,1.67,.42,-spindle,0);
        var load=f.input();
        if (!f.view.bed().empty()) {
            var p=f.at("inlet").add(0,.89,0);
            // The rough block is separate from the dressed stone in flight.
            f.place(f.view.bed(),p,4,1.78,8,0,0,false);
        }
        if (t>0 && t<.673 && !load.empty()) {
            double feed=WorkStroke.SCREEN.progress(t,.008,.212);
            var base=f.on("feed",feed);
            double length=4+14*feed;
            var finish=WorkStock.chip(load.sample(),f.s.light);
            if (!f.view.bed().empty()) {
                // Clamp the pusher's back behind a .16 px shoulder beyond
                // the waiting block. Its .44 px thickness is part of the sweep.
                double tail=f.at("inlet").x+2+.16+.44;
                base=base.add(max(0,tail-(base.x-length*.5)),0,0);
            }
            // The unplunged arbor clears 1.9101 px above the rails at
            // its lowest tooth. All occupied courses are below that plane.
            double h=1.72,w=8.3;
            double start=base.x-length*.5;
            double line=t<.29?0:clamp(axis.x-start,0,length);
            if (finish==null) {
                f.place(load,base.add(0,h*.5,0),length,h,w,0,0,false);
            } else {
                // Only a single material surface exists in front of the blade.
                // The kerf opens between the runners behind the advancing tooth.
                if (line<length) f.m.box(finish,new Vec3(start+(line+length)*.5,base.y+h*.5,base.z),
                        length-line,h,w);
                if (line>0) {
                    double gap=1.48;
                    for (int side:new int[]{-1,1}) {
                        double width=w*.5-gap;
                        var p=new Vec3(start+line*.5,base.y+h*.5,base.z+side*(gap+width*.5));
                        f.m.box(finish,p,line,h,width);
                    }
                }
                f.m.box(f.m.frame,new Vec3(start-.22,base.y+.65,base.z),.44,1.3,w);
            }
        }
        boolean polish=f.job.outputs().stream().anyMatch(g->HandMotion.form(g).contains("polished"));
        double delivered=WorkStroke.SCREEN.progress(t,.678,.98);
        LineMotion.table(f,t>0,(goods,moving,index,places,dispatch)->{
            if (moving && t<.673) return;
            var p=moving?f.on("discharge",delivered):f.at("bin");
            double pitch=8.16/places;
            double dz=(index+.5-places*.5)*pitch;
            String form=HandMotion.form(goods);
            boolean brick=form.contains("brick") || form.contains("tile");
            int pieces=min(goods.units(),brick?4:2);
            double step=7.45/max(pieces,1);
            for (int i=0;i<pieces;i++) {
                double h=brick?1.51:1.72;
                var item=WorkshopFrame.group(goods,i,pieces);
                f.place(item,p.add(step*(i+.5-pieces*.5),h*.5,dz),step*.98,h,pitch*.96,0,0,false);
            }
        });
        if (polish && t>.675 && t<.974 && !f.job.unshipped().isEmpty()) {
            var p=f.on("discharge",delivered).add(0,1.72+.39,0);
            var bearing=p.add(0,2.4,0);
            f.m.rod(f.m.frame,p,bearing,.39);
            f.s.wheel(f.m.edge,p,Z,X,2.17,.78,TAU*delivered*3,0);
        }
        return new CarrierPose((float)(cut*f.limit("travel_x")),new Vec3(0,drop,0),0,(float)toDegrees(spindle));
    }
}
