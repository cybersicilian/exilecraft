package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.form.NativeWindow;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessDisplay.Stage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** Visible routes for mounted native machines. Each retained stock item or
 * liquid comes from the original controller. A valve's direction is in world
 * axes, while left-to-right work follows the current fittings on the support. */
final class NativeDisplay {
    private NativeDisplay() {}

    static AABB bounds(FormedPartBlockEntity part) {
        var box=new AABB(part.getBlockPos()).inflate(.45);
        var w=part.nativeWindow();
        if (w!=null && w.bed()!=null && w.bed().bay()!=null) {
            var at=part.masterPos().offset(w.bed().bay().offset()).above();
            return box.minmax(new AABB(at));
        }
        return box;
    }

    static void draw(FormedPartBlockEntity part,float partial,PoseStack pose,MultiBufferSource out,int fallback) {
        var world=part.getLevel();
        if (world==null) return;
        var w=part.nativeWindow();
        long now=world.getGameTime();
        var at=part.getBlockPos();
        passage(part,w.incoming(),true,now,partial,pose,out,fallback);
        passage(part,w.outgoing(),false,now,partial,pose,out,fallback);
        var bed=w.bed();
        if (bed==null || !world.hasChunkAt(part.masterPos())) return;
        var bay=bed.bay();
        float phase=w.phase(now,partial);
        boolean tools=!bed.action().equals("NATIVE") && !bed.action().equals("FOCUS") && !bed.action().equals("STORE");
        if (tools && bay!=null) {
            var support=part.masterPos().offset(bay.offset());
            var above=support.above();
            if (world.hasChunkAt(above) && world.isEmptyBlock(above) && world.getBlockState(support).getBlock() instanceof MachineFrame) {
                var centre=Vec3.atCenterOf(support.subtract(at)).add(0,.5,0);
                int light=FormedMasterRenderer.surfaceLight(world,above,LevelRenderer.getLightColor(world,above));
                pose.pushPose();
                orient(pose,centre,bay.side());
                var bench=new NativeBench(world.getBlockState(support),pose,out,light);
                job(part,bed,bench,bay.side(),phase,now,partial,new MaterialDrawing(part,pose,out,light));
                pose.popPose();
            }
        }
        for (Direction side:part.rack().faces()) {
            if (part.rack().role(side)!=Role.PANEL) continue;
            var front=at.relative(side);
            int light=world.hasChunkAt(front)?LevelRenderer.getLightColor(world,front):fallback;
            pose.pushPose();
            orient(pose,new Vec3(.5,.5,.5).relative(side,.547),side);
            var bench=new NativeBench(part.getBlockState(),pose,out,light);
            if (tools && bay==null) {
                // No clearance beside the housing. Use the actual panel aperture,
                // away from the working volume, paths, and the player's controls.
                pose.pushPose();
                pose.translate(0,-.264,-.035);
                pose.scale(.76f,.78f,.14f);
                job(part,bed,bench,side,phase,now,partial,new MaterialDrawing(part,pose,out,light));
                pose.popPose();
            }
            bench.indicator(phase,0xffffba51,-.318f);
            pose.popPose();
        }
    }

    private static void orient(PoseStack pose,Vec3 origin,Direction side) {
        pose.translate(origin.x,origin.y,origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(180-side.toYRot()));
    }

    private static void passage(FormedPartBlockEntity part,List<ProcessWork.Passage> events,boolean entry,
                                long now,float partial,PoseStack pose,MultiBufferSource out,int fallback) {
        var world=part.getLevel();
        for (var e:events) {
            var side=e.side();
            float phase=e.phase(now,partial);
            if (phase>=1 || !valid(part,e,entry)) continue;
            var at=part.getBlockPos().relative(side);
            int light=world.hasChunkAt(at)?LevelRenderer.getLightColor(world,at):fallback;
            float u=entry?1-phase:phase;
            var center=new Vec3(.5,.5,.5).relative(side,.32+.51*u);
            if (!e.liquid().isEmpty()) {
                float size=.105f+.058f*Math.min(1,e.liquid().getAmount()/250f);
                ProcessFluids.draw(e.liquid(),center,size,size,size,pose,out,light);
            } else {
                var drawing=new MaterialDrawing(part,pose,out,light);
                drawing.put(entry?Stage.INLET:Stage.OUTLET,e.cargo(),center,.245f,.215f,.22f,
                        180-side.toYRot(),0,false);
            }
        }
    }

    private static boolean valid(FormedPartBlockEntity part,ProcessWork.Passage e,boolean entry) {
        Role expected=e.liquid().isEmpty()?(entry?Role.INPUT:Role.OUTPUT):(entry?Role.FLUID:Role.DRAIN);
        return part.fitted() && part.rack().role(e.side())==expected && part.rack().revision(e.side())==e.revision()
                && part.getBlockPos().equals(part.masterPos().offset(e.offset()));
    }

    private static List<ProcessWork.Passage> recent(FormedPartBlockEntity part,NativeWindow.Port inlet) {
        if (inlet==null) return List.of();
        var level=part.getLevel();
        var at=part.masterPos().offset(inlet.offset());
        if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof FormedPartBlockEntity member
                && member.masterPos().equals(part.masterPos()) && member.nativeWindow()!=null)
            return member.nativeWindow().incoming();
        return List.of();
    }

    private static void job(FormedPartBlockEntity part,NativeWindow.Bed bed,NativeBench bench,Direction side,float phase,
                            long now,float partial,MaterialDrawing sink) {
        var right=Vec3.atLowerCornerOf(side.getClockWise().getNormal());
        var a=bed.inlet();
        var b=bed.outlet();
        boolean reverse=a!=null && b!=null && Vec3.atLowerCornerOf(b.offset().subtract(a.offset())).dot(right)<0;
        int sign=reverse?-1:1;
        bench.work(bed,phase,reverse);
        var arrivals=recent(part,a);
        int count=Math.min(4,bed.stock().size());
        for (int i=0;i<count;i++) {
            var item=bed.stock().get(i);
            int held=item.units();
            for (var flight:arrivals) {
                if (flight.side()==a.side() && flight.phase(now,partial)<.65f && flight.cargo().matches(item.sample()))
                    held=Math.max(0,held-flight.cargo().units());
            }
            if (held==0) continue;
            boolean heat=switch(bed.action()) {
                case "HEAT","SMELT","FIRE","DISCHARGE" -> true;
                default -> false;
            };
            boolean press=switch(bed.action()) {
                case "CRUSH","PRESS","ROLL" -> true;
                default -> false;
            };
            double approach=Math.min(1,phase*2.2);
            double x=sign*(-.342+.342*approach);
            double z=(i-(count-1)*.5)*.109;
            float scale=count==1?.164f:.105f;
            float h=press?scale*(1-.58f*phase):scale;
            float angle=bed.action().equals("SPIN")?phase*1080:0;
            sink.put(phase<.45?Stage.FEED:Stage.TOOL,new Goods(item.sample(),held),new Vec3(x,.18+h*.5,z),
                    scale,h,scale,180-side.toYRot()+angle,0,heat && phase>.48);
        }
        long elapsed=now-bed.released();
        float age=bed.released()<0 || elapsed<0?1:Math.min(1,(elapsed+partial)/7f);
        int products=Math.min(4,bed.products().size());
        for (int i=0;i<products;i++) {
            var good=bed.products().get(i);
            int layers=Math.min(3,good.units());
            for (int j=0;j<layers;j++) {
                double x=sign*.372*(j==layers-1?age:1);
                double z=(i-(products-1)*.5)*.108;
                sink.put(age==1?Stage.BIN:Stage.RELEASE,good,new Vec3(x,.233+.094*j,z),
                        .128f,.09f,.105f,180-side.toYRot(),0,false);
            }
        }
        for (int i=0;i<Math.min(2,bed.wet().size());i++) {
            var f=bed.wet().get(i);
            float fill=level(f,.284f);
            sink.parcel(Stage.TOOL,f,new Vec3(0,.189+fill/2,.07-i*.16),.133f,fill,.132f);
            if (phase>0) sink.parcel(Stage.FEED,f,new Vec3(-.13*sign,.259+phase*.22,-.065),.045f,.052f,.045f);
        }
        for (int i=0;i<Math.min(2,bed.gases().size());i++) {
            var f=bed.gases().get(i);
            float fill=level(f,.264f);
            sink.parcel(Stage.BIN,f,new Vec3((i==0?-.275:.275)*sign,.245+fill/2,.032),.122f,fill,.122f);
        }
    }

    private static float level(FluidStack f,float max) {
        return Math.max(.018f,max*Math.min(1,f.getAmount()/8000f));
    }
}
