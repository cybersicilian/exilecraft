package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;

/** One count, one species and two independent, witnessed transfer directions.
 * The elevator, head and meter are sized by the actual shaft and throat. */
final class GrainTower {
    private GrainTower() {}

    static double gate(ActivityState a,long tick,float partial) {
        double open=0;
        for (var e:a.events(tick)) if (exit(e)) {
            double t=e.fraction(tick,partial);
            open=max(open,stroke(t,0,.19,.825,1));
        }
        return open;
    }

    private static boolean exit(ActivityPulse e) {
        return e.type().equals("silo_out") && BlockPos.ZERO.equals(e.from()) && e.count()>0
                && e.item()!=null && e.value()>=0;
    }

    static CarrierPose draw(WorkshopFrame f) {
        var stored=f.activity.store;
        var stack=stored.isEmpty()?Goods.EMPTY:stored.getFirst();
        int n=stack.units();
        var sample=f.activity.sample;
        int capacity="silo".equals(sample.getString("kind"))?sample.getInt("capacity"):0;
        var in=f.latest("silo_in");
        boolean incoming=in!=null && in.to()!=null && PhysicalRoute.cell(in.to()).equals(f.at("hatch"))
                && in.count()>0 && in.value()==n && in.count()<=n && !stack.empty()
                && BuiltInRegistries.ITEM.getKey(stack.sample().getItem()).equals(in.item())
                && !f.paired(in,true);
        var out=f.latest("silo_out");
        double aperture=gate(f.activity,f.tick,f.partial);
        double rise=aperture*f.limit("travel_y");
        boolean tall=f.limit("height")>=80;
        boolean largest=f.limit("height")>=112;
        double t=incoming?in.fraction(f.tick,f.partial):1;
        double tip=tall?.54:0;
        double fill=incoming && !f.reduced?n-in.count()*(1-during(t,.72,.96)):n;
        if (capacity>0 && !stack.empty()) sight(f,stack,fill/capacity);
        if (tall && f.s.detail) elevator(f,incoming && !f.reduced?WorkshopFrame.part(stack,in.count()):Goods.EMPTY,t);
        if (incoming && !f.reduced && t>=tip && t<.96) {
            double travel=during(t,tip,.96);
            var seat=f.on("feed",travel);
            var grain=WorkshopFrame.part(stack,in.count());
            // The return leg is empty before the head is supplied.
            if (largest) {
                double turn=travel*TAU;
                var at=f.at("hatch");
                f.s.ring(f.m.frame,at,X,Z,3.32,.37,.52);
                f.m.rod(f.m.shaft,at.add(0,-1,0),at.add(0,1,0),.22);
                f.m.rod(f.m.edge,at,at.add(radial(X,Z,turn).scale(3.16)),.16);
            }
            double wide=min(2.35,1.+sqrt(in.count())*.17);
            double offset=largest?1.91:0;
            var q=seat.add(radial(X,Z,travel*TAU+PI*.5).scale(offset));
            f.place(grain,q,wide,wide*.77,wide,0,0,false);
        }
        if (out!=null && exit(out) && !f.paired(out,false)) {
            double progress=out.fraction(f.tick,f.partial);
            if (largest && f.s.detail) screw(f,f.reduced?0:during(progress,0,.82)*2*TAU);
            if (rise>=f.limit("gate_lift") && progress>=.19 && progress<.825) {
                var item=out.sample();
                if (!item.isEmpty()) discharge(f,new Goods(item,out.count()),progress,largest);
            }
        } else if (largest && f.s.detail) screw(f,0);
        return CarrierPose.turned(rise);
    }

    private static void sight(WorkshopFrame f,Goods goods,double ratio) {
        if (ratio<=0) return;
        var base=f.at("sight_base");
        double height=max(.05,(f.at("sight_top").y-base.y)*unit(ratio));
        var grain=WorkStock.chip(goods.sample(),f.s.light);
        double width=f.limit("sight_width")-.32;
        if (grain==null) {
            f.article(goods,base.add(0,min(width*.5,height*.5),0),min(width,height));
            return;
        }
        int cells=f.s.detail?min(14,(int)ceil(height/6)):1;
        for (int i=0;i<cells;i++)
            f.m.box(grain,base.add(0,height*(i+.5)/cells,0),width,height/cells,1.46);
        if (f.s.detail && ratio>1) f.m.box(f.m.edge,f.at("sight_top").add(0,-.31,1),width,.62,.3);
    }

    private static void elevator(WorkshopFrame f,Goods load,double t) {
        var track=f.route.run("bucket");
        var low=f.at("bucket_low");
        var high=f.at("bucket_high");
        double radius=f.limit("bucket_half");
        double lifted=during(t,.0,.48);
        double step=load.empty()?0:t<.48?lifted*low.distanceTo(high)/track.length():
                (low.distanceTo(high)+(track.length()-low.distanceTo(high))*during(t,.48,1))/track.length();
        for (int k=1;k<track.path().size();k++)
            f.m.rod(f.m.shaft,track.path().get(k-1).add(0,0,-.99),track.path().get(k).add(0,0,-.99),.1);
        int count=f.limit("height")>80?14:10;
        for (int i=0;i<count;i++) {
            var p=track.at((step+i/(double)count)%1);
            double tilt=i==0 && !load.empty()?stroke(t,.465,.536,.56,.66)*1.07:0;
            var across=radial(X,Y,tilt);
            var up=radial(Y,X.scale(-1),tilt);
            f.s.block(f.m.frame,p.add(up.scale(-.59)),across.scale(radius*.58),up.scale(.11),Z.scale(.73));
            for (int side:new int[]{-1,1})
                f.s.block(f.m.edge,p.add(across.scale(side*.65)),across.scale(.08),up.scale(.49),Z.scale(.73));
            if (i==0 && !load.empty() && t<.54 && !f.reduced) {
                var grain=WorkStock.chip(load.sample(),f.s.light);
                if (grain!=null)
                    f.s.block(grain,p.add(up.scale(-.03)),across.scale(.55),up.scale(.45),Z.scale(.61));
            }
        }
    }

    private static void screw(WorkshopFrame f,double angle) {
        var p=f.at("meter");
        for (int k=0;k<16;k++) {
            var c=p.add(0,0,-10+k*.75);
            f.s.arc(f.m.shaft,c,X,Y,1.46,.23,.72,angle+k*PI*.25,PI*.27,3);
        }
    }

    private static void discharge(WorkshopFrame f,Goods grain,double phase,boolean screw) {
        var run=f.route.run("discharge");
        double time=f.reduced?.68:during(phase,.19,.825);
        var p=run.at(time);
        double width=screw?1.66:2.43;
        double h=width*.78;
        if (p.z>f.at("heel").z) {
            p=p.add(0,-(f.limit("parcel_half")-h*.5)*(screw?during(p.z,10,14):during(p.z,-24,-22)),0);
        }
        f.place(grain,p,width,h,width,0,0,false);
    }
}
