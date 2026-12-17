// From Wayworks' Flight, then fitted to the pack's own ground (#3560): no longer an export.
package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * One jittered hall per 128-block cell. Neighbours evaluate their shared passage
 * in the same direction. Heights are solid floor and solid roof. Halls lie at fixed depths; the mouths and arches that
 * open them are cut to the real ground, asked of the {@link Ground} each call brings. A cell's survey reads it at fixed
 * places only, so every chunk and thread finds the same cuts.
 */
final class Karst {
    static final int RUN=90;
    /** Sky let in over an open cut: more than the pack's 3D noise adds to the ground. */
    private static final int OPEN=12;
    record Span(int floor,int roof) {}
    /** The ground: the pack's own, and with Wayworks' relief, ridges and the arch standing there, but no cut. */
    interface Ground {
        int pack(int x,int z);
        int ridged(int x,int z,Highlands.Vault vault);
    }
    record Hall(int x,int z,int floor,int radius) {}
    record Mouth(Hall hall,int dx,int dz,int lip) {
        int x(int step) {return hall.x+dx*((step+1)/2);}
        int z(int step) {return hall.z+dz*(step/2);}
        int floor(int step) {
            // Level landing inside the hall. One block per cardinal step at most.
            return hall.floor+Math.max(0,step-18)*(lip-hall.floor)/(RUN-18);
        }
        int along(int x,int z) {return (x-hall.x)*dx+(z-hall.z)*dz;}
        int side(int x,int z) {return Math.abs((x-hall.x)*dx-(z-hall.z)*dz);}
        int clearance(int side) {return 6-side*side/6;}
    }
    private record Cell(int i,int j,Hall hub,Hall west,Hall east,Hall north,Hall south,Mouth mouth,Highlands.Vault vault) {}
    private final Relief relief;
    private final Highlands highlands;
    private final AtomicReferenceArray<Cell> cache=new AtomicReferenceArray<>(1024);

    Karst(Relief relief) {
        this.relief=relief;
        highlands=new Highlands(relief);
    }

    private Hall hall(int i,int j) {
        int x=i*128+64,z=j*128+64;
        int level=(i&1)+(j&1);
        int floor=30-31*level+(int)(5*relief.field(x,z,48,261));
        return new Hall(x+(int)(11*relief.field(x,z,24,262)),z+(int)(11*relief.field(x,z,32,263)),
                floor,15+(int)(4*relief.field(x,z,32,264)));
    }

    private Cell cell(int i,int j,Ground ground) {
        int index=(i*73+j*311)&1023;
        Cell c=cache.get(index);
        if(c==null || c.i!=i || c.j!=j) {
            Hall h=hall(i,j);
            var vault=highlands.vault(h,ground::pack);
            c=new Cell(i,j,h,hall(i-1,j),hall(i+1,j),hall(i,j-1),hall(i,j+1),
                    h.floor>20 && vault==null ? survey(h,ground) : null,vault);
            cache.set(index,c);
        }
        return c;
    }

    Highlands highlands() {return highlands;}

    Highlands.Vault vault(int x,int z,Ground ground) {return cell(x>>7,z>>7,ground).vault;}

    private Mouth survey(Hall h,Ground ground) {
        // Prefer a dry, gently rising shelf. Reject ramps that could drain the sea
        // or break into a reserved building/bridge column on either shoulder.
        Mouth best=null;
        for(int dx:new int[]{-1,1}) for(int dz:new int[]{-1,1}) {
            int lip=ground.ridged(h.x+45*dx,h.z+45*dz,null);
            // No steeper than a block a step from the hall's landing.
            if(lip<67 || lip>h.floor+RUN-18) continue;
            Mouth m=new Mouth(h,dx,dz,lip);
            if((best==null || lip<best.lip) && clear(m,ground)) best=m;
        }
        return best;
    }

    private boolean clear(Mouth m,Ground ground) {
        for(int s=RUN;s>=18;s--) for(int side=-4+(s&1);side<=4;side+=2) {
            int h=ground.ridged(m.hall.x+m.dx*((s+side)/2),m.hall.z+m.dz*((s-side)/2),null);
            int floor=m.floor(s);
            if(h<floor || (floor+m.clearance(side)>=h-2 && (floor<65 || h<66))) return false;
        }
        return true;
    }

    /** The ground at a column, {@code h} before its cut: lowered to the floor where a ramp or an arch's approach is open. */
    int surface(int x,int z,int h,Ground ground) {
        Span cut=cut(x,z,h,cell(x>>7,z>>7,ground));
        return cut!=null && cut.roof>h ? Math.min(cut.floor,h) : h;
    }

    /** What a mouth or an arch opens at this column, its roof over the ground where it is open to the sky. */
    private Span cut(int x,int z,int h,Cell c) {
        var arch=highlands.cut(c.vault,x,z);
        if(arch!=null) {
            if(h<arch.roof()+7 && arch.floor()>=65) return new Span(arch.floor(),Math.max(h,arch.floor())+OPEN);
            return h>arch.floor()+7 ? new Span(arch.floor(),Math.min(arch.roof(),h-6)) : null;
        }
        Mouth m=c.mouth;
        if(m==null) return null;
        int s=m.along(x,z),side=m.side(x,z);
        if(s<12 || s>RUN || side>8) return null;
        int floor=m.floor(s);
        if(side<=4 && s>=18 && floor+m.clearance(side)>=h-2) return new Span(floor,Math.max(h,floor)+OPEN);
        // Scallop one shoulder at a time below the dry lip. The surveyed
        // central walk stays open even where an alcove would hit water.
        double scallop=relief.field(x,z,7,275);
        if(side>4 && (s>=65 || h-floor<=12 || side>=6+3*scallop)) return null;
        int space=Math.min(h-floor-3,(side<=4 ? m.clearance(side) : 3)+(int)(4*scallop));
        return new Span(floor,floor+1+Math.max(side<=2?4:2,space));
    }

    /** The opening at a column, the nearest the sky first, or null. The ground is only asked for where one is cut. */
    Span sample(int x,int z,Ground ground) {
        Cell c=cell(x>>7,z>>7,ground);
        boolean near=c.vault!=null || c.mouth!=null && c.mouth.side(x,z)<=8;
        Span cut=near ? cut(x,z,ground.ridged(x,z,c.vault),c) : null;
        return cut!=null ? cut : hall(x,z,c);
    }

    /** The hall or passage that runs on under a raised arch, or null. */
    Span under(int x,int z,Ground ground) {
        Cell c=cell(x>>7,z>>7,ground);
        return c.vault!=null && c.vault.raised() ? hall(x,z,c) : null;
    }

    private Span hall(int x,int z,Cell c) {
        Hall h=c.hub;
        int u=x-h.x,v=z-h.z;
        // Corrugated vaults, mineral ribs and sheltered pools at the edges.
        if(Math.abs(u)<=22 && Math.abs(v)<=22) {
            double radius=h.radius+3*relief.field(x,z,6,265);
            double d=(u*u+.85*v*v)/(radius*radius);
            if(d<1) {
                double arch=Math.sqrt(1-d);
                int roof=h.floor+4+(int)(arch*(13+5*relief.field(x,z,9,266)));
                int floor=h.floor;
                if(Math.min(Math.abs(u),Math.abs(v))>5 && h.floor<0) {
                    double basin=relief.field(x,z,8,267);
                    if(basin<-.12) floor-=(int)(-basin*7);
                    if(basin>.45) roof=Math.max(floor+1,roof-(int)((basin-.45)*65));
                }
                if(roof<=floor+1) return null;
                return new Span(floor,roof);
            }
        }
        // Each link is a warped ribbon, flat where it joins either hall.
        if(Math.abs(u)>=Math.abs(v))
            return link(x,z,u<0?c.west:h,u<0?h:c.east,false);
        return link(x,z,v<0?c.north:h,v<0?h:c.south,true);
    }

    private Span link(int x,int z,Hall a,Hall b,boolean northSouth) {
        int length=northSouth?b.z-a.z:b.x-a.x;
        int pos=northSouth?z-a.z:x-a.x;
        double t=(double)pos/length;
        double side=northSouth ? x-a.x-t*(b.x-a.x) : z-a.z-t*(b.z-a.z);
        if(Math.abs(side)>21) return null;
        double bend=4*t*(1-t);
        side-=bend*(10*relief.field(a.x,a.z,30,northSouth?268:269)
                +6*relief.field(northSouth?a.x:x,northSouth?z:a.z,27,270));
        double width=4.5+2*relief.field(x,z,13,271);
        if(Math.abs(side)>width) return null;
        double slope=Math.clamp((pos-20.0)/(length-40),0,1);
        int floor=a.floor+(int)Math.round(slope*(b.floor-a.floor));
        double arch=1-side*side/(width*width);
        int roof=floor+3+(int)(arch*(5+3*relief.field(x,z,15,272)));
        return new Span(floor,roof);
    }
}
