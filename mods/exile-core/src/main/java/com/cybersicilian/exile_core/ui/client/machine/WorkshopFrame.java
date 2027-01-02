package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** Per-pass, borrowed state. All contact and size arguments are in local
 * pixels. Only the adapter at the item renderer converts them to blocks. */
final class WorkshopFrame {
    final DriveScene s;
    final BodyMesh m;
    final ActivityState activity;
    final PhysicalRoute route;
    final ProductionMotion.Work view;
    final ProcessWork.Job job;
    final ProductionMotion.GoodsRenderer display;
    final long tick;
    final float partial;
    final double size;
    final double phase;
    final boolean current;
    final boolean reduced;
    final List<ActivityPulse> events;

    WorkshopFrame(DriveScene scene,ActivityState state,ProductionMotion.Work view,
                  ProductionMotion.GoodsRenderer display,long now,float partial) {
        s=scene;
        m=scene.mesh;
        activity=state;
        route=state.route;
        this.view=view;
        this.job=view.job();
        this.display=display;
        tick=now;
        this.partial=partial;
        size=2*route.limit("parcel_half");
        phase=job.phase(tick,partial);
        current=phase>=0 && phase<1 && job.start()>=0 && Float.isFinite(partial);
        reduced=s.quiet;
        events=state.events(now);
    }

    Vec3 at(String site) { return route.at(site); }
    double limit(String key) { return route.limit(key); }
    Vec3 on(String run,double t) { return route.run(run).at(t); }
    Goods input() { return job.inputs().isEmpty()?Goods.EMPTY:job.inputs().getFirst(); }
    @Nullable ActivityPulse latest(String kind) { return activity.latest(tick,kind); }

    void article(Goods g,Vec3 centre,double size) {
        place(g,centre,size,size,size,0,0,false);
    }

    void place(Goods g,Vec3 centre,double width,double height,double depth,double yaw,double roll,boolean hot) {
        if (g.empty() || min(width,min(height,depth))<.002) return;
        display.piece(g,centre,width,height,depth,yaw,roll,hot);
    }

    /** A large quantity may be grouped, but each issued unit belongs to
     * exactly one occupied group. No zero-quantity sample is drawn. */
    static Goods part(Goods g,int n) {
        return g.empty() || n<=0?Goods.EMPTY:new Goods(g.sample(),min(n,g.units()));
    }
    static Goods group(Goods g,int i,int groups) {
        if (groups<=0 || i<0 || i>=groups) return Goods.EMPTY;
        return part(g,g.units()/groups+(i<g.units()%groups?1:0));
    }

    int remaining(Goods at) {
        for (var held:job.unshipped()) if (held.matches(at.sample())) return min(at.units(),held.units());
        return 0;
    }

    void liquid(FluidStack fluid,Vec3 centre,double width,double height,double depth) {
        if (!fluid.isEmpty() && min(width,min(height,depth))>.002)
            display.liquid(fluid,centre,width,height,depth);
    }

    /** Withdrawals are distinct from the paid stroke. A filled stock_out
     * event without a resolved source cannot authorize a flight to a new face. */
    boolean paired(ActivityPulse pulse,boolean inbound) {
        var pass=inbound?view.inlets():view.outlets();
        for (var p:pass) if (!p.cargo().empty() && p.phase(tick,partial)<1 && pulse.item()!=null
                && pulse.item().equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.cargo().sample().getItem())))
            return true;
        return false;
    }

    /** Draw a compact indication only at a known stock mouth. A normal hand
     * withdrawal does not disclose any other player's position or inventory. */
    void withdrawals() {
        for (var e:events) {
            if (!e.type().equals("stock_out") || e.from()==null || e.to()!=null || e.count()<1
                    || e.item()==null || paired(e,false)) continue;
            var at=PhysicalRoute.cell(e.from());
            var item=e.sample();
            if (item.isEmpty()) continue;
            double t=e.fraction(tick,partial);
            var top=at.add(0,8,0);
            double width=min(3.1,size);
            place(new Goods(item,e.count()),top.add(0,width*.5+t,0),width,width,width,0,0,false);
        }
    }

    /** A chute event addresses an output kind in the paid receipt. The
     * mutable physical slots may already have compacted after dispatch. */
    void chute(Vec3 mouth) {
        ChuteMotion.draw(this,mouth);
        var data=view.data().getCompound(ProcessWork.JOB);
        if (!data.contains("chute_at",Tag.TAG_LONG) || !data.contains("chute_kind",Tag.TAG_INT)) return;
        long at=data.getLong("chute_at");
        int slot=data.getInt("chute_kind"),units=data.getInt("chute_count");
        if (at<job.start() || tick<at || tick-at>=6 || units<1 || slot<0 || slot>=job.outputs().size()) return;
        var g=job.outputs().get(slot);
        if (units>g.units()-remaining(g) || ChuteMotion.claimed(this,at,units,g)) return;
        double t=unit((tick-at+(double)partial)/6);
        // The only known point is the mouth. Slide into it, never extrapolate
        // an unsupported destination from the table's slot number.
        double edge=min(size,2.5);
        article(part(g,units),mouth.add(0,edge*.34*(1-t),0),edge*(1-t*t));
    }
}
