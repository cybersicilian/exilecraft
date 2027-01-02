package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** The head is mechanical. The incoming provider is an independent
 * interface, and is never drawn from a charge reading. */
final class BoreLift implements WorkRig {
    private record Cut(Goods lens,int solids,int fluid) {}
    private final OpticalReceipt clock;
    private final Goods retained;
    private final List<Cut> cuts;
    private final boolean paid, retry, crate, well, socket;
    private final PassCargo.Rack spoil=new PassCargo.Rack(9);

    BoreLift(ActivityState a,Job job) {
        clock=new OpticalReceipt(a);
        var q=a.sample;
        socket=clock.cell("socket","lens");
        well=clock.cell("well","well");
        crate=clock.cell("spoil","crate");
        retained=PassCargo.goods(q.getString("lens"),1);
        long dry=OpticalReceipt.units(job.outputs()),wet=OpticalReceipt.volume(job);
        boolean delivered=clock.owns(job,"CHUTE") && job.inputs().isEmpty() && (dry>0 || wet>0);
        paid=delivered && clock.paid>0 && a.status.equals("cut");
        retry=delivered && clock.paid==0 && a.status.equals("delivered") && dry==0 && wet==q.getInt("mb");
        var detail=q.getList("cuts",Tag.TAG_COMPOUND);
        var heads=new ArrayList<Cut>();
        long energy=0,items=0,mb=0;
        if (paid && !q.getBoolean("omitted") && detail.size()<=8) for (int i=0;i<detail.size();i++) {
            var c=detail.getCompound(i);
            int n=c.getInt("items"),v=c.getInt("mb");
            long spent=c.getLong("charge_used");
            if (n<0 || v<0 || (n>0)==(v>0) || spent<=0 || spent>clock.paid-energy) break;
            heads.add(new Cut(PassCargo.goods(c.getString("lens"),1),n,v));
            energy+=spent;
            items+=n;
            mb+=v;
        }
        cuts=heads.size()==detail.size() && energy==clock.paid && items==dry && mb==wet ?
                List.copyOf(heads):List.of();
        // The paid batch may include the same material more than once.
        // A fitted outbound transfer has already subtracted its share.
        if (paid && crate) for (var g:job.unshipped()) spoil.add(g);
    }

    @Override public boolean replaces(String model) {
        return model.endsWith("_lens") || model.endsWith("_beam");
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        double t=clock.delivery(f);
        boolean cutting=paid && t>=0;
        double drive=cutting?stroke(t,.04,.18,.58,.77):0;
        clock.meter(f,new Vec3(13,2.7,16.45),drive>0);
        int passes=max(1,cuts.size());
        double turn=cutting?during(t,.04,.77):0;
        var pick=cutting && turn<1 && !cuts.isEmpty()?cuts.get(min(cuts.size()-1,(int)(turn*passes))):null;
        var lens=pick==null?retained:pick.lens();
        if (socket) {
            var centre=f.at("lens").add(0,1.5,0);
            var mount=f.m;
            double iris=3.05-drive*.67;
            f.s.ring(mount.brace,centre,X,Z,3.54,.32,.76);
            if (!lens.empty()) f.article(lens,centre,3.3);
            for (int i=0;i<4;i++) {
                var axis=radial(X,Z,PI*.5*i+turn*TAU);
                var side=Y.cross(axis);
                double half=(3.5-iris)*.5;
                f.s.block(mount.edge,centre.add(axis.scale(iris+half)),
                        axis.scale(half),Y.scale(.28),side.scale(.57));
            }
            if (drive>0) {
                // Only the enclosed optical leg below the collar lights.
                double radius=(pick!=null && pick.fluid()>0?.34:.5)*drive;
                mount.rod(BodyMesh.light(0xff9adff8),centre.add(0,-1.7,0),f.at("work").add(0,5,0),radius);
            }
        }
        if (cutting && !spoil.empty() && t>=.53) {
            // The auger behind the head hands over at the actual crate lip.
            // Its carrier stays inside the 3 px clearance, including its sole.
            var c=f.on("discharge",during(t,.58,.96));
            var foot=c.add(0,-1.35,0);
            f.m.box(f.m.brace,foot,2.92,.3,2.92);
            f.m.box(f.m.edge,foot.add(0,.51,-1.34),2.92,.72,.2);
            double h=2.6*stroke(t,.53,.58,.94,1);
            if (h>.001) spoil.draw(f,foot.add(0,.15,.1),2.72,2.44,h);
        }
        if ((cutting || retry) && t>=0 && well) {
            double u=retry?t:during(t,.48,1);
            var liquids=f.job.undrained();
            if (!liquids.isEmpty() && u>0 && u<1) {
                double step=u*liquids.size(),k=step-floor(step);
                var a=f.on("side",during(k,.03,.80));
                var b=f.on("side",during(k,.17,.97));
                if (a.y<b.y) f.liquid(liquids.get(min(liquids.size()-1,(int)step)),a.lerp(b,.5),.94,b.y-a.y,.94);
            }
        }
        if (well && clock.q.getInt("reserved_mb")>0)
            f.m.box(f.m.edge,f.at("tap").add(0,.64,0),1.26,.56,.88);
        return CarrierPose.turned(360*turn*min(3,passes));
    }
}
