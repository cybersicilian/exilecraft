package com.cybersicilian.exile_core.compat.ars.runes;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import static java.lang.Math.*;

/** Ground-plane strokes. Arrows follow actual outputs. Enclosing orbits fit reachable nodes. */
public final class CircleInk implements BlockEntityRenderer<RuneEntity> {
    static void init(IEventBus bus){
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->
            e.registerBlockEntityRenderer(Runes.TYPE.get(),ctx->new CircleInk()));
    }
    private static final int GOLD=0xe3a147, INK=0x54ebe4, LIGHT=0xfff4ac, LILAC=0xbf86ff;
    private record Pen(VertexConsumer v,PoseStack.Pose pose){
        void point(double x,double z,int c,double intensity){
            v.addVertex(pose,(float)(x+.5),1.012f,(float)(z+.5)).setColor(
                (float)((c>>16)/255.0),(float)(((c>>8)&255)/255.0),(float)((c&255)/255.0),(float)intensity);
        }
        void line(double x,double z,double u,double w,double width,int c,double a){
            double k=width/(2*max(.0001,hypot(u-x,w-z))),dx=(z-w)*k,dz=(u-x)*k;
            point(x+dx,z+dz,c,a);point(u+dx,w+dz,c,a);
            point(u-dx,w-dz,c,a);point(x-dx,z-dz,c,a);
        }
        void radial(double x,double z,double r,double a,double s,double b,double width,int color,double alpha){
            line(x+r*cos(a),z+r*sin(a),x+s*cos(b),z+s*sin(b),width,color,alpha);
        }
    }
    private static boolean occupied(Level level,BlockPos start,double x,double z){
        int dx=(int)round(x),dz=(int)round(z);
        if(hypot(x-dx,z-dz)>.48)return false;
        BlockPos p=start.offset(dx,0,dz);
        return level.hasChunkAt(p) && level.getBlockState(p).getBlock() instanceof RuneBlock;
    }
    private static void orbit(Level level,BlockPos start,boolean child,Pen pen){
        Set<BlockPos> seen=new HashSet<>();
        var q=new ArrayDeque<BlockPos>();q.add(start);
        int left=0,right=0,top=0,bottom=0;
        while(!q.isEmpty()&&seen.size()<40){
            var p=q.remove();
            if(!seen.add(p))continue;
            int x=p.getX()-start.getX(),z=p.getZ()-start.getZ();
            left=min(left,x);right=max(right,x);top=min(top,z);bottom=max(bottom,z);
            BlockState b=level.getBlockState(p);
            if(!(b.getBlock() instanceof RuneBlock))continue;
            var role=Mark.values()[b.getValue(RuneBlock.MARK)];
            if((role==Mark.JOIN&&!child)||role==Mark.RETURN||(role==Mark.CALL&&!p.equals(start)))continue;
            for(Direction d:Direction.Plane.HORIZONTAL){
                if((b.getValue(RuneBlock.LINKS)&Circuit.bit(d))==0)continue;
                var next=p.relative(d);
                if(!level.hasChunkAt(next))continue;
                var neighbor=level.getBlockState(next);
                if(!(neighbor.getBlock() instanceof RuneBlock))continue;
                if(role==Mark.READ&&neighbor.getValue(RuneBlock.MARK)==Mark.STORE.ordinal())continue;
                q.add(next);
            }
        }
        if(seen.size()<3)return;
        double x=(left+right)*.5,z=(top+bottom)*.5;
        double r=0;
        for(BlockPos b:seen)r=max(r,hypot(b.getX()-start.getX()-x,b.getZ()-start.getZ()-z));
        r+=.45;
        if(r>8)return;
        int color=child?LILAC:GOLD;
        int n=16*max(6,(int)ceil(r*4));
        for(int i=0;i<n;i++){
            double a=i*2*PI/n,b=(i+1)*2*PI/n;
            double mid=(a+b)*.5;
            if(occupied(level,start,x+r*cos(mid),z+r*sin(mid))
                ||occupied(level,start,x+(r+.18)*cos(mid),z+(r+.18)*sin(mid)))continue;
            pen.radial(x,z,r,a,r,b,.023,color,.95);
            pen.radial(x,z,r+.15,a,r+.15,b,.012,color,.85);
            if(i%2==0)pen.radial(x,z,r+.025,a,r+(i%8==0?.22:.095),a,.019,color,.78);
            if(i%8==0){
                pen.radial(x,z,r+.23,a,r+.15,b,.025,LIGHT,.95);
                pen.radial(x,z,r+.23,a,r+.15,2*a-b,.025,LIGHT,.95);
            }
        }
    }
    @Override public void render(RuneEntity node,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var state=node.getBlockState();
        if(!(state.getBlock() instanceof RuneBlock)||node.getLevel()==null)return;
        var role=Mark.values()[state.getValue(RuneBlock.MARK)];
        boolean hot=state.getValue(RuneBlock.ACTIVE);
        int mask=state.getValue(RuneBlock.LINKS);
        var pen=new Pen(buffers.getBuffer(RenderType.lightning()),pose.last());
        for(Direction d:Direction.Plane.HORIZONTAL){
            if((mask&Circuit.bit(d))==0)continue;
            int x=d.getStepX(),z=d.getStepZ();
            if(role==Mark.READ){
                var other=node.getLevel().getBlockState(node.getBlockPos().relative(d));
                if(other.getBlock() instanceof RuneBlock && other.getValue(RuneBlock.MARK)==Mark.STORE.ordinal()){
                    for(double k=.32;k<.68;k+=.1)pen.line(k*x,k*z,(k+.065)*x,(k+.065)*z,.028,LILAC,.95);
                    continue;
                }
            }
            for(int j:new int[]{-1,1}){
                double dx=j*z*.06,dz=-j*x*.06;
                pen.line(.3*x+dx,.3*z+dz,.70*x+dx,.70*z+dz,.015,GOLD,.95);
                pen.line(.46*x+dx,.46*z+dz,.55*x,.55*z,.028,hot?LIGHT:INK,1);
            }
            pen.line(.30*x,.30*z,.70*x,.70*z,hot?.055:.024,hot?LIGHT:INK,.95);
            if(hot)pen.line(.30*x,.30*z,.70*x,.70*z,.16,GOLD,.3);
        }
        if(role==Mark.FORK||role==Mark.CALL)orbit(node.getLevel(),node.getBlockPos(),role==Mark.CALL,pen);
    }
    @Override public AABB getRenderBoundingBox(RuneEntity node){return new AABB(node.getBlockPos()).inflate(10);}
}
