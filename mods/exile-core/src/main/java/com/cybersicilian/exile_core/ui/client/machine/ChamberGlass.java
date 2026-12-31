package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Individual panes, centred in pattern coordinates. The clear coat follows the
 * eye, not a animation clock. A frame never draws through an unglazed corner. */
record ChamberGlass(Vec3 center,Direction normal,double width,double height,int tint,double opacity,
                    double gloss,double warmth) {
    private static final double LAMINATE=.003;
    private static final Vec3 UP=new Vec3(0,1,0);

    static List<ChamberGlass> parse(JsonObject doc) {
        if (!doc.has("glass")) return List.of();
        List<ChamberGlass> result=new ArrayList<>();
        var panes=array(doc,"glass");
        check(panes.size()<=32,"Too many window panes");
        for (var entry:panes) {
            var p=entry.getAsJsonObject();
            fields(p,"center","normal","width","height","tint","opacity","gloss","warmth");
            var face=Direction.byName(string(p,"normal"));
            check(face!=null && face.getAxis().isHorizontal(),"Upright glazing requires a horizontal normal");
            String c=text(p,"tint","b0e0fa");
            check(c.matches("[a-fA-F0-9]{6}"),"Expected a window RGB colour");
            var window=new ChamberGlass(WorkingBook.point(p,"center",16),face,
                    number(p,"width",.06,8),number(p,"height",.06,8),Integer.parseInt(c,16),
                    number(p,"opacity",0,.45,.07),number(p,"gloss",0,1,.7),number(p,"warmth",0,1,.52));
            check(result.stream().noneMatch(window::overlaps),"Overlapping window panes");
            result.add(window);
        }
        return List.copyOf(result);
    }

    private boolean overlaps(ChamberGlass other) {
        if (normal.getAxis()!=other.normal.getAxis()) return false;
        var delta=other.center.subtract(center);
        return abs(delta.dot(forward()))<2*LAMINATE && 2*abs(delta.dot(right()))<width+other.width-1e-7
                && 2*abs(delta.y)<height+other.height-1e-7;
    }

    private Vec3 forward() { return new Vec3(normal.getStepX(),0,normal.getStepZ()); }
    private Vec3 right() { return new Vec3(normal.getStepZ(),0,-normal.getStepX()); }

    Vec3 at(double x,double y,double z) {
        double a=(x-.5)*width;
        return center.add(a*normal.getStepZ()+z*normal.getStepX(),(y-.5)*height,
                -a*normal.getStepX()+z*normal.getStepZ());
    }

    private void stroke(BodyMesh mesh,int colour,double alpha,double x,double y,double w,double h,double z) {
        if(alpha<1./255) return;
        double u=clamp(x,0,1),v=clamp(y,0,1),r=clamp(x+w,0,1),t=clamp(y+h,0,1);
        if(u>=r || v>=t) return;
        mesh.quad(BodyMesh.light(WorldInk.alpha(alpha,colour)),at(u,v,z),at(r,v,z),at(r,t,z),at(u,t,z));
    }

    void draw(BodyMesh mesh,Vec3 eye,double heat) {
        var ray=eye.subtract(center).normalize();
        double across=ray.dot(right()),front=ray.dot(forward());
        if(front<=0) return;
        double grazing=1-front;
        double bright=gloss*(.34+.64*grazing*grazing);
        stroke(mesh,tint,opacity*(1+grazing),0,0,1,1,0);
        if (heat>0) {
            double shine=heat*warmth;
            for(int i=0;i<4;i++)
                stroke(mesh,0xff7021,shine*(.045+.032*i),0,0,1,.46-i*.13,.00032*(i+1));
        }
        if(!mesh.detail || bright<=0) return;
        stroke(mesh,0xe1f9ff,bright,.014,.012,.008,.976,.0017);
        stroke(mesh,0x9eb7c9,bright*.7,.012,.989,.97,.008,.0017);
        stroke(mesh,0x081828,bright,.971,0,.029,1,.0017);
        double x=.51+.44*across,y=.76+.21*ray.dot(UP);
        for(int i=0;i<5;i++) {
            double dx=i*.029,dy=i*.029*width/height;
            stroke(mesh,0xefffff,bright*(i==0||i==4?.41:1.14),x+dx,y+dy,.030,.031*width/height,.0023);
            stroke(mesh,tint,bright*.39,x+dx-.052,y+dy,.018,.031*width/height,LAMINATE);
        }
    }
}
