package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Sink;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.View;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Action;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Route;
import net.minecraft.world.phys.Vec3;

/** A material transaction can transform solids, liquid, both or neither.
 * The controller has already paid and recorded these quantities. Original
 * sight glasses continue to display the actual contents of each vessel.
 */
final class ProcessTreatment {
    private ProcessTreatment() {}

    static void draw(Route route,View view,float age,Sink sink) {
        float size=route.size();
        Vec3 feed=route.feed().at(), tool=route.tool().at(), release=route.release().at(), bin=route.bin().at();
        var job=view.job();
        var action=route.action();
        if (!view.bed().empty()) sink.put(Stage.QUEUED,view.bed(),feed,size,size,size,0,0,false);
        if (age>=1) {
            ProcessDisplay.table(route,view,1,sink);
            return;
        }
        // Keep the staged transfer short on long-period machines. The remainder
        // of the period belongs to the tank, retained barrel or output table.
        float progress=Math.min(1,age*Math.max(1,job.period()/100f));
        if (!job.legs().isEmpty()) {
            collect(route,view,progress,sink);
            return;
        }
        float approach=phase(progress,0,.30f);
        float work=phase(progress,.30f,.64f);
        float exit=phase(progress,.64f,1);
        Vec3 entering=feed.lerp(tool,approach);
        // A bowl leaves the coagulation tank when the wet sheets are hung.
        // The press releases actual plastic in a separate transaction.
        if (action==Action.CURE && !job.inputs().isEmpty()) release=tool;
        float angle=work*360;
        if (progress<.64f) {
            int index=0;
            for (var used:job.inputs()) {
                int lane=index++;
                var offset=spread(lane,job.inputs().size(),size);
                var p=entering.add(offset.scale(action==Action.ASSEMBLE?1-work:1));
                float w=size,h=size,d=size,turn=0,roll=0;
                boolean hot=false;
                if (approach>=1) switch (action) {
                    case ASSEMBLE -> {
                        p=p.add(0,size*(.17*Math.sin(work*Math.PI)-.3*work),0);
                        w=h=d=size*(1-.42f*work);
                        turn=90*work;
                    }
                    case FIRE, SMELT -> {
                        hot=work>.12;
                        w*=1+.18f*work;
                        h*=1-(action==Action.SMELT?.58f:.1f)*work;
                        p=p.add(0,(h-size)*.5,0);
                    }
                    case MIX, WASH, RECLAIM, DIGEST, CURE -> {
                        double theta=work*2*Math.PI;
                        p=p.add(Math.sin(theta)*size*.63,-work*size*.48,(1-Math.cos(theta))*size*.48);
                        turn=angle;
                        w=h=d=size*(1-.42f*work);
                    }
                    case WEAVE -> {
                        p=p.add(0,.08*Math.sin(work*Math.PI*4),0);
                        w*=1+work;
                        h*=1-work*.85f;
                        roll=angle*2;
                    }
                    case PRESS, HAMMER -> {
                        h*=1-work*.68f;
                        w*=1+work*.42f;
                        p=p.add(0,(h-size)*.5,0);
                        hot=work>.23f;
                    }
                    case FOCUS -> {
                        w=h=d=size*(1-work*.92f);
                        hot=true;
                    }
                    default -> {}
                }
                sink.put(approach<1?Stage.FEED:Stage.TOOL,used,p,w,h,d,turn,roll,hot);
            }
            for (var reagent:job.reagents()) {
                int streams=Math.clamp(1+reagent.getAmount()/250,1,4);
                for (int i=0;i<streams;i++) {
                    double theta=(work+i/(double)streams)*2*Math.PI;
                    var source=route.fluidFeed()==null?feed.add(-size,.29,0):route.fluidFeed().at();
                    var target=tool.add(Math.cos(theta)*size*.58,Math.sin(theta)*size*.53,.04*i);
                    var parcel=source.lerp(target,approach);
                    float width=(float)(size*(.22+.33*Math.min(1,reagent.getAmount()/1000.)));
                    float length=width;
                    if (action==Action.SEPARATE) {
                        parcel=parcel.lerp(release,work).add(Math.sin(theta)*.1,0,0);
                        length=width*(2-work);
                    }
                    sink.parcel(approach<1?Stage.FEED:Stage.TOOL,reagent,parcel,width,length,width);
                }
            }
        } else if (progress<1) {
            int index=0;
            for (var liquid:job.undrained()) {
                var end=route.fluidBin()==null?bin:route.fluidBin().at();
                var p=(route.fluidBin()==null?release:tool).lerp(end,exit);
                p=p.add(spread(index++,job.undrained().size(),size*.6f));
                sink.parcel(Stage.RELEASE,liquid,p,size*.48f,size*.58f,size*.48f);
            }
            if (job.destination().equals("CHUTE") || job.destination().equals("PLAYER")) {
                index=0;
                for (var good:job.unshipped()) {
                    var p=release.lerp(bin,exit).add(spread(index++,job.unshipped().size(),size));
                    var hot=(action==Action.FIRE || action==Action.SMELT) && exit<.8f;
                    sink.put(Stage.RELEASE,good,p,size,size,size,0,0,hot);
                }
            }
        }
        ProcessDisplay.table(route,view,exit,sink);
    }

    /** Lift a harvest vertically, swing along the carriage, then drop it into
     * the bin. Supplies travel in reverse. Milk and stew return only after
     * their empty vessels arrive. A pass can service several stalls at once. */
    private static void collect(Route route,View view,float progress,Sink sink) {
        if (progress>=1) return;
        var legs=view.job().legs();
        boolean exchange=!view.job().inputs().isEmpty() && !view.job().outputs().isEmpty();
        float size=route.size();
        for (int i=0;i<legs.size();i++) {
            var leg=legs.get(i);
            boolean returning=leg.outward();
            float t=exchange ? (returning?progress*2-1:progress*2) : progress;
            if (t<0 || t>=1) continue;
            float path=returning?t:1-t;
            var dock=(returning?route.bin():route.feed()).at();
            var spindle=route.tool().at();
            var start=Vec3.atCenterOf(leg.offset()).add(0,.12,0);
            var raised=new Vec3(start.x,Math.max(spindle.y,start.y+.32),start.z);
            var elbow=new Vec3(spindle.x,raised.y,start.z);
            var rail=raised.lerp(elbow,phase(path,.23f,.43f));
            var p=start.lerp(rail,phase(path,0,.23f)).lerp(spindle,phase(path,.43f,.73f));
            if (returning) p=p.lerp(route.release().at(),phase(path,.73f,.81f));
            p=p.lerp(dock,phase(path,returning?.81f:.73f,1));
            // Converge at the port, keeping mixed catches legible at the tool.
            // Keep large simultaneous harvests inside the drawing. The initial
            // point distinguishes each cell, the hand-off fits on the rail.
            var offset=spread(i%16,Math.min(16,legs.size()),size*.57f);
            p=p.add(offset.scale(Math.sin(path*Math.PI)));
            var stage=path<.73f?Stage.TOOL:returning?Stage.RELEASE:Stage.FEED;
            sink.put(stage,leg.cargo(),p,size,size,size,90*path,0,false);
        }
    }

    /** Keep mixed materials legible up to the bounded sample count. */
    private static Vec3 spread(int i,int n,float scale) {
        if (n<=1) return Vec3.ZERO;
        int columns=Math.min(n,4);
        return new Vec3((i%columns-(columns-1)*.5)*scale*.77, (i/columns)*scale*.62,0);
    }

    private static float phase(float t,float start,float end) {
        float x=Math.clamp((t-start)/(end-start),0f,1f);
        return x*x*(3-2*x);
    }
}
