package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorkingBook.*;
import static java.lang.Math.*;

import net.minecraft.world.phys.Vec3;

/**
 * The die is bolted to the underside of the installed ram. A pair of ceramic
 * feedthroughs flank it. The light, arcs and hot work share one powered interval.
 * Heat colour is a visual effect, never a fabricated temperature reading.
 */
final class PressRig {
    private PressRig() {}

    static double thickness(Press p,DrivenPose pose) {
        double gap=p.shoulder()+pose.slide()-p.dieHeight()-p.bed().y-p.pad();
        return clamp(gap,0,.17);
    }

    static void draw(BodyMesh m,Press p,DrivenPose pose,WorkingParts.Load load,double heat,double ticks,
                     double formed,double compressed) {
        var base=p.bed();
        double bottom=p.shoulder()+pose.slide()-p.dieHeight();
        double width=p.dieWidth(),span=width*.448,top=base.y+p.pad();
        boolean heating=heat>0 && load.count()>0;
        double close=.5-.5*cos(pose.turn()*2*PI);
        var platen=new Vec3(base.x,bottom,base.z);
        var iron=m.shaft.dim(.77);
        m.box(m.frame,base.add(0,p.pad()*.31,0),width*1.09,p.pad()*.62,width*1.09);
        m.box(m.shaft,base.add(0,p.pad()*.794,0),width*1.038,p.pad()*.412,width*1.038);
        m.box(m.frame,platen.add(0,p.dieHeight()*.70,0),width,p.dieHeight()*.60,width);
        m.box(m.edge,platen.add(0,p.dieHeight()*.30,0),width*.944,p.dieHeight()*.20,width*.944);
        m.box(iron,platen.add(0,p.dieHeight()*.10,0),width*.91,p.dieHeight()*.20,width*.91);
        var ceramic=m.brace;
        var warm=BodyMesh.light(0xff000000|p.colour());
        // After the dwell the briquette keeps its compressed height when the die retracts.
        double billetHeight=formed>0?min(compressed,thickness(p,pose)):thickness(p,pose);
        var job=new Vec3(base.x,top+billetHeight/2,base.z);
        double finalWidth=p.shoe().width()-2*p.shoe().clearance();
        double spanX=width*.763*(1-formed)+finalWidth*formed;
        double spanZ=width*.66*(1-formed)+finalWidth*formed;
        if (formed>=.5 && !load.charges().isEmpty() && load.output()!=null && billetHeight>.01) {
            int pieces=min(load.outCount(),2);
            for (int i=0;i<pieces;i++)
                m.box(load.output(),job.add(0,0,spanZ*((i+.5)/pieces-.5)),spanX*.966,
                        billetHeight,spanZ*.92/pieces);
        } else if (!load.charges().isEmpty() && billetHeight>.01) {
            int n=load.charges().size();
            double depth=spanZ/n;
            for (int i=0;i<n;i++) {
                var texture=load.charges().get(i);
                if (texture!=null) m.box(texture,job.add(0,0,depth*(i-(n-1)*.5)),
                        spanX,billetHeight,depth);
            }
        } else if (load.input()!=null && billetHeight>.01)
            m.box(load.input(),job,spanX,billetHeight,spanZ);
        if (heating) {
            double amount=heat*p.heat()*(.58+.37*close+.045*sin(1.2*ticks));
            var gleam=warm.tint(((int)(amount*212)<<24)|p.colour());
            m.box(gleam,job,spanX*1.015,billetHeight,spanZ*1.023);
            m.box(warm.dim(.66+.4*amount),job.add(0,-.29*billetHeight,0),spanX*1.03,.013,spanZ*1.03);
            // The bottom lip catches more light near contact. On the return
            // stroke, reflected intensity falls off with the opening gap.
            double opening=max(0,bottom-top-billetHeight);
            int bounce=(int)(amount*146/(1+opening*opening*27));
            if (bounce>1) {
                var face=warm.tint(bounce<<24|p.colour());
                m.box(face,platen.add(0,p.dieHeight()*.094,0),width*.914,p.dieHeight()*.194,width*.914);
                m.box(face,base.add(0,p.pad()*.794,0),width*1.041,p.pad()*.414,width*1.041);
            }
            if (m.detail) {
                // Edge glow uses ordinary entity translucency so it survives without a shader pack.
                for (int i=1;i<=3;i++) {
                    var glow=warm.tint(((int)(amount*41/(i+.3))<<24)|p.colour());
                    m.box(glow,job,spanX*(1.034+i*.076),billetHeight,spanZ*(1.043+i*.094));
                }
            }
        }
        for (int side=-1;side<=1;side+=2) {
            var post=base.add(side*p.spacing(),0,0);
            double high=p.crown(),low=p.tips();
            m.post(m.frame,post,low+.07,high,.115);
            m.post(iron,post,high-.12,high+.047,.174);
            m.post(m.edge,post,low+.10,low+.171,.146);
            m.taper(m.shaft,new Vec3(post.x,low,post.z),new Vec3(post.x,low+.10,post.z),.060,.111);
            int n=m.detail?5:2;
            for (int j=0;j<n;j++) {
                double y=low+.2+(high-low-.41)*(j+.5)/n;
                m.post(ceramic,post,y-.034,y+.034,.155);
            }
            if (m.detail) {
                // Bolts on the front and back shoulders stay on the moving flange.
                for (int z=-1;z<=1;z+=2) {
                    var fastener=platen.add(side*span,0,z*span);
                    m.post(m.shaft,fastener,bottom+p.dieHeight()-.002,bottom+p.dieHeight()+.03,.035);
                    m.post(m.edge,fastener,bottom+p.dieHeight()+.03,bottom+p.dieHeight()+.052,.024);
                }
            }
            if (!heating) continue;
            m.post(warm,post,low-.012,low+.026,.067);
            if (m.detail && p.heat()>0) {
                // Keep the discharge outside the travel all the way down to the anvil.
                var tip=new Vec3(post.x,low,post.z);
                var knee=new Vec3(base.x+side*width*.59,top+billetHeight*.79,base.z);
                var contact=job.add(side*spanX*.5,.019,0);
                arc(m,tip,knee,ticks*1.34+side,side,p.heat()*heat);
                arc(m,knee,contact,ticks*1.72-side,side,p.heat()*heat);
            }
        }
    }

    /** A noisy, tapered plasma ribbon. The electrode tip and the strike point
     * remain attached. Bright cores and a soft corona share identical vertices. */
    private static void arc(BodyMesh m,Vec3 a,Vec3 b,double ticks,int side,double heat) {
        int n=a.y-b.y>.09?10:5;
        double strength=heat*(.85+.15*cos(ticks*1.72));
        double width=.0045+.0039*strength;
        var prev=a;
        for(int i=1;i<=n;i++) {
            double t=(double)i/n, w=sin(PI*t)*(n==10?.073:.026);
            var pin=i==n?b:a.lerp(b,t).add(
                    w*side*(.57*sin(ticks*1.35+i*8.42)+.21*cos(11*i-ticks)),
                    w*.24*cos(ticks+i*3.9),w*.76*sin(ticks-i*4.81));
            m.flare(prev,pin,width,0xfffaffff,0x993fafff);
            if(i==4 && n==10) {
                var bough=pin.add(.079*side*cos(ticks*.61),-.063,-.036);
                m.flare(pin,bough,width*.55,0xd2affaff,0x6a406de8);
                m.flare(bough,bough.add(.028*side,-.059,.027),width*.29,0xa9dcffff,0x68409aff);
            }
            prev=pin;
        }
    }
}
