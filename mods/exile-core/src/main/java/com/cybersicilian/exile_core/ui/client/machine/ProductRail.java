package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;

/** A shallow product channel. The route gives a parcel centre, the
 * deck is the bearing surface, and the pusher is part of its clearance.
 * A retained lot, a newly made lot and a removal occupy different strips. */
final class ProductRail {
    private ProductRail() {}

    static void draw(WorkshopFrame f,String lane,Predicate<Goods> accepts,boolean paid,
                     double appear,double move) {
        var landed=new PassCargo.Rack(5);
        var mobile=new PassCargo.Rack(5);
        var lifted=new PassCargo.Rack(5);
        LineMotion.table(f,paid,(g,incoming,index,total,job)->{
            if (accepts.test(g)) (incoming?mobile:landed).add(g);
        });
        double fade=0;
        for (var e:f.events) {
            if (!e.type().equals("stock_out") || e.count()<=0 || e.from()==null || e.to()!=null ||
                    f.paired(e,false)) continue;
            var g=new Goods(e.sample(),e.count());
            if (!g.empty() && accepts.test(g)) {
                lifted.add(g);
                fade=max(fade,1-during(e.fraction(f.tick,f.partial),.48,1));
            }
        }
        var guide=f.route.run(lane);
        var end=guide.path().getLast();
        double top=f.limit("deck_top");
        int strips=(landed.empty()?0:1)+(lifted.empty()?0:1)+(mobile.empty()?0:1);
        if (strips==0) return;
        double width=2.92/strips;
        double x=-1.46+width*.5;
        if (!landed.empty()) {
            seat(f,landed,end,top,width,x,1);
            x+=width;
        }
        if (!lifted.empty()) {
            // Manual removal is visible only at the measured lip. An event
            // with no recipient position does not imply an outbound route.
            seat(f,lifted,end,top,width,x,fade);
            x+=width;
        }
        if (!mobile.empty() && appear>.001) {
            var p=guide.at(move);
            seat(f,mobile,p,top,width,x,appear);
            if (f.route.kind()==PhysicalRoute.Kind.DISSOLVING_PLANT) {
                // A comb unfolds from the moving back stop within its strip.
                // Its working face travels with the actual crystals.
                double rise=1.13*unit(appear)*(1-during(move,.55,1));
                if (rise>.002) f.m.box(f.m.edge,new Vec3(p.x+x,top+1.105+rise*.5,p.z-1.31),
                        width-.10,rise,.22);
            }
        }
    }

    static void seat(WorkshopFrame f,PassCargo.Rack rack,Vec3 p,double top,double width,double x,double height) {
        double shoe=.375;
        var foot=new Vec3(p.x+x,top,p.z);
        f.m.box(f.m.shaft,foot.add(0,shoe*.5,0),width-.02,shoe,2.92);
        f.m.box(f.m.edge,foot.add(0,.74,-1.31),width-.05,.73,.26);
        rack.draw(f,foot.add(0,shoe,.1),width-.07,2.45,2.58*unit(height));
    }

    static void feed(WorkshopFrame f,boolean paid,double t) {
        var held=new PassCargo.Rack(3);
        var batch=new PassCargo.Rack(3);
        held.add(f.view.bed());
        if (paid && t<.34) for (var g:f.job.inputs()) batch.add(g);
        boolean split=!held.empty() && !batch.empty();
        double side=split?.73:0,w=split?1.46:2.92;
        double top=f.limit("feed_top");
        if (!held.empty()) seat(f,held,f.at("inlet"),top,w,-side,1);
        // A pair of shutters at the inner stop. Keep the pivots above the
        // shoe and behind the deepest parcel, inside the 3 px opening.
        double open=paid?stroke(t,0,.11,.31,.42):0;
        var joint=f.at("work").add(0,-.70,-1.408);
        for (int d:new int[]{-1,1}) {
            double width=1.415-1.28*open;
            var edge=joint.add(d*(1.43-width*.5),0,0);
            f.m.box(f.m.brace,edge,width,.8,.08);
            f.m.box(f.m.edge,edge.add(0,.47,0),width,.14,.12);
        }
        if (batch.empty()) return;
        var feed=f.on("feed",during(t,.055,.30));
        // Reverse the pusher on a negative-z feed. Keep its face attached
        // to the back of the shoe all the way to the sealed lip.
        var foot=new Vec3(feed.x+side,top,feed.z);
        f.m.box(f.m.shaft,foot.add(0,.1875,0),w-.02,.375,2.92);
        f.m.box(f.m.edge,foot.add(0,.72,1.31),w-.05,.69,.26);
        batch.draw(f,foot.add(0,.375,-.1),w-.07,2.45,2.58*(1-during(t,.29,.34)));
    }
}
