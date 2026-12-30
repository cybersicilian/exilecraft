package com.cybersicilian.exile_legends.emporium;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** One colour batch for the deep tiers and the instrument. No lights, block entities or chunks in the distance. */
final class BoulSkyline {
    private static final int[] PAINT={0x315662,0x512d48,0x294564,0x263450,0x3b6069,0x482d42};
    private static final int[] LAND={0x344e68,0x174577,0x20638a,0xcdac68,0x497573,0x155e54,0x539069,0xc49051,0xcee3df,0x998883};
    private static final int GOLD=0xf6b854;
    private static final double TAU=Math.PI*2;
    private final VertexConsumer out;
    private final Matrix4f model;
    private final double time;
    private BoulSkyline(HouseCast r) {
        time=r.time;
        model=r.pose.last().pose();
        out=Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(RenderType.debugQuads());
    }
    static void draw(HouseCast r,CompoundTag map,Vec3 eye,long arrival) {
        var scene=new BoulSkyline(r);
        scene.city();
        scene.instrument(map);
        new DistrictScenes(r).draw(eye,arrival);
    }
    private void v(double x,double y,double z,int colour) {
        out.addVertex(model,(float)x,(float)y,(float)z).setColor(0xff000000|colour);
    }
    private void panel(double x,double y,double z,double w,double h,int colour) {
        v(x,y,z,colour); v(x+w,y,z,colour); v(x+w,y+h,z,colour); v(x,y+h,z,colour);
    }
    private void city() {
        // Panels face inward. Offset the rooflines and window bands independently between storeys.
        for (int i=0;i<96;i++) {
            double a=TAU*i/96, sin=Math.sin(a),cos=Math.cos(a);
            double b=TAU*(i+1)/96;
            int night=0x101b38;
            v(57*sin,-82,57*cos,night); v(57*Math.sin(b),-82,57*Math.cos(b),night);
            v(57*Math.sin(b),83,57*Math.cos(b),night); v(57*sin,83,57*cos,night);
            for (int sign : new int[]{-1,1}) {
                v(0,sign*88,0,night); v(57*sin,sign*82,57*cos,night);
                v(57*Math.sin(b),sign*82,57*Math.cos(b),night); v(0,sign*88,0,night);
            }
            for (int j=-12;j<=12;j++) {
                int n=Math.floorMod((i*1531+j*9851)*71217,9973);
                double y=j*6+(n%17)*.08, radius=45+(n%7);
                double x=sin*radius,z=cos*radius,w=radius*.034;
                double lean=(n%13-6)*.09,h=4+(n%9)*.19;
                int wall=PAINT[n%6], roof=0x141e35;
                v(x-w*cos,y,z+w*sin,wall); v(x+w*cos,y,z-w*sin,wall);
                v(x+(lean+w)*cos,y+h,z-(lean+w)*sin,wall); v(x+(lean-w)*cos,y+h,z-(lean-w)*sin,wall);
                v(x+(lean-w)*cos,y+h,z-(lean-w)*sin,roof); v(x+(lean+w)*cos,y+h,z-(lean+w)*sin,roof);
                v(x+2*lean*cos,y+h+2.2,z-2*lean*sin,roof); v(x+2*lean*cos,y+h+2.2,z-2*lean*sin,roof);
                for (int jx=-1;jx<=1;jx+=2) {
                    double off=lean*.5+jx*.61;
                    double u=x+off*cos-sin*.09,l=z-off*sin-cos*.09;
                    int light=(n+jx)%4==0 ? 0x16213e : Math.abs(j)>6 ? 0x9b6847 : n%2==0 ? 0xffbd66 : 0xffdf91;
                    v(u-.26*cos,y+1.8,l+.26*sin,light); v(u+.26*cos,y+1.8,l-.26*sin,light);
                    v(u+.26*cos,y+3.2,l-.26*sin,light); v(u-.26*cos,y+3.2,l+.26*sin,light);
                }
            }
        }
        for (int i=0;i<5;i++) ring(35+i*1.7,14+i*3,0,.18,i==1 ? GOLD : 0x735339);
        for (int i=0;i<12;i++) {
            double a=i*TAU/12;
            for (int j=0;j<30;j++) {
                double x=-32+j*2.2;
                double y=17+4*(i%3)+x*x*.007;
                beam(x, y, x+2.2, 17+4*(i%3)+(x+2.2)*(x+2.2)*.007, a, .085,0x9c6540);
            }
        }
    }
    private void beam(double x,double y,double ex,double ey,double angle,double w,int col) {
        double a=Math.sin(angle),b=Math.cos(angle);
        v(x*a,y,x*b,col); v(ex*a,ey,ex*b,col); v(ex*a,ey+w,ex*b,col); v(x*a,y+w,x*b,col);
    }
    private void ring(double radius,double y,double tilt,double width,int colour) {
        double c=Math.cos(tilt),s=Math.sin(tilt);
        for (int i=0;i<128;i++) {
            double a=TAU*i/128,b=TAU*(i+1)/128;
            double x=Math.sin(a)*radius,z=Math.cos(a)*radius,nx=Math.sin(b)*radius,nz=Math.cos(b)*radius;
            int col=i%8==0 ? 0xffefa4 : colour;
            v(x,y+z*s,z*c,col); v(nx,y+nz*s,nz*c,col);
            v(nx,y+nz*s+width,nz*c,col); v(x,y+z*s+width,z*c,col);
            v(x,y+z*s,z*c,col); v(nx,y+nz*s,nz*c,col);
            v(nx*(1+width/radius),y+nz*s,nz*c*(1+width/radius),col);
            v(x*(1+width/radius),y+z*s,z*c*(1+width/radius),col);
        }
    }
    private void point(double lat,double lon,double radius,int col) {
        double xz=radius*Math.cos(lat);
        v(Math.sin(lon)*xz,6+radius*Math.sin(lat),Math.cos(lon)*xz,col);
    }
    private void instrument(CompoundTag map) {
        double turns=time*.0018;
        byte[] ground=map.getByteArray("ground");
        long night=map.getLong("night");
        int width=WorldOrrery.WIDTH,height=WorldOrrery.HEIGHT;
        for (int i=0;i<width;i++) {
            double a=turns+TAU*i/width,b=a+TAU/width;
            for (int j=0;j<height;j++) {
                double top=Math.PI*(.5-(double)j/height),bottom=top-Math.PI/height;
                int type=ground.length==width*height ? ground[j*width+i]&255 : 0;
                int col=LAND[type<LAND.length ? type : 0];
                if ((night & (1L<<i))!=0) col=((col&0xfefefe)>>1)+0x050511;
                point(top,a,7.6,col); point(top,b,7.6,col);
                point(bottom,b,7.6,col); point(bottom,a,7.6,col);
            }
        }
        for (int i=0;i<3;i++) {
            double a=turns*(2+i)+2*i,tilt=(i-1)*.61+.13,radius=9+i*1.8;
            ring(radius,6,tilt,.17,GOLD);
            orb(Math.sin(a)*radius,6+Math.cos(a)*radius*Math.sin(tilt),Math.cos(a)*radius*Math.cos(tilt),.43+i*.14,0xffecbd);
        }
        for (var entry:map.getList("ships",Tag.TAG_COMPOUND)) ship((CompoundTag)entry,turns);
        ring(8.2,6,Math.PI*.48,.14,0xc78a41);
        for (String key : new String[]{"towns","storms"}) for (var entry:map.getList(key,Tag.TAG_COMPOUND)) {
            CompoundTag pin=(CompoundTag)entry;
            double lat=Math.toRadians(pin.getDouble("latitude")),lon=turns+Math.toRadians(pin.getDouble("longitude"));
            boolean storm=key.equals("storms");
            double radius=storm?8.2:7.8;
            double x=Math.sin(lon)*radius*Math.cos(lat),y=6+radius*Math.sin(lat),z=Math.cos(lon)*radius*Math.cos(lat);
            orb(x,y,z,storm?.52:.15,storm ? 0xa9adc9 : pin.getBoolean("lit") ? 0xffff9d : GOLD);
            if (pin.getBoolean("war")) {
                panel(x,y,z,.055,1.2,GOLD);
                panel(x,y+.8,z,.72,.4,0xc32542);
            }
        }
    }
private void ship(CompoundTag ship,double turns) {
        double t=OrreryShipping.fraction(ship,time);
        if (t<0) return;
        double east=ship.getDouble("east"),north=ship.getDouble("north");
        double lat=Math.toRadians(ship.getDouble("latitude")+t*north);
        double lon=turns+Math.toRadians(ship.getDouble("longitude")+t*east);
        // A folded ivory sail and contrasting hull, tangent to the rotating globe.
        var up=new Vec3(Math.sin(lon)*Math.cos(lat),Math.sin(lat),Math.cos(lon)*Math.cos(lat));
        var right=new Vec3(Math.cos(lon),0,-Math.sin(lon));
        double bearing=Math.atan2(north,east*Math.cos(lat));
        var bow=right.scale(Math.cos(bearing)).add(up.cross(right).scale(Math.sin(bearing)));
        var beam=up.cross(bow);
        var deck=up.scale(7.84).add(0,6,0);
        var prow=deck.add(bow.scale(.4));
        var stern=deck.subtract(bow.scale(.34));
        var tip=deck.add(up.scale(.59));
        for (int sign:new int[]{-1,1}) {
            var rail=deck.add(beam.scale(.15*sign));
            var keel=deck.subtract(up.scale(.16));
            vertex(stern,0x703625); vertex(rail,GOLD); vertex(prow,GOLD); vertex(keel,0x33152a);
            int cloth=sign>0?0xfff4cb:0x84c4cb;
            vertex(tip,cloth); vertex(rail.add(up.scale(.08)),cloth);
            vertex(deck.add(bow.scale(.34*sign)).add(up.scale(.08)),cloth); vertex(tip,cloth);
        }
    }
    private void vertex(Vec3 p,int colour) {
        v(p.x,p.y,p.z,colour);
    }
    private void orb(double x,double y,double z,double radius,int col) {
        for (int k=0;k<12;k++) {
            double a=TAU*k/12,b=TAU*(k+1)/12;
            for (int sign:new int[]{-1,1}) {
                v(x,y+sign*radius,z,col); v(x+radius*Math.cos(a),y,z+radius*Math.sin(a),col);
                v(x+radius*Math.cos(b),y,z+radius*Math.sin(b),col); v(x,y+sign*radius,z,col);
            }
        }
    }
}
