package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.ui.client.machine.ProductionMotion;
import com.cybersicilian.exile_core.ui.client.machine.CarrierPose;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Passage;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Action;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Route;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.machine.WorkingParts;
import com.cybersicilian.exile_core.ui.client.machine.StrokeStock;
import com.cybersicilian.exile_core.ui.client.machine.PressTransfer;
import com.cybersicilian.exile_core.ui.client.machine.ActivityMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Poses derived only from replicated stock, the last paid job and executed transfers.
 * The bed cannot turn into a product on an attempted cut. The table owns every
 * unit, even while the drawing shows it in transit from the tool to the bin. */
final class ProcessDisplay {
    record View(CompoundTag data, Goods bed, List<Goods> bin, Job job, List<Passage> inlets,
                List<Passage> outlets, StrokeStock stock) implements ProductionMotion.Work {
        View(CompoundTag data, Goods bed,List<Goods> bin,Job job,List<Passage> inlets,List<Passage> outlets) {
            this(data,bed,bin,job,inlets,outlets,StrokeStock.simple(job));
        }
        List<Goods> inputs() { return stock.inputs(); }
    }
    private static final Map<FormedMasterBlockEntity,View> VIEWS=new WeakHashMap<>();
    static void reset() { VIEWS.clear(); AREAS.clear(); ProcessRoutes.reset(); ActivityMotion.reset(); }

    static View view(FormedMasterBlockEntity m,Route route) {
        var data=m.data();
        var previous=VIEWS.get(m);
        // Client master replaces the entire compound on each server update.
        if (previous!=null && previous.data==data) return previous;
        var registry=m.getLevel().registryAccess();
        var tag=data.getCompound(route.stock());
        int slot = data.getInt("process_slot");
        var reserves = tag.getList("reserves",Tag.TAG_COMPOUND);
        var bed = Goods.read(slot > 0 && slot <= reserves.size() ? reserves.getCompound(slot - 1) : tag, registry);
        var bin=new ProcessWork.Batch();
        for (var raw:tag.getList(route.table(),Tag.TAG_COMPOUND)) {
            bin.add(ItemStack.parseOptional(registry,(CompoundTag)raw));
        }
        var job=Job.read(data,registry);
        var current=new View(data,bed,bin.view(),job,
                Passage.all(data,registry,ProcessWork.ARRIVAL,ProcessWork.INTAKE),
                Passage.all(data,registry,ProcessWork.DISPATCH,ProcessWork.OUTFLOW),
                StrokeStock.read(data,job,registry));
        VIEWS.put(m,current);
        return current;
    }

    private static final Map<FormedMasterBlockEntity,Bounds> AREAS=new WeakHashMap<>();
    private record Bounds(View view, int turn,net.minecraft.world.phys.AABB area) {}
    static net.minecraft.world.phys.AABB bounds(FormedMasterBlockEntity m,net.minecraft.world.phys.AABB base) {
        if (m.getLevel()==null) return base;
        Route route=ProcessRoutes.get(m.model());
        if (route==null) return ActivityMotion.bounds(m,base);
        var v=view(m,route);
        var prior=AREAS.get(m);
        if (prior==null || prior.view!=v || prior.turn!=m.rotation()) {
            prior=new Bounds(v,m.rotation(),ProcessSpace.bounds(m,route,v));
            AREAS.put(m,prior);
        }
        return ActivityMotion.bounds(m,base.minmax(prior.area()));
    }

    /** Exists for one draw only. A missing carrier, model or site leaves the ordinary
     * process path intact. Never reuse a seat from an earlier face, pose or refit. */
    static final class Contact {
        final View view;
        WorkingParts.Seat seat;
        CarrierPose motion;
        Contact(View view) { this.view=view; }
    }

    static void draw(FormedMasterBlockEntity m,BlockRenderDispatcher blocks,float partial,PoseStack pose,
                     MultiBufferSource buffers,int light,float phase) {
        Route route=ProcessRoutes.get(m.model());
        if (m.getLevel()==null) return;
        float delta=Float.isNaN(phase)?partial:
                net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        if (route==null) {
            FormedBodyRenderer.signature(m,blocks,delta,pose,buffers,light,phase);
            return;
        }
        var sink=new MaterialDrawing(m,pose,buffers,light);
        var stock=arrivals(m,route,view(m,route),delta,sink);
        var contact=new Contact(stock);
        contact.motion=ProductionMotion.draw(m,stock,sink,delta,pose,buffers,light,!Float.isNaN(phase));
        FormedBodyRenderer.signature(m,blocks,delta,pose,buffers,light,phase,contact);
        if (contact.motion!=null) {
            for (var event:stock.outlets)
                passage(m,event,route,false,m.getLevel().getGameTime(),delta,sink,null,null);
            return;
        }
        if (stock.bed.empty() && stock.bin.isEmpty() && stock.job.period()==0 && stock.outlets.isEmpty()
                && stock.stock.screen().empty() && stock.stock.vessel().empty() && !stock.stock.cooling().occupied()
                && !stock.data.contains("mechanism",Tag.TAG_COMPOUND)) return;
        position(m,route,stock,delta,sink,contact.seat);
    }

    enum Stage { INLET, QUEUED, FEED, TOOL, RELEASE, BIN, OUTLET }
    interface Sink {
        void put(Stage stage, Goods item, Vec3 center, float width, float height, float depth,
                 float twist, float roll, boolean glow);
        default void parcel(Stage stage,net.neoforged.neoforge.fluids.FluidStack fluid,Vec3 p,
                            float width,float height,float depth) {}
        default void support(PressTransfer shoe,Vec3 top,double width,double depth,double heat) {}
        default void kerf(Stage stage,Goods goods,Vec3 mid,float w,float h,float d,
                          double split,double back,double front) {
            put(stage,goods,mid,w,h,d,0,0,false);
        }
        default void seated(Stage stage,Goods goods,Vec3 base,float w,float h,float d,boolean glow) {
            put(stage,goods,base.add(0,h*.5,0),w,h,d,0,0,glow);
        }
    }

    static float advance(FormedMasterBlockEntity m,long now,float partial) {
        return com.cybersicilian.exile_core.multiblock.form.ProcessFeed.at(
                m.data(),now,partial,m.body().state()==MachinePanel.Kind.WORKING);
    }

    private static View arrivals(FormedMasterBlockEntity m,Route route,View view,float partial,Sink sink) {
        long now=m.getLevel().getGameTime();
        int waiting=view.bed.units();
        for (var event:view.inlets) {
            if (passage(m,event,route,true,now,partial,sink,null,null) && view.bed.matches(event.cargo().sample()))
                waiting=Math.max(0,waiting-event.cargo().units());
        }
        if (waiting!=view.bed.units()) {
            view=new View(view.data,waiting==0?Goods.EMPTY:new Goods(view.bed.sample(),waiting),
                    view.bin,view.job,view.inlets,view.outlets,view.stock);
        }
        return view;
    }

    static void position(FormedMasterBlockEntity m,Route route,View view,float partial,Sink sink) {
        position(m,route,arrivals(m,route,view,partial,sink),partial,sink,null);
    }

    private static void position(FormedMasterBlockEntity m,Route route,View view,float partial,Sink sink,WorkingParts.Seat seat) {
        long now=m.getLevel().getGameTime();
        boolean moving=m.body().state()==MachinePanel.Kind.WORKING;
        var deck=seat instanceof WorkingParts.Platen p && route.action()==Action.PRESS?new PressDeck(p.shoe()):null;
        for (var event:view.outlets) passage(m,event,route,false,now,partial,sink,seat,deck);
        var job=view.job;
        float age=job.phase(now,partial);
        if (route.action()==Action.GRIND && BasinCargo.applies(m)) {
            BasinCargo.draw(m,route,view,partial,age,sink);
            return;
        }
        if (seat instanceof WorkingParts.Screen screen && route.hand() && route.action()==Action.SIFT) {
            LinkedStock.screen(route,view,screen,now,partial,sink);
            return;
        }
        if (seat instanceof WorkingParts.Platen press && deck!=null) {
            LinkedStock.press(route,view,press,now,partial,sink,deck);
            deck.draw(sink);
            return;
        }
        var line=SawLine.sample(m,route,partial);
        if (line!=null) {
            line.draw(route,view,sink);
            return;
        }
        if (route.hand()) {
            hand(m,route,view,age,moving,sink);
            return;
        }
        if (!route.timed()) {
            ProcessTreatment.draw(route,view,age,sink);
            return;
        }
        var action=route.action();
        Vec3 feed=route.feed().at(), tool=route.tool().at();
        float size=route.size();
        float t=curve(advance(m,now,partial));
        float exit=curve(Math.min(1,age*2.6f));
        if (!view.bed.empty()) {
            // The remaining bed is older stock. Fresh deliveries are
            // already in the inlet sleeve and cannot slow that batch.
            Vec3 at=feed.lerp(tool,t);
            Stage stage=!moving || t<=0?Stage.QUEUED:t<.8f?Stage.FEED:Stage.TOOL;
            if (action==Action.SAW) {
                // The log travels lengthwise with its end grain facing the saw.
                at=feed.lerp(tool.add(-.49,0,0),t);
                sink.put(stage,view.bed,at,1.04f,size,.51f,0,0,false);
            } else if (action==Action.TURN) {
                sink.put(stage,view.bed,at.add(.16,0,0),.82f,.36f,.36f,0,t*1080,false);
            } else {
                sink.put(stage,view.bed,at,size,size,size,0,0,false);
            }
        }
        if (exit<1 && !view.inputs().isEmpty() && action==Action.SAW) {
            float tail=1-Math.min(1,exit*1.5f);
            if (tail>.04f) {
                int lanes = view.inputs().size();
                float width = .51f / lanes;
                for (int i = 0; i < lanes; i++) {
                    double z = (i - .5 * (lanes - 1)) * width;
                    sink.put(Stage.TOOL, view.inputs().get(i), tool.add(-tail*.49, 0, z),
                            tail*.98f, size, width, 0, 0, false);
                }
            }
        }
        table(route,view,exit,sink);
    }

    private static void hand(FormedMasterBlockEntity m,Route route,View view,float age,boolean moving,Sink sink) {
        Vec3 feed=route.feed().at(), tool=route.tool().at();
        float size=route.size();
        float paid=Math.clamp((float)m.data().getInt("shaft_rpm_ticks")
                /com.cybersicilian.exile.rules.units.RotaryDrive.REVOLUTION,0f,1f);
        if (!view.bed.empty()) {
            sink.put(paid==0?Stage.QUEUED:Stage.FEED,view.bed,feed.lerp(tool,paid*.6),size,size,size,0,0,false);
        }
        if (!moving || age>=1) {
            table(route,view,1,sink);
            return;
        }
        if (!view.job.inputs().isEmpty() && age<.58f) {
            float walk=curve(Math.min(1,age/.32f));
            Vec3 at=feed.lerp(tool,walk);
            float turn=0,roll=0;
            float pressure=Math.clamp((age-.32f)/.26f,0f,1f);
            float width=size,height=size;
            boolean hot=false;
            if (walk>=1) switch (route.action()) {
                case CRUSH, PRESS, HAMMER -> {
                    height=size*(1-.72f*pressure);
                    width=size*(1+.24f*pressure);
                    at=at.add(0,(height-size)*.5,0);
                }
                case SIFT -> at=at.add(size*.32*Math.sin(pressure*Math.PI*6),-pressure*size*.34,0);
                case WASH, PULP, CHILL -> {
                    double a=pressure*Math.PI*2;
                    at=at.add(Math.sin(a)*size*.66,-size*pressure*.36,(1-Math.cos(a))*size*.42);
                    turn=pressure*360;
                }
                case HEAT, DISCHARGE, FOCUS -> {
                    hot=pressure>.22f;
                    at=at.add(0,Math.sin(pressure*Math.PI)*size*.34,0);
                }
                case SPIN -> roll=pressure*540;
                case CONDENSE -> { width*=1-.5f*pressure; height=width; }
                default -> {}
            }
            sink.put(walk<1?Stage.FEED:Stage.TOOL,view.job.inputs().getFirst(),at,width,height,size,turn,roll,hot);
        }
        float t=curve(Math.clamp((age-.58f)/.42f,0f,1f));
        if (age>=.58f && (view.job.destination().equals("PLAYER") || view.job.destination().equals("CHUTE"))) {
            // Direct-hand and chute strokes deliver immediately. There is no stored pile.
            for (var g:view.job.unshipped()) {
                sink.put(Stage.RELEASE,g,route.release().at().lerp(route.bin().at(),t),size,size,size,0,0,false);
            }
        }
        table(route,view,t,sink);
    }

    static void table(Route route,View view,float exit,Sink sink) {
        int lane=0;
        for (var stack:view.bin) {
            if (lane>=5) break;
            int fresh=0;
            if (exit<1) for (var product:view.job.unshipped()) {
                if (product.matches(stack.sample())) fresh=Math.min(stack.units(),product.units());
            }
            Vec3 bin=route.bin().at();
            boolean wood=route.action()==Action.SAW && stack.sample().getItem() instanceof net.minecraft.world.item.BlockItem;
            if (wood && lane==0) {
                int piled=stack.units()-fresh;
                // Up to six bundles fit under the gantry. Every unit belongs
                // to one bundle. Reserve a clear landing for the newest cut.
                int layers=Math.min(fresh>0?5:6,rows(piled));
                for (int i=0;i<layers;i++) board(sink,Stage.BIN,bundle(stack,piled,i,layers),bin.add(0,i*.15,0),1.79f);
                if (fresh>0) {
                    int pieces=Math.min(6-layers,Math.min(4,rows(fresh)));
                    Vec3 start=route.release().at();
                    for (int i=0;i<pieces;i++) {
                        float k=pieces==1?0:i/(float)(pieces-1)-.5f;
                        double top=(layers+i)*.15;
                        var p=start.add(0,k*.25,0).lerp(bin.add(0,top,0),exit)
                                .add(0,.10*Math.sin(exit*Math.PI),k*.24*Math.sin(exit*Math.PI));
                        board(sink,Stage.RELEASE,bundle(stack,fresh,i,pieces),p,.13f+1.66f*exit);
                    }
                }
            } else {
                float size=route.size()*.86f;
                Vec3 home=bin.add(0,(lane%3)*(size*.53),lane/3*size*.58);
                if (stack.units()>fresh)
                    sink.put(Stage.BIN,new Goods(stack.sample(),stack.units()-fresh),home,size,size,size,0,0,false);
                if (fresh>0 && (exit>0 || route.timed())) {
                    var p=route.release().at().lerp(home,exit).add(0,.1*Math.sin(exit*Math.PI),0);
                    sink.put(Stage.RELEASE,new Goods(stack.sample(),fresh),p,size,size,size,0,0,false);
                }
            }
            lane++;
        }
    }
    private static Goods bundle(Goods stack,int total,int index,int groups) {
        return new Goods(stack.sample(),total/groups+(index<total%groups?1:0));
    }
    private static int rows(int count) { return count<=0?0:Math.min(6,1+(count-1)/6); }
    private static void board(Sink sink,Stage stage,Goods product,Vec3 p,float length) {
        sink.put(stage,product,p,length,.125f,.66f,0,0,false);
    }
    private static boolean passage(FormedMasterBlockEntity m,Passage event,Route route,boolean into,
                                long now,float partial,Sink sink,WorkingParts.Seat seat,PressDeck deck) {
        float t=event.phase(now,partial);
        if (t>=1 || !event.side().getAxis().isHorizontal()) return false;
        var level=m.getLevel();
        BlockPos at=m.getBlockPos().offset(event.offset());
        boolean wet=!event.liquid().isEmpty();
        var role=wet?(into?Role.FLUID:Role.DRAIN):(into?Role.INPUT:Role.OUTPUT);
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || !part.fitted() || !part.masterPos().equals(m.getBlockPos())
                || part.rack().role(event.side())!=role
                || part.rack().revision(event.side())!=event.revision()) return false;
        var point=Vec3.atCenterOf(event.offset()).relative(event.side(),.64);
        point=ProcessSpace.drawing(m,point);
        Vec3 dock=into?route.feed().at():route.bin().at();
        if (!wet) dock=ProductionMotion.dock(m,into,dock,event.cargo());
        if (!wet && !into && seat!=null && seat.chute()!=null) {
            if (seat.visible()) {
                var cell=ProcessSpace.drawing(m,Vec3.atCenterOf(event.offset()));
                var where=LinkedStock.outlet(seat,seat.chute(),cell,point,dock,curve(t));
                if (deck!=null) deck.add(Stage.OUTLET,event.cargo(),where,0);
                else LinkedStock.parcel(sink,Stage.OUTLET,event.cargo(),where,seat.chute().diameter(),false);
            }
            return true;
        }
        if (wet) {
            dock=into?(route.fluidFeed()==null?route.feed().at().add(-route.size(),.29,0):route.fluidFeed().at())
                    :route.fluidBin()==null?route.bin().at():route.fluidBin().at();
        }
        // Traverse the short inlet sleeve, then the local service run. Drawing
        // in the same controller-space pose keeps the joint on its actual side.
        Vec3 joint=point.add(0,Math.max(0,dock.y-point.y),0);
        float u=into?t:1-t;
        var p=u<.33f ? point.lerp(joint,curve(u/.33f)) : joint.lerp(dock,curve((u-.33f)/.67f));
        float size=Math.min(.34f,route.size());
        var stage=into?Stage.INLET:Stage.OUTLET;
        if (wet) {
            float width=(.34f+.46f*Math.min(1,event.liquid().getAmount()/250f))*size;
            sink.parcel(stage,event.liquid(),p,width,width*1.2f,width);
        } else sink.put(stage,event.cargo(),p,size,size,size,0,0,false);
        return true;
    }
    private static float curve(float x) { return x*x*(3-2*x); }
    private ProcessDisplay() {}
}
