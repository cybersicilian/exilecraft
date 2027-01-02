package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;

/** Read-only identity and routing of completed chute handoffs. The current
 * job, its previous output and a subsequently compacted slot can differ. */
public final class ChuteMotion {
    private ChuteMotion() {}

    public interface Draw {
        void put(Goods lot,Vec3 centre);
    }

    /** In controller pixels. The installed outlet, if any, already owns
     * rendering of its own passage. A late chute is valid after job expiry. */
    static void draw(WorkshopFrame f,Vec3 mouth) {
        double edge=min(f.size,2.5);
        for (var e:f.events) {
            if (!isTransfer(e)) continue;
            var g=resolve(e,f.view);
            if (g.empty()) continue;
            double t=e.fraction(f.tick,f.partial);
            var src=PhysicalRoute.cell(e.from());
            var end=PhysicalRoute.cell(e.to());
            var face=src.lerp(end,.5);
            var p=mouth.lerp(face,during(t,.03,.96));
            if (f.reduced) p=mouth;
            f.article(g,p,edge*(1-during(t,.73,1)));
        }
    }

    /** Older clients without the network event can still use the short
     * receipt in process_view. Only a matching event owns that projection. */
    static boolean claimed(WorkshopFrame f,long at,int count,Goods item) {
        for (var e:f.events) if (isTransfer(e) && e.start()==at && e.count()==count && matches(item,e)) return true;
        return port(f.view,at,item);
    }

    private static boolean matches(Goods g,ActivityPulse e) {
        return !g.empty() && e.item()!=null && e.item().equals(BuiltInRegistries.ITEM.getKey(g.sample().getItem()));
    }
    private static boolean port(ProductionMotion.Work v,long when,Goods g) {
        for (var p:v.outlets()) if (p.start()==when && g.matches(p.cargo().sample())) return true;
        return false;
    }
    private static boolean isTransfer(ActivityPulse e) {
        return e.type().equals("chute_out") && e.count()>0 && e.value()>=0 && e.item()!=null
                && e.from()!=null && e.to()!=null && e.from().distManhattan(e.to())==1;
    }

    private static Goods resolve(ActivityPulse e,ProductionMotion.Work v) {
        var job=v.job();
        var tag=v.data().getCompound(ProcessWork.JOB);
        Goods lot;
        // Use exact components only when the job itself corroborates this
        // particular handoff. Reusing the next job's slot would mix batches.
        if (e.start()>=job.start() && tag.contains("chute_at",4) && tag.getLong("chute_at")==e.start()
                && e.slot()>=0 && e.slot()<job.outputs().size() && tag.getInt("chute_kind")==e.slot()
                && tag.getInt("chute_count")==e.count()) {
            var paid=job.outputs().get(e.slot());
            if (!matches(paid,e) || paid.units()<e.count()) return Goods.EMPTY;
            lot=new Goods(paid.sample(),e.count());
        } else {
            var sample=e.sample();
            if (sample.isEmpty() || e.count()>sample.getMaxStackSize()) return Goods.EMPTY;
            lot=new Goods(sample,e.count());
        }
        return port(v,e.start(),lot)?Goods.EMPTY:lot;
    }

    /** A positive return consumes only the duplicate legacy packet. New
     * receipt data must never restart the movement already in progress. */
    public static boolean screen(ProductionMotion.Work v,WorkingParts.Screen seat,long now,float partial,Draw out) {
        if (!seat.visible() || seat.rack()==null || seat.chute()==null) return false;
        var tag=v.data().getCompound(ProcessWork.JOB);
        boolean claimed=false;
        for (var e:ActivityPulse.read(v.data(),now)) {
            if (!isTransfer(e)) continue;
            boolean original=tag.contains("chute_at",4) && tag.getLong("chute_at")==e.start()
                    && tag.contains("chute_kind",3) && tag.getInt("chute_kind")==e.slot()
                    && e.slot()>=0 && e.slot()<v.job().outputs().size() && e.start()>=v.job().start()
                    && matches(v.job().outputs().get(e.slot()),e);
            claimed|=original;
            var g=resolve(e,v);
            if (g.empty()) continue;
            double u=e.fraction(now,partial);
            var from=seat.rack().at(0);
            var turn=seat.chute().bend();
            var corner=new Vec3(from.x,turn.y,turn.z);
            var cell=PhysicalRoute.cell(e.from()).scale(.0625);
            var toward=PhysicalRoute.cell(e.to()).scale(.0625);
            var end=cell.lerp(toward,.5);
            var p=u<.24?from.lerp(corner,during(u,0,.24)):
                    u<.73?corner.lerp(seat.chute().mouth(),during(u,.24,.73)):
                    seat.chute().mouth().lerp(end,during(u,.73,1));
            out.put(g,p);
        }
        return claimed;
    }
}
