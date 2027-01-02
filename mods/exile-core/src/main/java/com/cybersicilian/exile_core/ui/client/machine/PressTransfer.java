package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/** Top of the travelling anvil insert. Stock sits on this surface through
 * compression, lift and transfer. The north sight is a buffer, never a port. */
public final class PressTransfer {
    record Guide(double width,double depth,double clearance,double lift,double height) {
        static Guide read(JsonObject press) {
            var o=press.has("shoe")?object(press,"shoe"):new JsonObject();
            fields(o,"width","depth","clearance","lift","height");
            var result=new Guide(number(o,"width",1,12,5.25)/16,number(o,"depth",.1,2,.48)/16,
                    number(o,"clearance",.01,1,.2)/16,number(o,"lift",1,20,5)/16,
                    number(o,"height",.3,8,3.2)/16);
            check(result.depth<result.width*.3 && result.clearance<result.width*.2,
                    "Transfer shoe is too narrow for its rails");
            return result;
        }
    }

    private final WorkingBook.Metals metal;
    private final Guide guide;
    private final Vec3 origin;
    private final Vec3 raised;
    private static final SurfaceMesh parts=new SurfaceMesh();

    PressTransfer(WorkingBook.Metals metal,WorkingBook.Press press) {
        this.metal=metal;
        guide=press.shoe();
        origin=press.bed().add(0,press.pad(),0);
        raised=new Vec3(origin.x,guide.lift(),origin.z);
    }

    public double width() { return guide.width-2*guide.clearance; }
    public double span() { return guide.width; }
    public double envelope() { return guide.height+guide.depth; }
    public double height() { return guide.height; }
    public Vec3 raised() { return raised; }

    /** Lift is vertical under the retracted die. A slanted lift here would
     * drag the shoe through the fixed lip of the anvil. */
    public Vec3 at(double travel,Vec3 release,Vec3 dock) {
        double a=origin.distanceTo(raised),b=raised.distanceTo(release),c=release.distanceTo(dock);
        double d=clamp(travel,0,1)*(a+b+c);
        if (d<a) return origin.lerp(raised,d/a);
        if (d<a+b) return raised.lerp(release,(d-a)/b);
        return c<1e-6?dock:release.lerp(dock,clamp((d-a-b)/c,0,1));
    }

    /** Keep the moving bed grounded. The punch raises its insert first. The
     * swing arm stays below the plate and above the sill. The bogie extends
     * down to the floor outside the anvil before the arm folds back. Nothing
     * remains under the ram on the next stroke, even with a full table. */
    private void undercarriage(BodyMesh m,Vec3 top,double w,double d) {
        double px=1./16, low=top.y-guide.depth;
        if (low<=origin.y) return; // Still seated in the lower punch.
        double reach=max(abs(top.x-origin.x),abs(top.z-origin.z))/px;
        double down=clamp((reach-10.8)/.8,0,1);
        double back=clamp((reach-11.6)/1.9,0,1);
        if (down>0) {
            double foot=low*(1-down);
            double span=min(w,d);
            m.post(m.shaft,top,foot,low,span*.127);
            m.post(m.frame,top,foot,foot+(low-foot)*.60,span*.177);
            double h=min(.55*px,low-foot);
            m.box(m.edge,new Vec3(top.x,foot+h*.5,top.z),w*.62,h,d*.58);
            m.box(m.frame,new Vec3(top.x,low-h*.5,top.z),w*.74,h,d*.70);
        }
        if (back>=1) return;
        double pivot=min(low,raised.y-guide.depth-.32*px);
        double head=origin.y+(pivot-origin.y)*(1-max(0,2*back-1));
        m.post(m.frame,origin,origin.y,head,1.18*px);
        m.post(m.shaft,origin,head,head+min(low-pivot,.32*px)*(1-back),.86*px);
        if (reach<=.001) return;
        var root=new Vec3(origin.x,head,origin.z);
        var end=root.lerp(new Vec3(top.x,head,top.z),1-back);
        m.rod(m.shaft,root,end,.22*px);
        m.rod(m.frame,root,root.lerp(end,.49),.29*px);
        m.post(m.edge,end,head,head+(low-pivot)*(1-back),.46*px);
    }

    /** One carrier for one physical dispatch, independent of stack count.
     * Highlights belong to the flange and never fake a heated product. */
    public void draw(Vec3 top,double w,double d,double heat,PoseStack pose,MultiBufferSource buffers,int light) {
        var m=new BodyMesh(parts,metal,light,true);
        try {
            undercarriage(m,top,w,d);
            double h=guide.depth;
            var plate=top.add(0,-h*.5,0);
            m.box(m.frame,plate.add(0,-.1*h,0),w*.999,h*.8,d*.999);
            m.box(m.shaft,plate.add(0,.4*h,0),w*.966,h*.2,d*.966);
            for (int sign:new int[]{-1,1}) {
                m.box(m.edge,plate.add(sign*w*.481,-h*.08,0),w*.036,h*.63,d*.77);
                m.box(m.edge.dim(.67),plate.add(0,-h*.12,sign*d*.485),w*.71,h*.55,d*.028);
                m.box(m.frame,plate.add(sign*w*.27,.484*h,0),w*.017,h*.014,d*.82);
            }
            if (heat>0) {
                int alpha=(int)(124*min(1,heat));
                m.box(BodyMesh.light(alpha<<24|0xff973d),plate,w*.9998,h*.83,d*.9998);
            }
            parts.emit(pose.last(),buffers);
        } finally {
            parts.reset();
        }
    }
}
