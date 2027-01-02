package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Sink;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.View;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Route;
import com.cybersicilian.exile_core.ui.client.machine.WorkingParts.Chute;
import com.cybersicilian.exile_core.ui.client.machine.WorkingParts.Platen;
import com.cybersicilian.exile_core.ui.client.machine.WorkingParts.Screen;
import com.cybersicilian.exile_core.ui.client.machine.WorkingParts.Seat;
import com.cybersicilian.exile_core.ui.client.machine.ActivityPulse;
import com.cybersicilian.exile_core.ui.client.machine.ChuteMotion;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;

/** One material path per installed, visible carrier. No route owns or changes any stock. */
final class LinkedStock {
    private LinkedStock() {}

    static double ease(double x) {
        x=Math.clamp(x,0,1);
        return x*x*(3-2*x);
    }

    /** Advance by arc length, with no extra stop at a segment boundary. */
    static Vec3 along(double t,Vec3 a,Vec3 bend,Vec3 b) {
        double in=a.distanceTo(bend),out=bend.distanceTo(b);
        double d=Math.clamp(t,0,1)*(in+out);
        if (d<=in && in>1e-8) return a.lerp(bend,d/in);
        return out<1e-8?b:bend.lerp(b,(d-in)/out);
    }

    static void parcel(Sink sink,Stage stage,Goods goods,Vec3 at,double diameter,boolean glow) {
        if (goods.empty() || diameter<=0) return;
        // MaterialDrawing enlarges FIXED items 1.35x and tips them 28 degrees about X.
        boolean block=goods.sample().getItem() instanceof BlockItem && goods.sample().getComponentsPatch().isEmpty();
        float size=(float)(diameter*(block?1:.54));
        sink.put(stage,goods,at,size,size,size,0,0,glow);
    }

    static int retained(Goods stock,View view) {
        int count=0;
        for (var paid:view.job().unshipped()) if (paid.matches(stock.sample())) {
            count+=Math.min(paid.units(),stock.units()-count);
        }
        return count;
    }

    /** The paid inlet can already have been replaced. Only the actual paid stack
     * rides the moving weave. The catch drawer is transit to the lower bed. */
    static void screen(Route route,View view,Screen s,long now,float partial,Sink sink) {
        if (!s.visible()) return;
        var feed=view.bed();
        if (s.recovering() && !feed.empty()) parcel(sink,Stage.QUEUED,feed,route.feed().at(),.20,false);
        if (s.rack()!=null) {
            var vessel=s.rack().vessel();
            parcel(sink,Stage.QUEUED,view.stock().vessel(),vessel,.24,false);
            if (s.recovering() && view.stock().washed() && s.fraction()<s.lastDrop()) {
                var liquid=view.job().reagents().getFirst();
                var tip=vessel.add(0,-.16,.045);
                // One pass down from the spent vessel to the moving weave.
                double t=s.fraction()/s.lastDrop();
                for (int i=0;i<5;i++) {
                    double fall=(t-i*.111)/.55;
                    if (fall>=0 && fall<1) {
                        var end=s.mesh().add(.06*(2-i),.045,.054*((i%3)-1));
                        sink.parcel(Stage.FEED,liquid,tip.lerp(end,fall*fall),.034f,.067f,.034f);
                    }
                }
            }
        }
        double left=s.recovering()?1-ease(s.fraction()/s.lastDrop()):1;
        if (!s.batch().empty() && left>0) {
            double size=.20*Math.cbrt(left);
            parcel(sink,s.recovering()?Stage.TOOL:Stage.QUEUED,s.batch(),s.mesh().add(0,size/2,0),size,false);
        }
        var outlet=s.chute();
        var catchAt=outlet==null?s.drawer().add(0,.08,0):outlet.bend();
        var bend=outlet==null?catchAt:outlet.bend();
        var bin=outlet==null?catchAt:outlet.mouth();
        double width=outlet==null?.15:outlet.diameter();
        boolean paid=s.recovering() && !s.batch().empty();
        double finish=paid?ease((s.fraction()-s.lastDrop())/(1-s.lastDrop())):1;
        int i=0;
        for (var stack:view.bin()) {
            var end=s.rack()==null?bin.add(i*width,0,0):s.rack().at(i);
            i++;
            int arriving=paid?retained(stack,view):0;
            if (finish>=1) arriving=0;
            if (stack.units()>arriving)
                parcel(sink,Stage.BIN,new Goods(stack.sample(),stack.units()-arriving),end,width,false);
            if (arriving>0 && finish>0) {
                var land=new Vec3(end.x,bend.y,bend.z);
                parcel(sink,Stage.RELEASE,new Goods(stack.sample(),arriving),land.lerp(end,finish),width,false);
            }
        }
        // Direct deliveries have no fake table. A receipt may cross the catch once.
        var where=view.job().destination();
        if (paid && finish>0 && finish<1 && (where.equals("PLAYER") || where.equals("CHUTE"))) {
            int n=0;
            for (var item:view.job().unshipped()) {
                double t=finish*(1+n*.1)-n++*.1;
                if (t>=0) parcel(sink,Stage.RELEASE,item,along(t,catchAt,bend,bin),width,false);
            }
        }
        if (outlet!=null && s.rack()!=null) chute(view,s,now,partial,sink);
    }

    /** A chute hands off a stack, not a slot number. Occupied slots may
     * compact between two receipts, even within the same paid batch. */
    static void chute(View view,Screen s,long now,float partial,Sink sink) {
        if (ChuteMotion.screen(view,s,now,partial,(g,p)->parcel(sink,Stage.OUTLET,g,p,s.chute().diameter(),false))) return;
        var tag=view.data().getCompound(ProcessWork.JOB);
        if (!tag.contains("chute_at",4) || !tag.contains("chute_kind",3)) return;
        long at=tag.getLong("chute_at");
        int count=tag.getInt("chute_count"),kind=tag.getInt("chute_kind");
        if (at<view.job().start() || now<at || now-at>=6 || count<=0
                || kind<0 || kind>=view.job().outputs().size()) return;
        var lot=view.job().outputs().get(kind);
        if (lot.empty() || count>lot.units()-retained(lot,view)) return;
        for (var port:view.outlets()) if (port.start()==at && lot.matches(port.cargo().sample())) return;
        var out=s.chute();
        var from=s.rack().at(0);
        var turn=new Vec3(from.x,out.bend().y,out.bend().z);
        var to=along(ease((now-at+partial)/6.),from,turn,out.mouth());
        parcel(sink,Stage.OUTLET,new Goods(lot.sample(),count),to,out.diameter(),false);
    }

    static void press(Route route,View view,Platen p,long now,float partial,Sink sink,PressDeck deck) {
        if (!p.visible()) return;
        var entry=route.feed().at();
        var job=view.job();
        var at=p.bed().add(0,p.thickness()*.5,0);
        if (!view.bed().empty())
            parcel(sink,Stage.QUEUED,view.bed(),entry.add(-.28,0,0),.28,false);
        if (p.approach()<1) {
            // Lower below the electrode before translating onto the hot bed.
            int lanes=view.inputs().size();
            for (int i=0;i<lanes;i++) {
                double u=(i+.5)/lanes-.5;
                var from=entry.add(0,0,.48*u);
                var to=p.bed().add(0,0,.68*u);
                var centre=along(p.approach(),from,new Vec3(from.x,to.y,from.z),to);
                var size=(float)((.45+.21*p.approach())/lanes);
                sink.seated(Stage.FEED,view.inputs().get(i),centre,(float)(.43+.35*p.approach()),
                        (float)p.thickness(),size,false);
            }
        }
        if (p.transfer()==0 && p.approach()>0) {
            // Gas is the actual recorded reagent, including component patches.
            for (var gas:job.reagents()) {
                int streams=Math.clamp(1+gas.getAmount()/250,1,4);
                for (int i=0;i<streams;i++) {
                    double u=(i+.5)/streams-.5;
                    var tip=at.add(-.51,.068,.54*u);
                    var from=route.fluidFeed()==null?entry.add(0,.12,u*.34):route.fluidFeed().at();
                    float w=(float)(.044+.064*Math.min(1,gas.getAmount()/1000.));
                    sink.parcel(Stage.FEED,gas,from.lerp(tip,p.approach()),w,w*1.3f,w);
                }
            }
        }
        // A fitted tray owns the entire new batch until the server moves it
        // into the cold bin. Taking an identical older stack only affects the bin.
        var dock=route.bin().at();
        var top=p.shoe().at(p.transfer(),route.release().at(),dock);
        var cooling=view.stock().cooling();
        for (var stack:view.bin()) {
            int incoming=!cooling.occupied() && p.transfer()<1?retained(stack,view):0;
            if (stack.units()>incoming)
                deck.add(Stage.BIN,new Goods(stack.sample(),stack.units()-incoming),dock,0);
            if (incoming>0 && p.transfer()>0)
                deck.add(Stage.RELEASE,new Goods(stack.sample(),incoming),top,p.heat());
        }
        if (p.transfer()>0 && cooling.occupied()) {
            boolean parked=p.transfer()>=1;
            for (var lot:cooling.lots())
                deck.add(parked?Stage.BIN:Stage.RELEASE,lot,parked?dock:top,cooling.heat());
        }
        if (p.chute()!=null) offload(route,view,p,now,partial,deck);
    }

    private static void offload(Route route,View view,Platen p,long now,float partial,PressDeck deck) {
        if (!view.data().contains("mechanism",10)) return;
        var chute=p.chute();
        for (var event:ActivityPulse.read(view.data(),now)) {
            if (!event.type().equals("stock_out") || event.item()==null || event.count()<=0) continue;
            // An installed hatch already owns its component-preserving Passage.
            // A stale hatch cannot re-enter by way of a less specific receipt.
            boolean handled=false;
            for (var out:view.outlets()) if (out.start()==event.start() && !out.cargo().empty()
                    && event.item().equals(BuiltInRegistries.ITEM.getKey(out.cargo().sample().getItem()))) {
                handled=true;
                break;
            }
            if (handled || event.from()==null) continue;
            var source=Vec3.atCenterOf(event.from());
            // Unknown or replaced service positions cannot borrow the old exit.
            if (source.distanceTo(chute.mouth())>.83) continue;
            var sample=event.sample();
            if (sample.isEmpty()) continue;
            var top=along(ease(event.fraction(now,partial)),route.bin().at(),chute.bend(),chute.mouth());
            deck.add(Stage.OUTLET,new Goods(sample,event.count()),top,0);
        }
    }

    /** Called only after the matching paid face, direction, type and revision pass. */
    static Vec3 outlet(Seat seat,Chute guide,Vec3 cell,Vec3 point,Vec3 dock,double progress) {
        if (seat instanceof Screen) {
            // A fitted outlet can be on the opposite post. Keep the return below
            // the moving mesh until it reaches the centre of that post.
            var from=guide.bend();
            var foot=new Vec3(cell.x,from.y,from.z);
            double distance=from.distanceTo(foot)+foot.distanceTo(cell)+cell.distanceTo(point);
            double reach=1-cell.distanceTo(point)/distance;
            return progress<reach?along(progress/reach,from,foot,cell):cell.lerp(point,(progress-reach)/(1-reach));
        }
        // A fitted outlet can be on another face. Route up inside that
        // installed frame, never through the old east port as well.
        var elbow=new Vec3(cell.x,dock.y,dock.z);
        double interior=dock.distanceTo(elbow)+elbow.distanceTo(cell);
        double fraction=interior/(interior+cell.distanceTo(point));
        if (progress<fraction) return along(progress/fraction,dock,elbow,cell);
        return cell.lerp(point,(progress-fraction)/(1-fraction));
    }
}
