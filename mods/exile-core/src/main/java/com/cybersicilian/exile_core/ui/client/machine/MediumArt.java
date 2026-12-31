package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.MediumBook.Phase.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.alpha;

/** The same swatch and signed rate feed the reservoir, delivery line and valve window.
 * No flow animation is derived from recipe time. Stationary hot material may still glow. */
final class MediumArt {
    private MediumArt() {}

    static void glass(InstrumentCanvas ink,MeterMotion m) {
        var face=m.medium;
        if (!face.known()) {
            // The scale can still have a known level even when a host supplies no identity.
            double y=53-44*m.measure();
            ink.tile(18,y-.6,35,1.2,0xffded5ba);
            ink.text("?",35.5,29,20,13,0xe9ddc6);
            return;
        }
        if (!face.present()) {
            ink.tile(19,52.2,33,.8,0xff927962);
            return;
        }
        surface(ink,face,m.turn(),m.impulse());
    }

    /** Normalized 36 by 44 sight, independent of the instrument or housing. */
    static void surface(InstrumentCanvas ink,MediumSurface face,double turn,double energy) {
        double d=44*face.fill();
        if (d<=0) return;
        double y=53-d;
        int color=face.argb()&0xffffff;
        double wave=turn*2*PI;
        boolean vapour=face.phase()==VAPOUR;
        if (vapour) {
            // Vapour fills the vessel. The separate marker carries the exact stored fraction.
            double density=.13+.62*face.fill();
            face.paint(ink,17.5,9,36,44,0,0,1,1,density*.8,false);
            for(int i=0;i<5;i++) {
                double t=2*PI*i/5+wave;
                double x=19+6.2*i;
                double a=11+11*(1+sin(t));
                face.paint(ink,x,a,8,16,(x-17.5)/36,(a-9)/44,8./36,16./44,density*.45,true);
                ink.shade(InstrumentSprite.HALO,x-3,a,13,17,color,density*.38);
            }
            ink.tile(17.5,y-.53,36,1.1,alpha(.96,color));
            ink.tile(17.5,y-1.06,36,.5,0xc4f9feff);
        } else {
            double slosh=min(min(d,44-d),min(2.4,1.4*face.style().travel()*face.pace())*energy);
            // Integrate the same width on both sides. The average level remains the sampled volume.
            int strips=slosh>.018?12:1;
            for(int i=0;i<strips;i++) {
                double u=i/(double)strips,w=36./strips;
                double height=d+slosh*sin(2*PI*(i+.5)/strips+wave);
                face.paint(ink,17.5+36*u,53-height,w,height,u,1-height/44,1./strips,height/44,1,false);
            }
            if (face.phase()==MOLTEN) {
                double hot=clamp(face.kelvin()/1750.,0,1);
                double strength=hot*face.style().shimmer()*(.56+energy*.22*sin(wave));
                ink.shade(InstrumentSprite.HALO,12,y-5,48,d+10,color,strength);
                ink.tile(18,y,35,.77,alpha(.6*strength,0xfff2a5));
            }
            if (slosh<.25) ink.tint(MENISCUS,17,y-2.73,37,5.46,color,.8);
            if (energy>.03 && face.viscosity()<3600) {
                for(int i=0;i<5;i++) {
                    double p=(i*.417+turn)%1,v=53-d*p,r=1.35+.4*cos(i);
                    if (v<y+2 || v>51) continue;
                    ink.tint(SPRITE,20+(i*13.9)%30+.8*sin(wave+i),v,r,r,0xffffff,energy*.82);
                }
            }
        }
        double top=vapour?9:y;
        for(int j=0;j<2;j++) {
            double x=j==0?17.5:49.5;
            ink.tile(x,top,4,53-top,0x540a1519);
            ink.tile(x+1.5,top,.84,53-top,j==0?0x9bf1f9fa:0x45f1f9fa);
        }
    }

    static void pipe(InstrumentCanvas ink,MediumSurface s,double x,double y,double w,double h,double phase) {
        if (!s.present() || s.sample().kind()!=PanelResource.Kind.FLUID) return;
        ink.tile(x-1,y-1,w+2,h+2,0xff362f27);
        phase-=floor(phase);
        s.paint(ink,x,y,w*phase,h,1-phase,.2,phase,.6,.92,true);
        s.paint(ink,x+w*phase,y,w*(1-phase),h,0,.2,1-phase,.6,.92,true);
        ink.tile(x,y,w,.85,0x96edfffb);
        ink.tile(x,y+h-.95,w,.95,0xa822170e);
    }

    /** A narrow sample beside a control is read-only. Do not imply a valve setting changed. */
    static void witness(InstrumentCanvas ink,MediumSurface s,double cx,double cy,double size) {
        if (s==null || !s.known() || size<5) return;
        if(ink instanceof WorldInk w)w.plane(4.6);
        if (s.sample().kind()==PanelResource.Kind.ITEM) {
            if(!s.present())return;
            ink.die(RackSprite.NUMBER,cx-size*.56,cy-size*.53,size*1.12,size*1.06);
            ink.item(s.sample().item(),cx,cy,size*.9,false,false);
        } else window(ink,s,cx,cy,size*.65,size);
    }

    /** A front-facing inset with two ferrules and a grounded zero mark. A sealed or unknown
     * port carries no sample. An observed empty tank still has its fitted, empty sight glass. */
    static void window(InstrumentCanvas ink,MediumSurface s,double x,double y,double w,double h) {
        if (s==null || !s.known()) return;
        if (s.sample().kind()==PanelResource.Kind.ITEM) {
            if (s.present()) ink.item(s.sample().item(),x,y,min(w,h),false,false);
            return;
        }
        double left=x-w*.5,top=y-h*.5;
        ink.tile(left,top,w,h,0xff9a7950);
        ink.tile(left+.42,top+.5,w-.84,h-1,0xff171413);
        double fraction=s.fill(),height=(h-3)*fraction;
        if (s.present() && s.phase()==VAPOUR) {
            s.paint(ink,left+.83,top+1.5,w-1.66,h-3,0,0,1,1,.15+.69*fraction,false);
            ink.tile(left+.55,top+h-1.5-height,w-1.1,.67,0xffd7fff8);
        } else if (height>0) {
            s.paint(ink,left+.83,top+h-1.5-height,w-1.66,height,0,1-fraction,1,fraction,1,false);
        }
        ink.tile(left+w*.28,top+1,.73,h-2,0x8df1ffff);
        for(int i=0;i<5;i++) ink.tile(left+w*.66,top+1.5+i*(h-3)*.25,w*.32,.58,0xcbe6d5a1);
        for(double cy:new double[]{top,top+h-1.1}) ink.tile(left-.65,cy,w+1.3,1.1,0xffd9b274);
    }
}
