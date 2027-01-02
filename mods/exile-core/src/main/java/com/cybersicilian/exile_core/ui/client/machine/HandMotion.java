package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** One receipt owns the tool, its followers and the material in the guides.
 * All 19 branches use the same input/receiver accounting, including refills. */
final class HandMotion {
    private HandMotion() {}
    static boolean supports(PhysicalRoute route) {
        return switch (route.kind()) {
            case GLAZING_LEHR,PULP_BEATER,BALLAST_BREAKER,QUARTZ_SPLITTER,SOUL_WINNOWER,
                    RELAY_STRIPPER,CHARGE_RETORT,PEARL_RECOVERY,VACUUM_FREEZER,
                    CINDER_BATH,SOUL_CONDENSER,DESCENT_RIG,HORIZON_SCOPE,VOID_ANCHOR,
                    EMBER_CHIMNEY,PRISM_VEIL,STARFIRE_TEMPER,ESCAPEMENT_MILL,STORM_GROUND -> true;
            default -> false;
        };
    }

    static boolean replaces(PhysicalRoute route,String model) {
        return switch (route.kind()) {
            case GLAZING_LEHR -> model.equals(route.model()+"_pane");
            case STARFIRE_TEMPER -> model.equals(route.model()+"_ingot");
            default -> false;
        };
    }

    static float slide(PhysicalRoute r,String model,float step,long now,float partial,ProductionMotion.Work view) {
        boolean quiet=Minecraft.getInstance().options.screenEffectScale().get()<=.05;
        return (float)(step*HandCycle.observe(r,view,now,partial,quiet).follower(r,model));
    }

    static CarrierPose draw(WorkshopFrame f) {
        var c=HandCycle.observe(f.route,f.view,f.tick,f.partial,f.reduced);
        var a=f.at("inlet");
        var w=f.at("work");
        double span=f.size;
        if (f.route.kind()==PhysicalRoute.Kind.SOUL_WINNOWER) w=w.add(c.carrier(f.route),0,0);
        // No paid work can be inferred from a live quote. When hand loading and
        // stock replenishment coincide, the fixed inlet has two separate bays.
        var incoming=c.paid() && !f.view.stock().free()?f.input():Goods.EMPTY;
        boolean feeding=!incoming.empty() && c.time()<.64;
        var queued=f.view.bed();
        double free=feeding && !queued.empty()?during(loadDistance(f,c,a),span,span*1.24):1;
        if (!queued.empty()) {
            double depth=span*(.43+.45*free);
            f.place(queued,a.add(0,0,span*.265*(1-free)),span*.89,span,depth,0,0,false);
        }
        var load=f.on("feed",c.feed()).add(0,0,-span*.26*(1-free));
        if (c.feed()>=1) load=w;
        double depth=span*(.44+.56*free);
        if (c.effect() || f.route.run("treatment")!=null) {
            TreatmentTools.work(f,c,feeding?incoming:Goods.EMPTY,load,depth);
        } else {
            BenchTools.work(f,c,feeding?incoming:Goods.EMPTY,load,depth);
            received(f,c);
        }
        f.withdrawals();
        return CarrierPose.turned(c.carrier(f.route));
    }

    private static double loadDistance(WorkshopFrame f,HandCycle c,Vec3 inlet) {
        var gap=f.on("feed",c.feed()).subtract(inlet);
        return max(abs(gap.x),max(abs(gap.y),abs(gap.z)));
    }

    static String form(Goods g) {
        return g.empty()?"":BuiltInRegistries.ITEM.getKey(g.sample().getItem()).getPath();
    }

    /** One compact receiver lane for each actual kind. The old and new lots
     * occupy disjoint strips while both are visible. The arrived quantity
     * moves out of the bin calculation even before the first physical stroke. */
    private static void received(WorkshopFrame f,HandCycle c) {
        var landed=f.view.bin();
        boolean table=c.paid() && f.job.destination().equals("TABLE");
        boolean passing=c.paid() && !table;
        var direct=f.job.unshipped();
        int lanes=landed.size()+(passing?direct.size():0);
        var end=f.at("bin");
        double pitch=f.size/max(lanes,1);
        Vec3 carrier=null;
        for (int i=0;i<lanes;i++) {
            boolean staged=i<landed.size();
            var lot=staged?landed.get(i):direct.get(i-landed.size());
            if (lot.empty()) continue;
            int count=staged?(table?f.remaining(lot):0):lot.units();
            int old=lot.units()-count;
            double toward=pitch*(i-(lanes-1)*.5);
            double width=pitch*(old>0 && count>0?.44:.9);
            double split=old>0 && count>0?pitch*.25:0;
            if (old>0) packet(f,WorkshopFrame.part(lot,old),end.add(0,0,toward+split),width,1,true);
            if (count==0 || c.time()<.64 || !staged && c.release()>=1) continue;
            var centre=f.on("discharge",c.release());
            if (carrier==null) carrier=centre;
            packet(f,WorkshopFrame.part(lot,count),centre.add(0,0,toward-split),width,c.release(),false);
        }
        if (carrier!=null) BenchTools.unload(f,c,carrier);
        f.chute(end);
    }

    private static void packet(WorkshopFrame f,Goods goods,Vec3 p,double depth,double t,boolean settled) {
        // The receiver plane is the parcel bottom, even for paper-thin stock.
        var shape=form(goods);
        boolean vessel=shape.endsWith("bucket") || shape.endsWith("bottle");
        int across=vessel?1:switch (f.route.kind()) {
            case PULP_BEATER,GLAZING_LEHR -> 1;
            case QUARTZ_SPLITTER,SOUL_WINNOWER -> 2;
            case RELAY_STRIPPER,BALLAST_BREAKER -> 3;
            case ESCAPEMENT_MILL,STORM_GROUND -> 4;
            default -> 1;
        };
        boolean sheet=!vessel && shape.equals("paper");
        boolean glass=!vessel && f.route.kind()==PhysicalRoute.Kind.GLAZING_LEHR;
        int vertical=vessel?1:sheet || glass?min(4,goods.units()):
                f.route.kind()==PhysicalRoute.Kind.ESCAPEMENT_MILL || f.route.kind()==PhysicalRoute.Kind.STORM_GROUND?2:1;
        int n=min(across*vertical,goods.units());
        if (!f.s.detail) { n=1; across=1; vertical=1; }
        double h=f.size*(sheet?.28:glass?.99:.78)/vertical;
        double gap=f.size/across;
        for (int i=0;i<n;i++) {
            var unit=WorkshopFrame.group(goods,i,n);
            double x=gap*(i%across-(min(n,across)-1)*.5);
            double y=(i/across+.5)*h-f.size*.5;
            double separation=settled?1:during(t,0,.26);
            double w=gap*(.965-.115*separation);
            boolean hot=!settled && (glass || f.route.kind()==PhysicalRoute.Kind.CHARGE_RETORT) && t<.44;
            f.place(unit,p.add(x,y,0),w,h,depth,0,0,hot);
        }
    }
}
