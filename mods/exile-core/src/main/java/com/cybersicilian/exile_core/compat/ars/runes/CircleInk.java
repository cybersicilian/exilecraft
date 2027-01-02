package com.cybersicilian.exile_core.compat.ars.runes;

import com.mojang.blaze3d.vertex.*;
import com.cybersicilian.exile.rules.spellcraft.RuneFootprint;
import com.cybersicilian.exile.rules.spellcraft.RuneBands;
import com.cybersicilian.exile.rules.spellcraft.RuneMaterials;
import com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import static java.lang.Math.*;

/** Ground-plane strokes. Arrows follow actual outputs. Enclosing orbits fit reachable nodes. */
public final class CircleInk implements BlockEntityRenderer<RuneEntity> {
    static void init(IEventBus bus){
        bus.addListener(RuneGlow::register);
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->
            e.registerBlockEntityRenderer(Runes.TYPE.get(),ctx->new CircleInk()));
    }
    private static final int GOLD=0xe3a147, INK=0x54ebe4, LIGHT=0xfff4ac, LILAC=0xbf86ff;
    private static int color(Base base,int plain){
        return switch(base){
            case STONE -> plain;
            case BLACKSTONE -> 0xbfb3d4;
            case COPPER -> 0xff792a;
            case IRON -> 0xdce5f2;
            case GOLD -> 0xffc123;
            case LAPIS -> 0x2585ff;
            case AMETHYST -> 0xb060ff;
            case EMERALD -> 0x19f684;
        };
    }
    // Both layers are depth-tested against the world, but neither occludes the other at a crossing.
    private static final RenderType STROKES=RenderType.create("exile_rune_strokes",
            DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,1536,false,false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));
    private record Pen(VertexConsumer v,PoseStack.Pose pose,float y){
        void band(RuneFootprint.Orbit ring,boolean outer,int color,double alpha){
            RuneBands.emit(ring,outer,(ax,az,bx,bz,cx,cz,dx,dz)->{
                point(ax,az,color,alpha);point(bx,bz,color,alpha);
                point(cx,cz,color,alpha);point(dx,dz,color,alpha);
            });
        }
        void inlay(int color,boolean hot){
            // Wash the visible stone with light and pick out a bevel. No opaque plate or depth write.
            double a=hot?.46:.22;
            point(-.415,-.415,color,a);point(.415,-.415,color,a);
            point(.415,.415,color,a);point(-.415,.415,color,a);
            for(int side:new int[]{-1,1}){
                line(-.43,.423*side,.43,.423*side,.018,color,.68);
                line(.423*side,-.43,.423*side,.43,.018,color,.68);
            }
        }
        void point(double x,double z,int c,double intensity){
            v.addVertex(pose,(float)(x+.5),y,(float)(z+.5)).setColor(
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
    private record Border(long sample,RuneFootprint.Orbit ring,Base material){}
    private final WeakHashMap<RuneEntity,Border> borders=new WeakHashMap<>();
    private void orbit(RuneEntity node,boolean child,Pen pen){
        Level level=node.getLevel();
        var start=node.getBlockPos();
        long sample=Math.floorDiv(level.getGameTime()+start.asLong(),5);
        var seen=borders.get(node);
        if(seen==null || seen.sample()!=sample){
            var ring=RuneFootprint.orbit(cell->RuneGround.shown(level,start.offset(cell.x(),0,cell.z())));
            var rim=RuneMaterials.attune(ring,c->RuneGround.material(level,start.offset(c.x(),0,c.z()),true));
            seen=new Border(sample,ring,rim.map(RuneMaterials.Ring::base).orElse(Base.STONE));
            borders.put(node,seen);
        }
        var ring=seen.ring();
        if(!ring.drawable())return;
        double x=ring.x(),z=ring.z(),r=ring.radius();
        int color=color(seen.material(),child?LILAC:GOLD);
        double a0=seen.material()==Base.STONE?.14:.36;
        RuneBands.fill(ring,(a,b,c,d,e,f,g,h)->{
            pen.point(a,b,color,a0);pen.point(c,d,color,a0);pen.point(e,f,color,a0);pen.point(g,h,color,a0);
        });
        pen.band(ring,false,color,.96);
        pen.band(ring,true,color,.9);
        // The eight compass points decorate the outside stroke. They never replace a segment.
        for(int i=0;i<8;i++){
            double a=i*PI/4,angle=.095/(r+RuneBands.STEP);
            for(int sign:new int[]{-1,1})pen.radial(x,z,r+RuneFootprint.TIP,a,
                    r+RuneBands.STEP,a+angle*sign,RuneFootprint.THICKNESS,LIGHT,.87);
        }
    }
    private static void trace(Pen pen,int mask,boolean hot,int ink){
        Direction d=Direction.from2DDataValue(Integer.numberOfTrailingZeros(mask));
        double x=d.getStepX(),z=d.getStepZ();
        for(int j:new int[]{-1,1}){
            double dx=j*z*.06,dz=-j*x*.06;
            pen.line(-.32*x+dx,-.32*z+dz,.32*x+dx,.32*z+dz,.015,ink,.83);
        }
        pen.line(-.32*x,-.32*z,.32*x,.32*z,hot?.065:.038,hot?LIGHT:ink,.95);
        if(hot)pen.line(-.32*x,-.32*z,.32*x,.32*z,.14,GOLD,.32);
    }
    @Override public void render(RuneEntity node,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var state=node.getBlockState();
        if(!(state.getBlock() instanceof RuneBlock)||node.getLevel()==null)return;
        var role=Mark.values()[state.getValue(RuneBlock.MARK)];
        boolean hot=state.getValue(RuneBlock.ACTIVE);
        boolean crossing=role==Mark.RELAY && RuneGround.shown(node.getLevel(),node.getBlockPos()).kind()==RuneFootprint.Kind.SPAN;
        if(!crossing && role!=Mark.SYLLABLE)RuneGlow.draw(state, pose.last(), buffers);
        int mask=state.getValue(RuneBlock.LINKS);
        var strokes=buffers.getBuffer(STROKES);
        var pen=new Pen(strokes,pose.last(),1.010f);
        var level=node.getLevel();
        var start=node.getBlockPos();
        Base base=RuneGround.material(level,start,false);
        if(crossing)trace(pen,mask,hot,color(base,INK));
        else if(base!=Base.STONE && base!=Base.BLACKSTONE && role!=Mark.BLANK)pen.inlay(color(base,INK),hot);
        if (role == Mark.SYLLABLE && node.drawing != null && node.drawing.length == Syllabary.BYTES) {
            boolean lit = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT);
            int tint = hot ? LIGHT : lit ? INK : 0x536074;
            int turns = (node.face.get2DDataValue() + 2) % 4;
            for (int i = 0; i < 1024; i++) {
                if (!Syllabary.pixel(node.drawing, i)) continue;
                int x = i % 32, z = i / 32;
                for (int j = 0; j < turns; j++) {
                    int u = 31 - z;
                    z = x;
                    x = u;
                }
                double u = (x - 16) / 32., v = (z - 16) / 32.;
                pen.point(u, v, tint, 1);
                pen.point(u, v + 1./32, tint, 1);
                pen.point(u + 1./32, v + 1./32, tint, 1);
                pen.point(u + 1./32, v, tint, 1);
            }
        }
        if(role.survey()){
            int dots=role.ordinal()-Mark.MATCH.ordinal()+1;
            for(int i=0;i<dots;i++){
                double x=.13*(i-(dots-1)/2.0);
                pen.line(x-.027,.365,x+.027,.365,.054,hot?LIGHT:INK,.95);
            }
        }
        if(state.getValue(RuneBlock.CONDUIT)){
            int tint=state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)?INK:GOLD;
            for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}){
                pen.line(a*.29,b*.44,a*.44,b*.44,.032,tint,.9);
                pen.line(a*.44,b*.44,a*.44,b*.29,.032,tint,.9);
                pen.line(a*.36,b*.36,a*.44,b*.44,.022,tint,.9);
            }
        }
        for(Direction d:Direction.Plane.HORIZONTAL){
            if((mask&Circuit.bit(d))==0)continue;
            int x=d.getStepX(),z=d.getStepZ();
            BlockPos next=start.relative(d);
            int path=crossing?color(base,INK):RuneGround.shown(level,next).kind()==RuneFootprint.Kind.SPAN
                    ?color(RuneGround.material(level,next,false),INK):INK;
            if(role==Mark.READ){
                var other=node.getLevel().getBlockState(node.getBlockPos().relative(d));
                if(other.getBlock() instanceof RuneBlock && other.getValue(RuneBlock.MARK)==Mark.STORE.ordinal()){
                    for(double k=.32;k<.68;k+=.1)pen.line(k*x,k*z,(k+.065)*x,(k+.065)*z,.028,LILAC,.95);
                    continue;
                }
            }
            for(int j:new int[]{-1,1}){
                double dx=j*z*.06,dz=-j*x*.06;
                pen.line(.3*x+dx,.3*z+dz,.70*x+dx,.70*z+dz,.015,path==INK?GOLD:path,.95);
                pen.line(.46*x+dx,.46*z+dz,.55*x,.55*z,.028,hot?LIGHT:path,1);
            }
            pen.line(.30*x,.30*z,.70*x,.70*z,hot?.055:.035,hot?LIGHT:path,.95);
            if(hot)pen.line(.30*x,.30*z,.70*x,.70*z,.16,GOLD,.3);
        }
        if(role==Mark.FORK||role==Mark.CALL)orbit(node,role==Mark.CALL,new Pen(strokes,pose.last(),1.018f));
    }
    @Override public AABB getRenderBoundingBox(RuneEntity node){return new AABB(node.getBlockPos()).inflate(18);}
}
