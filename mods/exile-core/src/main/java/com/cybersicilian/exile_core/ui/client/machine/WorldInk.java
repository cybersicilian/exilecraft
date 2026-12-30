package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.DETAIL;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.SIZE;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

/** Move the actual dies in plate space. A moving handle carries its side walls and shadow with it.
 * Projection, materials and depth do not affect the underlying instrument or its travel. */
class WorldInk extends InstrumentCanvas {
    private final PoseStack pose;
    private final MultiBufferSource buffers;
    final SurfaceMesh mesh;
    final Dusk.Material stock;
    final SurfaceBook.Finish finish;
    final int light, print;
    final boolean close;
    final double eyeX, eyeY;
    private final ArrayDeque<Matrix3x2f> transforms = new ArrayDeque<>();
    private final ArrayDeque<Matrix3x2f> spare = new ArrayDeque<>();
    private final Matrix3x2f m = new Matrix3x2f();
    private double left, top, right, bottom;
    private boolean clipped;
    private double z, phase;
    private boolean hot;

    WorldInk(Font font, PoseStack pose, MultiBufferSource buffers, SurfaceMesh mesh, SurfaceBook.Finish finish,
             Dusk.Material stock, int light, boolean close, double eyeX, double eyeY) {
        super(font);
        this.pose=pose;
        this.buffers=buffers;
        this.mesh=mesh;
        this.finish=finish;
        this.stock=stock;
        this.light=light;
        this.close=close;
        this.eyeX=eyeX;
        this.eyeY=eyeY;
        this.print=LightTexture.pack(max(12,LightTexture.block(light)),LightTexture.sky(light));
    }

    void plane(double depth) { z=depth; }
    double depth() { return z; }
    void heat(boolean enabled,double phase) { hot=enabled;this.phase=phase; }
    boolean balanced() { return transforms.isEmpty() && !clipped; }
    private void save() {
        var copy=spare.poll();
        transforms.push((copy==null?new Matrix3x2f():copy).set(m));
    }
    @Override void push(double x,double y,double sx,double sy) {
        save();
        m.translate((float)x,(float)y).scale((float)sx,(float)sy);
    }
    @Override void pivot(double x,double y,double degrees) {
        save();
        m.rotateAbout((float)toRadians(degrees),(float)x,(float)y);
    }
    @Override void pop() {
        var t=transforms.pop();
        m.set(t);
        spare.push(t);
    }
    @Override void clip(Area box) {
        left=m.m20+m.m00*box.x();top=m.m21+m.m11*box.y();
        right=m.m20+m.m00*box.end();bottom=m.m21+m.m11*box.bottom();
        clipped=true;
    }
    @Override void unclip() { clipped=false; }
    @Override void managed(Runnable strokes) { strokes.run(); }

    static int alpha(double f,int rgb) {
        return ((int)round(255*clamp(f,0,1))<<24)|(rgb&0xffffff);
    }
    static int shade(int rgb,double brightness) {
        int r=(int)clamp((rgb>>16&255)*brightness,0,255);
        int g=(int)clamp((rgb>>8&255)*brightness,0,255);
        int b=(int)clamp((rgb&255)*brightness,0,255);
        return 0xff000000|r<<16|g<<8|b;
    }
    private double next() {
        // Less than a tenth of a millimetre between printed strokes.
        return z+=close?.062:.33;
    }

    void slab(double x,double y,double w,double h,double back,double front,int side,int colour) {
        if (w<=0 || h<=0) return;
        if (front>back) {
            mesh.wall(m,x,y,x+w,y,back,front,0,-1,shade(side,1.22),light);
            mesh.wall(m,x,y+h,x+w,y+h,back,front,0,1,shade(side,.58),light);
            mesh.wall(m,x,y,x,y+h,back,front,-1,0,shade(side,.96),light);
            mesh.wall(m,x+w,y,x+w,y+h,back,front,1,0,shade(side,.73),light);
        }
        solid(x,y,w,h,front,colour|0xff000000,light);
    }

    void solid(double x,double y,double w,double h,double at,int argb,int lit) {
        mesh.front(m,SurfaceMesh.WHITE,x,y,w,h,at,0,0,1,1,argb,lit,false);
    }
    @Override void tile(double x,double y,double width,double height,int argb) {
        solid(x,y,width,height,next(),argb,print);
    }

    private double altitude(double height) {
        return 3+max(0,height)*hypot(m.m10,m.m11)*finish.relief();
    }

    @Override void elevation(double height) { z=altitude(height); }

    @Override void mounted(RackSprite die,double x,double y,double w,double h,double start,double end) {
        cut(die,fittings(),x,y,w,h,(double)die.u/SIZE,(double)die.v/RackSprite.HEIGHT,
                die.width*DETAIL/(double)SIZE,die.height*DETAIL/(double)RackSprite.HEIGHT,
                -1,false,false,altitude(start),altitude(end));
    }

    private void cut(Enum<?> die,ResourceLocation atlas,double x,double y,double w,double h,
                     double u,double v,double du,double dv,int colour,boolean luminous,boolean transparent) {
        cut(die,atlas,x,y,w,h,u,v,du,dv,colour,luminous,transparent,0,0);
    }
    private void cut(Enum<?> die,ResourceLocation atlas,double x,double y,double w,double h,
                     double u,double v,double du,double dv,int colour,boolean luminous,boolean transparent,
                     double topDepth,double bottomDepth) {
        if (w<=0 || h<=0 || colour>>>24==0) return;
        boolean trimmed=false;
        if (clipped && m.m01==0 && m.m10==0 && m.m00>0 && m.m11>0) {
            double a=max(0,(left-m.m20)/m.m00-x), b=max(0,(top-m.m21)/m.m11-y);
            double c=min(w,(right-m.m20)/m.m00-x),d=min(h,(bottom-m.m21)/m.m11-y);
            if (c<=a||d<=b) return;
            if (a>.01 || c<w-.01 || b>.01 || d<h-.01) {
                trimmed=true;
                u+=du*a/w;v+=dv*b/h;du*=(c-a)/w;dv*=(d-b)/h;
                x+=a;y+=b;w=c-a;h=d-b;
            }
        }
        var profile=die==null || !close || trimmed ? null : ReliefProfile.of(die);
        var rise=profile==null?0:profile.height()*finish.relief();
        double base=next();
        boolean attached=topDepth>0;
        double cap=attached?topDepth:rise>0?max(base+1,4+rise):base;
        double end=attached?bottomDepth:cap;
        if (rise>0) {
            // An offset silhouette makes the moving part readable even with shader packs disabled.
            double lift=attached?.5*(cap+end)-3:rise;
            double on=attached?max(2.6,min(cap,end)-rise-.05):max(.28,base-.012);
            mesh.front(m,atlas,x+lift*.054,y+lift*.106,w,h,on,u,v,du,dv,0x760e0805,light,true);
            double glint=finish.polish();
            for(var edge:profile.edges()) {
                double l=.69-.17*edge.ny()-.06*edge.nx()
                        +glint*max(0,eyeX*edge.nx()+eyeY*edge.ny())*.8;
                int tone=shade(stock.face(),l);
                double a=cap+(end-cap)*edge.y(),b=cap+(end-cap)*edge.v();
                // Low fixtures sit flush. A moving blade or cap only exposes its own thickness.
                double wall=attached && topDepth==bottomDepth && cap<=altitude(5)?cap-.28:rise;
                mesh.wall(m,x+edge.x()*w,y+edge.y()*h,x+edge.u()*w,y+edge.v()*h,
                        max(.15,a-wall),a,max(.15,b-wall),b,edge.nx(),edge.ny(),tone,light);
            }
        }
        z=max(cap,end);
        int strength=luminous?LightTexture.FULL_BRIGHT:print;
        if (die==InstrumentSprite.FIRE && hot && close && finish.heat()>0) {
            // Refract only the firebox behind its pane. Never warp a reading, the world or a player's HUD.
            int bands=12;
            for(int i=0;i<bands;i++) {
                double ripple=finish.heat()*sin(2*PI*phase+i*.76)*(1-i/(double)bands);
                mesh.front(m,atlas,x+1.26*ripple,y+h*i/bands,w,h/bands+.02,cap+.65*ripple,
                        u,v+dv*i/bands,du,dv/bands,colour,strength,true);
            }
        } else {
            if (attached && finish.polish()>0) {
                double direction=(cap-end)/max(1,h);
                double highlight=pow(max(0,1-abs(.3-eyeX-.46*eyeY+direction*.18)),5);
                double tone=1+finish.polish()*(.22*highlight-.08*min(1,abs(direction)));
                colour=shade(colour,tone);
            }
            mesh.tilted(m,atlas,x,y,w,h,cap,end,u,v,du,dv,colour,strength,transparent);
        }
    }

    @Override void die(InstrumentSprite die,double x,double y,double w,double h) {
        shade(die,x,y,w,h,0xffffff,1);
    }
    @Override void die(RackSprite die,double x,double y,double w,double h) {
        tint(die,x,y,w,h,0xffffff,1);
    }
    @Override void shade(InstrumentSprite die,double x,double y,double w,double h,int rgb,double amount) {
        boolean shine=switch(die) {
            case HALO, FIRE, ARC, SPARK, READY, FAULT, HEAT, SIGNAL -> true;
            default -> false;
        };
        cut(die,CabinetInk.SHEET,x,y,w,h,(double)die.u/SIZE,(double)die.v/SIZE,
                die.width*DETAIL/(double)SIZE,die.height*DETAIL/(double)SIZE,alpha(amount,rgb),shine,
                die==InstrumentSprite.HALO || die==InstrumentSprite.GLASS);
    }
    @Override void tint(RackSprite die,double x,double y,double w,double h,int colour,double amount) {
        boolean lit=switch(die) {
            case HOT, GEM, AMBER_CELL, BULB, SPRITE -> true;
            default -> false;
        };
        cut(die,fittings(),x,y,w,h,(double)die.u/SIZE,(double)die.v/RackSprite.HEIGHT,
                die.width*DETAIL/(double)SIZE,die.height*DETAIL/(double)RackSprite.HEIGHT,
                alpha(amount,colour),lit,die==RackSprite.VITRINE);
    }
    @Override void layer(InstrumentBook.Layer part,double x,double y,double w,double h) {
        if (part.sprite()!=null) die(part.sprite(),x,y,w,h);
        else cut(null,ResourceLocation.parse(part.art()),x,y,w,h,0,0,1,1,-1,
                part.motion()==InstrumentBook.Motion.HEAT || part.motion()==InstrumentBook.Motion.PULSE,true);
    }

    @Override void recess(Area box) {
        double x=box.x(),y=box.y(),w=box.w(),h=box.h();
        // Rails sit above the pressed face. Leave the centre free for the instrument to move.
        slab(x,y,w,2,-2,5,stock.rim(),stock.face());
        slab(x,y+h-2,w,2,-2,5,stock.rim(),stock.rim());
        slab(x,y+2,2,h-4,-2,5,stock.rim(),stock.face());
        slab(x+w-2,y+2,2,h-4,-2,5,stock.rim(),stock.rim());
        z=1.45;
    }

    @Override void glass(Area box,InstrumentRack.Face face) {
        if (!close) return;
        switch(face) {
            case HEAT, TANK, FLOW, CHARGE, SPEED, PRESSURE, CYCLE, BALANCE, POWER_RESERVE ->
                    pane(box.x()+7,box.y()+15,box.w()-14,box.h()-30,max(11,z+1));
            default -> {}
        }
    }

    /** Thin blue glass with a grazing-angle reflection and a moving highlight above the pointer. */
    void pane(double x,double y,double w,double h,double depth) {
        double gloss=finish.glass();
        if (gloss==0 || w<4 || h<4) return;
        double f=gloss*(.1+.64*pow(min(1,hypot(eyeX,eyeY)),3));
        solid(x,y,w,h,depth,alpha(.20*f,0x90dbed),print);
        solid(x,y,w,.97,depth+.1,alpha(f+.24,0xe8ffff),LightTexture.FULL_BRIGHT);
        double cx=x+w*(.44-.36*eyeX),drift=h*(.16+eyeY*.19);
        for(int i=0;i<2;i++) {
            double a=cx+(w*.13)*i,b=w*(i==0?.085:.024);
            var out=mesh.batch(SurfaceMesh.WHITE,alpha(gloss*(i==0?.082:.165)+f*.16,0xe7f8ff),true,LightTexture.FULL_BRIGHT);
            double start=clamp(a,x+1,x+w-b-1),end=clamp(a-drift,x+1,x+w-b-1);
            out.point(m,start,y+1,depth+.2,0,0,0,0,1);
            out.point(m,end,y+h-1,depth+.2,0,1,0,0,1);
            out.point(m,end+b,y+h-1,depth+.2,1,1,0,0,1);
            out.point(m,start+b,y+1,depth+.2,1,0,0,0,1);
        }
    }

    private Matrix4f transform(double x,double y,double at,double scale) {
        return new Matrix4f(pose.last().pose())
                .mul(new Matrix4f().m00(m.m00).m01(m.m01).m10(m.m10).m11(m.m11).m30(m.m20).m31(m.m21))
                .translate((float)x,(float)y,(float)at).scale((float)scale,(float)scale,1);
    }
    @Override void lettering(Component value,double cx,double cy,double width,double height,int rgb,boolean shadow) {
        if (!close && height<10 || width<=0 || height<=0) return;
        double y=m.m21+m.m01*cx+m.m11*cy;
        if (clipped && (y<top || y>=bottom)) return;
        double fit=min(height/8,width/max(1,font.width(value)));
        if (fit<.55 && width>15) {
            value=MachineRows.fit(font,value,(int)(width/.55));
            fit=min(height/8,width/max(1,font.width(value)));
        }
        var matrix=transform(cx,cy,next()+.22,fit);
        font.drawInBatch(value.getVisualOrderText(),-font.width(value)/2f,-3.8f,rgb|0xff000000,false,matrix,buffers,
                Font.DisplayMode.NORMAL,0,print);
        z+=.24;
    }
    @Override void item(ItemStack stack,double cx,double cy,double size,boolean count,boolean ghost) {
        if (stack.isEmpty() || !close) return;
        var mc=Minecraft.getInstance();
        pose.pushPose();
        pose.mulPose(transformLocal(cx,cy,next()+3));
        pose.scale((float)size,(float)-size,2);
        mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.GUI,print,OverlayTexture.NO_OVERLAY,
                pose,buffers,mc.level,0);
        pose.popPose();
        z+=4;
    }
    private Matrix4f transformLocal(double x,double y,double at) {
        return new Matrix4f().m00(m.m00).m01(m.m01).m10(m.m10).m11(m.m11).m30(m.m20).m31(m.m21)
                .translate((float)x,(float)y,(float)at);
    }
}
