package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;

/** One shared blanket. Each extra collector has an actual sky probe
 * above it, not another reservoir or a second supply of lithium. */
final class BlanketDrive implements WorkRig {
    private final ActivityState state;
    private final Job job;
    final int rows;
    private final int clear;
    private final boolean tracking;
    private final double tilt,azimuth;

    BlanketDrive(ActivityState a,Job job) {
        state=a;
        this.job=job;
        var q=a.sample;
        rows=clamp(q.getInt("rows"),0,30);
        clear=q.getInt("clear_rows");
        float az=q.getFloat("azimuth"),el=q.getFloat("elevation");
        tracking=!q.getBoolean("night") && !a.status.equals("held") && q.getString("target").equals("sun")
                && Float.isFinite(az) && Float.isFinite(el) && el>0 && el<=90;
        azimuth=tracking?toRadians(az):0;
        double pitch=tracking && (clear&1)!=0?toDegrees(atan2(cos(azimuth)*cos(toRadians(el)),sin(toRadians(el)))):0;
        double limit=a.route.limit("arc_deg");
        tilt=clamp(pitch,-limit,limit);
    }

    /** The transfer ends at the controller. Position y=2 on an expansion
     * is the open sky probe. There is no elevated lithium inventory there. */
    private boolean eligible(ActivityPulse e) {
        if (!"breed".equals(e.type()) || e.start()!=job.start() || e.period()!=min(60,job.period())
                || !BlockPos.ZERO.equals(e.from()) || e.slot()<0 || e.slot()>rows || e.count()!=1
                || e.value()<1 || e.item()==null) return false;
        if (e.slot()==0?e.to()!=null:!new BlockPos(0,2,e.slot()).equals(e.to())) return false;
        for (var g:job.inputs()) if (!g.empty() && e.item().equals(BuiltInRegistries.ITEM.getKey(g.sample().getItem()))) return true;
        return false;
    }

    private double cycle(long tick,float partial) {
        for (var e:state.events(tick)) if (eligible(e)) return e.fraction(tick,partial);
        return -1;
    }

    @Override public boolean replaces(String model) { return model.endsWith("_tritium"); }

    @Override public float slide(String model,long tick,float partial) {
        if (!model.endsWith("_index")) return Float.NaN;
        double t=cycle(tick,partial);
        return t<0?0:(float)(20*stroke(t,0,.37,.58,.92));
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        var status=f.latest("tritium_out");
        double fill=f.activity.fill("tritium","limit");
        var window=f.at("blanket").add(0,-4,8.26);
        f.m.box(f.m.brace,window.add(0,4,0),4.2,8.26,.39);
        if (fill>0) f.m.box(BodyMesh.light(0xff87cfc0),window.add(0,4*fill,.29),3.65,8*fill,.2);
        if (status!=null && status.count()>0 && BlockPos.ZERO.equals(status.from())) {
            double u=status.fraction(f.tick,f.partial);
            // The amount was accepted. The adjacent consumer owns its side.
            f.m.box(f.m.edge,window.add(0,-.56,.41),1+2.8*stroke(u,0,.3,.63,1),.7,.56);
        }
        int mask=0;
        double t=-1;
        if (f.current && job.destination().equals("TABLE") && job.outputs().isEmpty()) {
            for (var e:f.events) if (eligible(e)) {
                mask|=1<<e.slot();
                t=e.fraction(f.tick,f.partial);
            }
        }
        carriage(f,t);
        if (tracking && (clear&1)!=0) {
            var pivot=f.at("pivot");
            var ring=pivot.add(0,4.4,0);
            f.m.post(f.m.brace,pivot,pivot.y,pivot.y+4.4,.4);
            f.s.ring(f.m.edge,ring,X,Z,1.85,.28,.3);
            f.m.rod(f.m.edge,ring,ring.add(radial(Z,X,azimuth).scale(1.78)),.23);
        }
        if (t>=0) {
            double pulse=stroke(t,.27,.44,.56,.74);
            var work=f.at("work");
            if (pulse>.01) {
                int current=tracking?mask&clear:0;
                for (int i=0;i<=rows;i++) if ((current&(1<<i))!=0) {
                    if (i==0) {
                        var pivot=f.at("pivot");
                        for (String seat:new String[]{"west","east"}) {
                            var v=f.at(seat).subtract(pivot).xRot((float)-toRadians(tilt));
                            f.m.rod(BodyMesh.light(0xfffde49b),pivot.add(v),work,.125*pulse);
                        }
                    } else {
                        // Show activity at a confirmed row. Keep the sky-test
                        // cell above it clear for the real obstruction check.
                        var cap=f.at("pivot").add(0,5.7,16*i);
                        f.m.box(BodyMesh.light(0xffebda9e),cap,6*pulse,.26,.45);
                    }
                }
            }
            // Tritium is a counter, never create a bottle or a stack.
            double gas=stroke(t,.52,.62,.82,1);
            if (gas>.01 && !f.reduced) {
                var p=f.on("discharge",during(t,.52,.96));
                f.m.box(BodyMesh.light(0xff81cfc3),p,.86*gas,1.18*gas,.86*gas);
            }
        }
        return CarrierPose.turned(tilt);
    }

    private void carriage(WorkshopFrame f,double t) {
        var source=f.at("inlet");
        var work=f.at("work");
        // The magazine is a separate station. Its contents can change during a paid lift.
        var next=source.add(-3.35,0,0);
        f.m.post(f.m.shaft,next,12.16,next.y-.3,.38);
        f.m.box(f.m.frame,next.add(0,-.15,0),2.86,.3,2.7);
        var queued=f.view.bed();
        if (!queued.empty()) {
            double h=min(2.45,.68+.17*queued.units());
            f.place(queued,next.add(0,h*.5,0),2.37,h,2.37,0,0,false);
        }
        for (double dz:new double[]{-.8,.8}) {
            var bottom=source.add(0,-.4,dz);
            var upper=work.add(0,-.4,dz);
            f.m.post(f.m.brace,bottom,12.16,bottom.y,.17);
            f.m.post(f.m.brace,upper,14.56,upper.y,.17);
            f.m.rod(f.m.shaft,bottom,upper,.167);
        }
        double u=t<0?0:stroke(t,0,.37,.56,.92);
        var p=f.on("feed",u);
        f.m.box(f.m.shaft,p.add(0,-.12,0),2.48,.24,2.34);
        if (t>=0 && t<.53) {
            var rack=new PassCargo.Rack(4);
            for (var g:job.inputs()) rack.add(g);
            rack.draw(f,p,2.35,2.18,1.93*(1-during(t,.37,.53)));
        }
    }
}
