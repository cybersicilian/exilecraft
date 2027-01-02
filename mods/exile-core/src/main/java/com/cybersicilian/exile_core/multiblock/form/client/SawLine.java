package com.cybersicilian.exile_core.multiblock.form.client;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Sink;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.View;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Route;
import com.cybersicilian.exile_core.ui.client.machine.SawCarriage;
import javax.annotation.Nullable;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;

/** One kinematic sample drives the pushrod, cut, blade and material. The stock
 * before payment stays at its last confirmed feed fraction during an interruption.
 * After payment the returned carriage keeps the next log off the previous one. */
record SawLine(SawCarriage tool,Vec3 log,float slide,float angle,double cut,double out) {
    @Nullable static SawLine sample(FormedMasterBlockEntity master,@Nullable Route route,float partial) {
        if (route==null || route.action()!=ProcessRoutes.Action.SAW || master.getLevel()==null) return null;
        var saw=SawCarriage.installed(master);
        if (saw==null) return null;
        long now=master.getLevel().getGameTime();
        var view=ProcessDisplay.view(master,route);
        var paid=view.job();
        double age=paid.inputs().isEmpty()?1:paid.phase(now,partial);
        double feed=view.bed().empty()?0:ProcessDisplay.advance(master,now,partial);
        return solve(saw,route,age,feed,!view.bed().empty());
    }

    static SawLine solve(SawCarriage saw,Route route,double age,double feed,boolean loaded) {
        var home=route.feed().at();
        var stop=route.tool().at().add(saw.bite()-saw.length()*.5,0,0);
        if (home.x>=stop.x || home.x-saw.length()*.5<saw.nose()-.001
                || abs(home.y-stop.y)>.001 || abs(home.z-stop.z)>.001) return null;
        double cut=LinkedStock.ease(age/saw.retract());
        double exit=LinkedStock.ease(age/(saw.retract()*1.68));
        // Only the feed clock positions the next log. Expiry of the previous
        // payment must not move a held bed or rotate a stalled blade.
        double taken=loaded?clamp((feed-saw.retract())/(1-saw.retract()),0,1):0;
        var log=home.lerp(stop,LinkedStock.ease(taken));
        double nose=loaded?log.x-saw.length()*.5:saw.nose();
        if (cut<1) nose=stop.x-saw.length()*.5+(nose-stop.x+saw.length()*.5)*cut;
        double entry=loaded?clamp(feed,0,1):0;
        return new SawLine(saw,log,(float)(nose-saw.nose()),
                (float)(360*(saw.turns()*entry+cut)),cut,exit);
    }

    /** First point at which the circular sweep meets the top of the log. */
    double bite(Vec3 at,double height) {
        double gap=max(0,abs(tool.pivot().y/16-at.y)-height*.5);
        return tool.pivot().x/16-sqrt(max(0,tool.radius()*tool.radius()-gap*gap));
    }

    private void timber(Sink sink,Stage stage,Goods goods,Vec3 at,double length,double height,double width) {
        if (length<=1e-5 || width<=0) return;
        double centre=tool.pivot().z/16;
        sink.kerf(stage,goods,at,(float)length,(float)height,(float)width,bite(at,height),
                centre-tool.kerf()*.5,centre+tool.kerf()*.5);
    }

    void draw(Route route,View v,Sink sink) {
        if (cut<1) {
            int n=v.inputs().size();
            double length=tool.length()*(1-cut);
            for (int i=0;i<n;i++) {
                double dz=tool.width()/n;
                Vec3 at=route.tool().at().add(tool.bite()-length*.5,0,dz*(i+.5-n*.5));
                timber(sink,Stage.TOOL,v.inputs().get(i),at,length,route.size(),dz);
            }
        } else if (!v.bed().empty()) {
            var stage=log.x<=route.feed().at().x?Stage.QUEUED:
                    log.x+tool.length()*.5<bite(log,route.size())?Stage.FEED:Stage.TOOL;
            timber(sink,stage,v.bed(),log,tool.length(),route.size(),tool.width());
        }
        // Reserve a front run for chips, bark, beams and secondary cuts. A
        // side product never inherits the species or quantity of the first plank.
        int side=0;
        boolean sawn=false;
        for (var lot:v.bin()) {
            int moving=out==1?0:LinkedStock.retained(lot,v);
            if (!sawn && lot.sample().getItem() instanceof BlockItem) {
                sawn=true;
                boards(route,sink,lot,moving,v.bin().size()>1);
            } else {
                fragments(route,sink,lot,moving,side++);
            }
        }
    }

    static Goods share(Goods lot,int total,int index,int n) {
        return new Goods(lot.sample(),total/n+(index<total%n?1:0));
    }

    private void boards(Route r,Sink sink,Goods lot,int moving,boolean mixed) {
        int old=lot.units()-moving;
        int rows=min(max(1,tool.layers()-(moving>0?1:0)),(int)((old+5L)/6));
        int arriving=min(max(1,tool.layers()-rows),(int)((moving+5L)/6));
        double width=mixed?.435:.66;
        var base=tool.landing().add(0,0,mixed?-.1125:0);
        for (int i=0;i<rows;i++)
            sink.put(Stage.BIN,share(lot,old,i,rows),base.add(0,i*tool.stackStep(),0),
                    (float)tool.board(),(float)tool.stackStep(),(float)width,0,0,false);
        for (int i=0;i<arriving;i++) {
            // Move the stack past the near cheek before allowing it to spread.
            double t=LinkedStock.ease(out*(1+i*.06)-i*.06);
            if (t<=0) continue;
            var end=base.add(0,(rows+i)*tool.stackStep(),0);
            var launch=new Vec3(r.release().at().x,r.release().at().y+i*tool.stackStep(),tool.boardTrack());
            var gate=new Vec3(tool.pivot().x/16+tool.radius()+.095,launch.y,launch.z);
            var p=LinkedStock.along(t,launch,gate,end);
            double free=max(0,2*(p.x-tool.pivot().x/16-tool.radius()-.018));
            double length=min(tool.board(),max(.12,free));
            double w=.096+(width-.096)*min(1,free/tool.board());
            sink.put(Stage.RELEASE,share(lot,moving,i,arriving),p,(float)length,
                    (float)tool.stackStep(),(float)w,0,0,false);
        }
    }

    private void fragments(Route r,Sink sink,Goods lot,int moving,int slot) {
        double d=.17;
        var x=tool.landing().x+(slot%6-2.5)*tool.board()/6;
        var home=new Vec3(x,tool.landing().y-tool.stackStep()*.5+d*(.5+slot/6),
                tool.landing().z+.224);
        if (lot.units()>moving)
            LinkedStock.parcel(sink,Stage.BIN,new Goods(lot.sample(),lot.units()-moving),home,d,false);
        if (moving>0) {
            double t=LinkedStock.ease(out*(1+slot*.18)-slot*.18);
            if (t<=0) return;
            var launch=new Vec3(r.release().at().x,r.release().at().y-.073,tool.chipTrack());
            var rail=new Vec3(home.x,launch.y,launch.z);
            var pos=LinkedStock.along(t,launch,rail,home);
            LinkedStock.parcel(sink,Stage.RELEASE,new Goods(lot.sample(),moving),pos,.10+(d-.10)*t,false);
        }
    }
}
