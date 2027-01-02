package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.ui.client.machine.BodyMesh.Finish;
import com.cybersicilian.exile_core.ui.client.machine.WorkingBook.Metals;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A turned controller space measured in model pixels. Geometry is batched by
 * material. A scene exists only for the current pass and owns no world state. */
final class DriveScene {
    static final Vec3 X=new Vec3(1,0,0),Y=new Vec3(0,1,0),Z=new Vec3(0,0,1);
    static final Metals WOOD=metals("hearth","f_a46e44","j_78442d","t_e3b877","g_66564e");
    static final Metals IRON=metals("foundry","d_232634","p_8d9ba2","j_af6134","c_e6dec6");
    static final Metals ALLOY=metals("star","d_232634","p_8d9ba2","j_af6134","c_e6dec6");

    private static Metals metals(String era,String a,String b,String c,String d) {
        return new Metals(stock(era,a),stock(era,b),stock(era,c),stock(era,d));
    }

    private static ResourceLocation stock(String era,String code) {
        return ResourceLocation.fromNamespaceAndPath("exile_core","textures/formed/"+era+"/stock_"+code+".png");
    }

    final FormedMasterBlockEntity master;
    final BodyMesh mesh;
    final PoseStack poses;
    final MultiBufferSource buffers;
    final int light;
    final Vec3 eye;
    final boolean detail,quiet,inset;

    DriveScene(FormedMasterBlockEntity master,SurfaceMesh batch,Metals metal,PoseStack poses,MultiBufferSource buffers,
               int light,Vec3 eye,boolean detail,boolean inset) {
        this.master=master;
        this.mesh=new BodyMesh(batch,metal,light,detail);
        this.poses=poses;
        this.buffers=buffers;
        this.eye=eye;
        this.light=light;
        this.inset=inset;
        this.detail=detail;
        this.quiet=Minecraft.getInstance().options.screenEffectScale().get()<=.05;
    }

    static double unit(double f) { return clamp(f,0,1); }
    static double ease(double f) { f=unit(f);return f*f*(3-2*f); }
    static double during(double t,double from,double to) { return ease((t-from)/(to-from)); }
    static double stroke(double t,double start,double peak,double away,double end) {
        return during(t,start,peak)*(1-during(t,away,end));
    }
    static Vec3 radial(Vec3 u,Vec3 v,double a) { return u.scale(cos(a)).add(v.scale(sin(a))); }

    /** Half-edge vectors in a right-handed basis. */
    void block(Finish mat,Vec3 c,Vec3 x,Vec3 y,Vec3 z) {
        var a=c.subtract(x).subtract(y);
        var b=c.add(x).subtract(y);
        var d=c.subtract(x).add(y);
        var e=c.add(x).add(y);
        mesh.solid(mat,a.subtract(z),b.subtract(z),e.subtract(z),d.subtract(z),a.add(z),b.add(z),e.add(z),d.add(z));
    }

    /** A short annular segment. Used for a cutout wheel, a collar or a swept
     * indicator. There is never an opaque disc through the aperture. */
    void arc(Finish mat,Vec3 centre,Vec3 u,Vec3 v,double r,double width,double depth,
             double angle,double sweep,int count) {
        if (sweep<=1e-5 || r<=width*.5 || count<1) return;
        var w=u.cross(v).scale(depth*.5);
        var a=radial(u,v,angle);
        double hi=r+width*.5,lo=r-width*.5;
        for (int i=1;i<=count;i++) {
            var b=radial(u,v,angle+i*sweep/count);
            var p=centre.add(a.scale(lo));
            var q=centre.add(a.scale(hi));
            var s=centre.add(b.scale(hi));
            var t=centre.add(b.scale(lo));
            mesh.quad(mat,p.add(w),q.add(w),s.add(w),t.add(w));
            mesh.quad(mat,p.subtract(w),t.subtract(w),s.subtract(w),q.subtract(w));
            mesh.quad(mat,q.subtract(w),s.subtract(w),s.add(w),q.add(w));
            mesh.quad(mat,p.subtract(w),p.add(w),t.add(w),t.subtract(w));
            if (sweep<TAU-.0001) {
                if (i==1) mesh.quad(mat,p.subtract(w),q.subtract(w),q.add(w),p.add(w));
                if (i==count) mesh.quad(mat,t.subtract(w),t.add(w),s.add(w),s.subtract(w));
            }
            a=b;
        }
    }

    void ring(Finish mat,Vec3 c,Vec3 u,Vec3 v,double r,double width,double depth) {
        arc(mat,c,u,v,r,width,depth,0,TAU,detail?20:12);
    }

    /** The pitch circle, hub, spoke pins and rim stay on one shaft. */
    void wheel(Finish mat,Vec3 c,Vec3 u,Vec3 v,double r,double thickness,double angle,int teeth) {
        var axis=u.cross(v);
        int spokes=r>5?6:4;
        double root=r*(teeth>0?.86:.93);
        double hub=r*.24;
        arc(mat,c,u,v,root,r*.14,thickness,0,TAU,detail?max(16,teeth):12);
        var half=axis.scale(thickness*.68);
        mesh.rod(mesh.shaft,c.subtract(half),c.add(half),hub);
        for (int i=0;i<spokes;i++) {
            double a=angle+TAU*i/spokes;
            var dir=radial(u,v,a);
            var side=axis.cross(dir);
            block(mat,c.add(dir.scale(root*.51)),dir.scale(root*.48),side.scale(r*.073),axis.scale(thickness*.39));
            if (detail && r>3.5) {
                var peg=c.add(dir.scale(root));
                mesh.rod(mesh.edge,peg.subtract(half.scale(.84)),peg.add(half.scale(.84)),.155);
            }
        }
        if (detail && teeth>0) for (int i=0;i<teeth;i++) {
            var radial=radial(u,v,angle+TAU*i/teeth);
            block(mesh.edge,c.add(radial.scale(r*.991)),radial.scale(r*.09),
                    axis.cross(radial).scale(r*PI*.40/teeth),axis.scale(thickness*.46));
        }
    }

    /** A distance gauge stays legible in reduced effects mode. */
    void meter(Vec3 zero,Vec3 full,double amount,Finish casing,Finish needle,double width) {
        var delta=full.subtract(zero);
        double length=delta.length();
        if (length<=1e-5) return;
        var axis=delta.scale(1/length);
        var side=(abs(axis.y)>.9?Z:Y).cross(axis).normalize();
        var normal=axis.cross(side);
        block(casing,zero.lerp(full,.5),axis.scale(length*.5),side.scale(width*.33),normal.scale(width*.33));
        if (detail) for (int i=0;i<=4;i++)
            block(mesh.edge,zero.lerp(full,i*.25),axis.scale(.061),side.scale(width*.52),normal.scale(width*.39));
        block(needle,zero.lerp(full,unit(amount)),axis.scale(width*.49),side.scale(width*.62),normal.scale(width*.58));
    }

    void item(ResourceLocation id,Vec3 centre,float diameter,boolean horizontal) {
        if (id==null) return;
        var item=BuiltInRegistries.ITEM.getOptional(id);
        if (item.isPresent()) item(new ItemStack(item.get()),centre,diameter,horizontal);
    }

    void item(ItemStack stack,Vec3 centre,float diameter,boolean horizontal) {
        if (stack.isEmpty() || !(diameter>0)) return;
        poses.pushPose();
        try {
            poses.translate(centre.x,centre.y,centre.z);
            if (horizontal) poses.mulPose(Axis.XP.rotationDegrees(-90));
            poses.scale(diameter,diameter,diameter);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,light,
                    OverlayTexture.NO_OVERLAY,poses,buffers,master.getLevel(),0);
        } finally {
            poses.popPose();
        }
    }
}
