package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** One machine clock for the installed moving model, slides and workpiece.
 * A material sample may outlive the drive. Old bins remain visible at rest. */
final class LineMotion {
    private LineMotion() {}

    static boolean supports(PhysicalRoute r) {
        return switch (r.kind()) {
            case STONEWORKS_YARD, MACHINE_SHOP, POWER_LOOM, LATEX_WORKS -> true;
            default -> false;
        };
    }

    static void checkSeats(PhysicalRoute r) {
        var inlet=r.at("inlet");
        var work=r.at("work");
        var exit=r.at("release");
        var bin=r.at("bin");
        var feed=r.run("feed").path();
        var collect=r.run("discharge").path();
        boolean seated=feed.getFirst().equals(inlet) && collect.getLast().equals(bin)
                && collect.contains(exit);
        boolean shape=switch (r.kind()) {
            case MACHINE_SHOP -> r.limit("bar_radius")<=1.5
                    && r.limit("bore_radius")-r.limit("bar_radius")>=.2
                    && abs(work.y+r.limit("bar_radius")-r.at("cutter").y)<1e-5
                    && abs(r.at("landing").y-r.limit("bar_radius")-r.limit("rail_top"))<1e-5
                    && r.run("tool").path().getLast().x<16.6
                    && collect.equals(java.util.List.of(work,exit,r.at("handoff"),r.at("landing"),
                            r.at("near_bin"),r.at("far_bin"),bin));
            case STONEWORKS_YARD -> r.limit("plunge")<=2.25
                    && r.at("pivot").y-r.limit("plunge")-11.69>13.12
                    && r.run("advance").path().getLast().x==exit.x
                    && work.y==r.limit("deck_y") && work.z==r.at("pivot").z;
            case POWER_LOOM -> r.limit("warp_width")<=12 && r.limit("warp_top")>r.limit("deck_top")
                    && abs(r.limit("travel_y")+3)<1e-5 && work.y==r.limit("deck_top")
                    && r.run("shuttle").length()>=31;
            case LATEX_WORKS -> r.limit("planes")==3 && r.limit("sheet_depth")<=.64
                    && r.limit("depth_step")>r.limit("sheet_depth") && r.limit("travel_y")==-r.limit("drop")
                    && r.limit("hook_y")==r.at("rack_first").y && exit.y==r.limit("deck_top")
                    && bin.z+r.limit("packet_depth")*.5<=r.at("output").z-8
                    && r.run("bowl_return").path().getLast().equals(r.at("bowl_in"))
                    && r.run("side").path().getLast().equals(r.at("bowl_out"))
                    && r.at("bowl_in").y-r.limit("receiver_top")>=1.25
                    && r.at("bowl_out").y-r.limit("receiver_top")>=1.25
                    && r.at("water_lip").equals(r.run("water").path().getFirst())
                    && exit.equals(r.run("dry").path().getLast()) && r.at("rack_last").x<exit.x-5;
            default -> false;
        };
        InstrumentBook.check(seated && shape,"Invalid production surfaces");
    }

    static boolean replaces(PhysicalRoute r,String model) {
        if (!model.startsWith(r.model()+"_")) return false;
        return switch (r.kind()) {
            case MACHINE_SHOP, STONEWORKS_YARD -> model.endsWith("_stock");
            case POWER_LOOM -> model.endsWith("_warp");
            case LATEX_WORKS -> model.endsWith("_wet") || model.endsWith("_dry");
            default -> false;
        };
    }

    static double clock(ProductionMotion.Work view,long tick,float partial) {
        var job=view.job();
        if (job.start()<0 || job.period()<1 || !Float.isFinite(partial) || !job.destination().equals("TABLE")
                || job.inputs().isEmpty() || job.outputs().isEmpty()) return 0;
        double t=job.phase(tick,clamp(partial,0f,1f));
        if (!(t>=0 && t<1)) return 0;
        if (Minecraft.getInstance().options.screenEffectScale().get()<=.05)
            t=t<.27?.165:t<.695?.495:.904;
        return max(t,1e-6);
    }

    static float follower(PhysicalRoute r,String model,float step,long now,float partial,ProductionMotion.Work view) {
        double t=clock(view,now,partial);
        return switch (r.kind()) {
            case MACHINE_SHOP -> (float)(r.limit("cutter_travel")*ShopRig.advance(t));
            case STONEWORKS_YARD -> (float)(r.limit("travel_x")*MasonryRig.advance(t));
            case POWER_LOOM -> (float)(step*Weaver.shuttle(t));
            case LATEX_WORKS -> LatexRack.valve(view,now,partial,step);
            default -> Float.NaN;
        };
    }

    static double raise(PhysicalRoute r,ProductionMotion.Work view,long now,float partial) {
        double t=clock(view,now,partial);
        return switch (r.kind()) {
            case MACHINE_SHOP -> ShopRig.lift(t);
            case STONEWORKS_YARD -> -r.limit("plunge")*MasonryRig.lower(t);
            default -> 0;
        };
    }

    static CarrierPose draw(WorkshopFrame f) {
        double t=clock(f.view,f.tick,f.partial);
        var pose=switch (f.route.kind()) {
            case MACHINE_SHOP -> ShopRig.draw(f,t);
            case STONEWORKS_YARD -> MasonryRig.draw(f,t);
            case POWER_LOOM -> Weaver.draw(f,t);
            case LATEX_WORKS -> LatexRack.draw(f);
            default -> null;
        };
        f.withdrawals();
        return pose;
    }

    /** Exact dispatch identity is available for queued work. Aggregate-only
     * jobs still have a single feed, never the current recipe selector. */
    static int slots(WorkshopFrame f) {
        return f.view.stock().lanes().isEmpty()?f.job.inputs().size():f.view.stock().lanes().size();
    }
    static Goods input(WorkshopFrame f,int slot) {
        var lanes=f.view.stock().lanes();
        return lanes.isEmpty()?f.job.inputs().get(slot):lanes.get(slot).input();
    }

    /** A count can be presented as incoming or at rest, never in both. A
     * partly emptied container is authoritative even during a shortened film.
     * Channels are presentation positions, not promises of particular ports. */
    interface Receiver {
        void accept(Goods product,boolean moving,int index,int positions,int dispatch);
    }

    static void table(WorkshopFrame f,boolean active,Receiver receiver) {
        var table=f.view.bin();
        if (table.isEmpty()) return;
        var lanes=f.view.stock().lanes();
        int positions=0;
        for (var held:table) {
            int moving=active?f.remaining(held):0;
            if (moving<held.units()) positions++;
            if (moving==0) continue;
            if (lanes.isEmpty()) { positions++; continue; }
            for (var lane:lanes) for (var g:lane.unshipped()) {
                if (!g.matches(held.sample()) || moving==0) continue;
                positions++;
                moving-=min(moving,g.units());
            }
            if (moving>0) positions++;
        }
        int index=0;
        for (var held:table) {
            int moving=active?f.remaining(held):0;
            int old=held.units()-moving;
            if (old>0) receiver.accept(WorkshopFrame.part(held,old),false,index++,positions,-1);
            if (moving==0) continue;
            for (int j=0;j<lanes.size();j++) for (var g:lanes.get(j).unshipped()) {
                if (!g.matches(held.sample()) || moving==0) continue;
                int n=min(moving,g.units());
                receiver.accept(WorkshopFrame.part(held,n),true,index++,positions,j);
                moving-=n;
            }
            if (moving>0) receiver.accept(WorkshopFrame.part(held,moving),true,index++,positions,-1);
        }
    }
}
