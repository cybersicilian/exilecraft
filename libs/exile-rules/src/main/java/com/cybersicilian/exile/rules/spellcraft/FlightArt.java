package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.FlightPath.*;
import static java.lang.Math.*;

/** Common strokes for the two views. Trails live in space, the small face of a missile faces the viewer. */
public final class FlightArt {
    private FlightArt() {}
    public static final int FADE=9;
    public interface Pen {
        V3 right();
        V3 up();
        void line(V3 from,V3 to,double width,int argb);
        default V3 shift(V3 p,double x,double y) { return p.add(right().scale(x)).add(up().scale(y)); }
        default void dot(V3 p,double size,int argb) { line(p,p,size,argb); }
    }

    private static int tint(int rgb,double a) { return rgb&0xffffff | (int)clamp(255*a,0,255)<<24; }

    /** Age is the tick of this stroke. Elapsed is its current, possibly fractional, age in ticks. */
    public static void draw(Pen pen,Flight f,Trace tr,int age,double elapsed) {
        if (elapsed<0 || elapsed>=FADE) return;
        double time=age+elapsed+tr.lane()*3.71;
        var look=f.look();
        int rgb=look.color(f.form().color,0,time);
        int lit=look.color(f.form().color,1,time);
        var from=tr.from();
        var end=tr.to();
        boolean beam=tr.mark()==Mark.BEAM;
        if (tr.mark()==Mark.STRIKE || tr.mark()==Mark.BURST) {
            if (end.sub(from).length()>.4 && elapsed<3) pen.line(from,end,.043,tint(lit,1-elapsed/3));
            burst(pen,look,end,time,elapsed,rgb,lit,tr.mark()==Mark.BURST ? 1.65 : 1);
            return;
        }
        if (tr.mark()==Mark.TURN) {
            if (elapsed<4) new Face(pen,end,.15+elapsed*.055,time*.22).circle(4,1,1,.038,tint(lit,1-elapsed/4));
            return;
        }
        if (beam && elapsed>1.12) return;
        var at=beam ? end : from.lerp(end,min(1,elapsed+.12));
        double life=1-elapsed/FADE;
        double size=switch (f.form()) {
            case NEEDLE -> .09;
            case SWARM -> .135;
            case MORTAR, VORTEX, DISC, MINE -> .30;
            case ORB -> .39+.046*sin(time*.66);
            default -> .22;
        };
        double angle=0;
        switch (look.motion()) {
            case SPIN -> angle=time*.35;
            case PULSE -> size*=1+.27*sin(time*.65);
            case FLICKER -> size*=.89+.25*cos(time*2.4);
            case SHIMMER -> lit=sin(time*1.42)>0 ? 0xfffff6 : lit;
            case DISTORT -> angle=.42*sin(time*.87);
            default -> {}
        }
        int trail=look.color(f.form().color,1-life,time);
        if (tr.mark()==Mark.BEAT) {
            if (elapsed<5) new Face(pen,end,.23+.13*elapsed,time*.12).circle(10,1,.65,.031,tint(rgb,1-elapsed/5));
        } else {
            if (beam) {
                pen.line(from,at,.21,tint(rgb,.4)); pen.line(from,at,.07,tint(lit,1));
                pen.line(from,at,.026,0xffffffff);
            } else trail(pen,f,from,at,age+tr.lane(),elapsed,life,trail,lit);
        }
        if (elapsed>=1.25) return;
        var face=new Face(pen,at,size,angle);
        pen.dot(at,size*2.8,tint(rgb,.13));
        pen.dot(at,size*1.74,tint(rgb,.28));
        int main=tint(rgb,1), light=tint(lit,1);
        switch (f.form()) {
            case NEEDLE -> { pen.line(from,at,.065,main); pen.line(from,at,.024,0xffffffff); }
            case COMET -> {
                pen.line(from,at,.21,tint(0xff6124,.92));
                face.circle(9,.95,.95,.078,0xffff852a);
                pen.dot(at,.21,0xffffeda2);
            }
            case DISC -> {
                var disc=new Face(pen,at,size,time*.35);
                disc.arc(10,1.26,.62,-2.5,2.5,.081,main);
                disc.arc(10,.93,.42,-2.2,2.2,.044,light);
            }
            case SWARM -> {
                double wing=.9+.46*sin(time*1.4);
                face.stroke(0,0,-wing,.85,.062,light);
                face.stroke(0,0,wing,.85,.062,light);
            }
            case ORB -> {
                face.circle(14,1,1,.080,main);
                face.arc(10,1.12,.52,time*.2,time*.2+4.7,.044,light);
            }
            case LANCE -> face.star(4,1.4,.3,.05,light);
            case SERPENT -> { face.stroke(-.92,.65,0,0,.092,main); face.stroke(.92,.65,0,0,.092,main); }
            case MORTAR -> { face.circle(8,1,1,.10,main); face.stroke(.36,.82,.88,1.4,.08,light); }
            case WISP -> face.flame(time,main,light);
            case VORTEX -> {
                for (int i=0;i<3;i++) {
                    double a=2*PI*i/3+time*.32;
                    face.arc(6,1.31,1.31,a,a+1.5,.058,main);
                    face.stroke(.36*cos(a),.36*sin(a),1.31*cos(a+1.5),1.31*sin(a+1.5),.047,light);
                }
            }
            case SHARD -> face.circle(4,.7,1.3,.077,main);
            case MINE -> { face.circle(12,1.3,1.3,.042,light); face.star(5,1.22,.5,.047,main); }
            default -> face.circle(8,.78,.78,.048,main);
        }
        switch (look.core()) {
            case NATURAL -> pen.dot(at,size*.71,0xfffff9d5);
            case CRYSTAL -> { face.circle(4,.61,1.05,.057,light); face.stroke(0,-1,0,1,.045,0xffffffff); }
            case FLAME -> face.flame(time,main,light);
            case SKULL -> {
                pen.dot(at,size*1.31,light);
                face.stroke(-.3,-.68,.3,-.68,size*.32,light);
                face.stroke(-.34,.1,-.18,.1,size*.32,0xff2c153c);
                face.stroke(.18,.1,.34,.1,size*.32,0xff2c153c);
            }
            case STAR -> face.star(5,.94,.44,.06,light);
            case EYE -> { face.circle(10,.9,.42,.048,light); face.stroke(0,-.3,0,.3,.072,light); }
            case RUNE -> { face.stroke(0,-1,0,1,.056,light); face.stroke(0,.9,.64,.24,.05,light);
                face.stroke(.64,.24,0,-.27,.05,light); face.stroke(0,0,-.64,.5,.05,light); }
            case FEATHER -> {
                face.stroke(-.76,-.78,.94,.92,.047,light);
                for (int j=-1;j<=1;j++) {
                    double u=j*.32;
                    face.stroke(u,u,u-.08,u+.72,.047,main);
                    face.stroke(u,u,u+.72,u+.08,.047,light);
                }
            }
        }
    }

    private static void trail(Pen p,Flight f,V3 a,V3 b,double seed,double dt,double life,int rgb,int lit) {
        var style=f.look().trail();
        if (style==FlightLook.Trail.NATURAL && f.form()==Flight.Form.SERPENT) style=FlightLook.Trail.RIBBON;
        int c=tint(rgb,life*.91), light=tint(lit,life);
        double wave=sin(seed*2.18), height=cos(seed*3.14+.3);
        if (style==FlightLook.Trail.LIGHTNING) {
            var kink=p.shift(a.lerp(b,.46),wave*.14,height*.19);
            p.line(a,kink,.09,c); p.line(kink,b,.09,c);
            p.line(a,kink,.029,light); p.line(kink,b,.029,light);
            p.line(kink,p.shift(kink,.18*height,.18*wave),.029,light);
            return;
        }
        if (style==FlightLook.Trail.RIBBON) {
            p.line(a,b,.153*life,c); p.line(p.shift(a,0,.069),p.shift(b,0,.069),.034,light);
            return;
        }
        p.line(a,b,(f.form()==Flight.Form.COMET ? .19 : .074)*life,c);
        var speck=p.shift(a,wave*(.04+dt*.031),height*(.055+dt*.034));
        switch (style) {
            case SPARKS -> p.line(speck,p.shift(speck,wave*.13,height*.14),.034,light);
            case SMOKE -> p.dot(p.shift(speck,0,dt*.05),.18+dt*.048,tint(rgb,life*.48));
            case PETALS -> new Face(p,p.shift(speck,0,-dt*.036),.087,dt*.37+seed).circle(4,.68,1,.047,light);
            case STARDUST -> {
                p.line(p.shift(speck,-.09,0),p.shift(speck,.09,0),.028,light);
                p.line(p.shift(speck,0,-.11),p.shift(speck,0,.11),.025,light);
            }
            default -> { if (f.form()==Flight.Form.COMET || f.form()==Flight.Form.WISP) p.dot(speck,.098*life,light); }
        }
    }

    private static void burst(Pen p,FlightLook look,V3 at,double time,double dt,int rgb,int lit,double scale) {
        double t=dt/FADE, k=1-t, radius=(.13+1.13*t)*scale;
        int c=tint(rgb,k), light=tint(lit,k);
        var face=new Face(p,at,radius,0);
        if (dt<2) p.dot(at,.32*k,tint(0xffffcf,k));
        switch (look.impact()) {
            case SHOCKWAVE -> {
                face.circle(20,1.35,.79,.078,c);
                face.circle(14,1,.6,.039,light);
            }
            case SHATTER -> {
                for (int j=0;j<9;j++) {
                    double a=j*2.4;
                    var pt=p.shift(at,cos(a)*radius,sin(a)*radius+.49*t-t*t);
                    new Face(p,pt,.13*k,a+t*2).circle(4,.52,1.4,.042,light);
                }
            }
            case BLOOM -> { face.star(7,1,.46,.071,c); face.star(7,.68,.27,.042,light); }
            case IMPLOSION -> {
                new Face(p,at,1.32*k*scale,time*.21).circle(12,1,.82,.058,light);
                new Face(p,at,k*scale,time*.35).star(6,1,.52,.044,c);
                p.dot(at,.41*k,0xff1a102c);
            }
            case DISSOLVE -> {
                for (int i=0;i<10;i++) p.dot(p.shift(at,sin(i*5)*.62*t,(i%5+1)*.31*t),.109*k,i%2==0?c:light);
            }
            default -> face.circle(7,.59,.59,.053,c);
        }
    }

    private record Face(Pen p,V3 at,double size,double angle) {
        V3 point(double x,double y) {
            return p.shift(at,size*(x*cos(angle)-y*sin(angle)),size*(x*sin(angle)+y*cos(angle)));
        }
        void stroke(double x,double y,double u,double v,double w,int color) {
            p.line(point(x,y),point(u,v),w,color);
        }
        void flame(double time,int a,int b) {
            stroke(-.58,-.42,.12,1.23,.115,a);
            stroke(.53,-.44,.33*cos(time),1.48,.092,b);
            stroke(0,-.55,0,.54,.099,0xfffff3d3);
        }
        void circle(int count,double x,double y,double w,int color) { arc(count,x,y,0,2*PI,w,color); }
        void arc(int count,double x,double y,double from,double to,double w,int color) {
            V3 prev=point(cos(from)*x,sin(from)*y);
            for (int i=1;i<=count;i++) {
                double a=from+(to-from)*i/count;
                V3 next=point(cos(a)*x,sin(a)*y);
                p.line(prev,next,w,color);
                prev=next;
            }
        }
        void star(int n,double outer,double inner,double w,int color) {
            V3 prev=point(0,outer);
            for (int j=1;j<=2*n;j++) {
                double t=PI*j/n, r=j%2==0 ? outer : inner;
                var next=point(sin(t)*r,cos(t)*r);
                p.line(prev,next,w,color);
                prev=next;
            }
        }
    }
}
