package com.cybersicilian.exile_core.multiblock.panel;

import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Hardware.*;
import com.cybersicilian.exile_core.multiblock.panel.DisplayView.Face;
import static com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.*;
import static com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import static com.cybersicilian.exile_core.multiblock.panel.DisplayView.Tuning;
import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** A receiver can change only its own two detents. Server picks and client castings
 * share the same physical spacing even when different era finishes meet at a seam. */
public final class DisplayKeys {
    private DisplayKeys() {}
    public static final int WIDTH=528, HEIGHT=384;
    public static final double CASE_DEPTH=1.0, KEY_DEPTH=17, UNIT=.0015;
    public static final double SURFACE=.502 + CASE_DEPTH/16 + KEY_DEPTH*UNIT;
    public static final int CHANNEL_Y=-32, PAGE_Y=332;
    public record Key<T>(double x,double y,double width,double height,T value) {
        public boolean hits(double px,double py) {
            return px>=x-width*.5 && px<x+width*.5 && py>=y-height*.5 && py<y+height*.5;
        }
    }

    /** Block hit locations are on the casing. Intersect the same ray with the raised
     * button faces so a slant click doesn't operate the next key along the row. */
    public record Point(double x,double y) {
        static Point local(double right,double up) {
            return new Point(WIDTH*(.5+right/(2*HALF_W)),HEIGHT*(.5-up/(2*HALF_H)));
        }
        public static Point project(Direction face,Vec3 eye,Vec3 hit) {
            return project(face,eye,hit,SURFACE);
        }

        public static Point project(Direction face,Vec3 eye,Vec3 hit,double surface) {
            var normal=Vec3.atLowerCornerOf(face.getNormal());
            var right=Vec3.atLowerCornerOf(face.getCounterClockWise().getNormal());
            var ray=eye.subtract(hit);
            double out=ray.dot(normal),delta=surface-hit.dot(normal);
            var p=out>=delta && out>.00001 ? hit.add(ray.scale(delta/out)) : hit;
            return local(p.dot(right),p.y);
        }
    }

    public static List<Key<Channel>> wires(DisplayView view) {
        int mask=view.link().wires();
        if (Integer.bitCount(mask)<=1 || !view.leader()) {
            if (!view.leader() && view.tuning().channel()==Channel.AUTO && Integer.bitCount(mask)<=1) return List.of();
            return List.of(new Key<>(70,CHANNEL_Y,128,88,view.tuning().channel().next(mask)));
        }
        var result=new ArrayList<Key<Channel>>();
        for(var c:Channel.values()) if(c==Channel.AUTO || (mask&c.bit())!=0 || c==view.tuning().channel())
            result.add(new Key<>(45+50.*result.size(),CHANNEL_Y,50,74,c));
        return List.copyOf(result);
    }

    public static List<Key<Page>> pages(DisplayView view) {
        var reading=view.link().reading();
        if(reading==null || !view.leader())return List.of();
        var choices=new ArrayList<Page>();
        choices.add(Page.AUTO);
        var home=reading.page(Page.AUTO,view.index());
        for(var p:Page.values()) {
            if(p==Page.AUTO || p==home || !reading.supports(p)) continue;
            // On the overview, tapping the clock or a stock contact itself
            // selects its detail. A second key for the same component adds no use.
            if(home==Page.STATUS && view.page()==home) {
                var face=view.face();
                if(p==Page.STOCK && (face==Face.STOCK || face==Face.OVERVIEW)) continue;
                if(p==Page.CYCLE && (face==Face.CLOCK || face==Face.OVERVIEW)) continue;
            }
            if(reading.drive().recovery() && p==Page.FIRST && view.presentElsewhere(Page.CYCLE)
                    && p!=view.tuning().page()) continue;
            if(!view.presentElsewhere(p) || p==view.tuning().page()) choices.add(p);
        }
        if(choices.size()==1 && view.tuning().page()==Page.AUTO)return List.of();
        double pitch=Math.min(103,394./choices.size());
        var row=new ArrayList<Key<Page>>();
        for(int i=0;i<choices.size();i++) row.add(new Key<>(293+(i-(choices.size()-1)*.5)*pitch,
                PAGE_Y,pitch,83,choices.get(i)));
        return List.copyOf(row);
    }

    /** Front-on dimensions of the time and inventory instruments. One description
     * is used by the casting, the reading label and the local operation. */
    public record Clock(double x,double y,double size,double contactX,double top,double scale) {
        private static final Clock PAIR=new Clock(179,181,293,421,24,1.02);
        private static final Clock PAIR_SMALL=new Clock(177,136,242,405,5,.86);
        private static final Clock LARGE=new Clock(264,181,330,0,0,0);
        private static final Clock SMALL=new Clock(264,136,249,0,0,0);
        public static Clock frame(boolean compact,boolean side) {
            if(side)return compact?PAIR_SMALL:PAIR;
            return compact?SMALL:LARGE;
        }
    }

    public enum Part { NONE, INPUT, OUTPUT, CLOCK, STATE, DIAL, TAP, SCALE }

    public static Part part(DisplayView view,Point p,boolean compact) {
        var face=view.face();
        if(face==Face.OFF)return Part.NONE;
        double x=p.x(),y=p.y();
        if(y>=392 && y<=439 && view.scale()) return Part.SCALE;
        if(view.leader() && face!=Face.STATE && pilot(x,y,compact)) return Part.STATE;
        var drive=view.link().reading().drive();
        boolean both=drive.has(IN) && drive.has(OUT);
        if(face==Face.OVERVIEW || face==Face.CLOCK) {
            var shape=Clock.frame(compact,face==Face.OVERVIEW);
            if(shape.scale()>0 && Math.abs(x-shape.contactX())<77*shape.scale()) {
                double yy=(y-shape.top())/shape.scale();
                if(yy>=11 && yy<=295) return (both?yy<153:drive.has(IN))?Part.INPUT:Part.OUTPUT;
            }
            if(Math.hypot(x-shape.x(),y-shape.y())<=shape.size()*.54) return Part.CLOCK;
        } else if(face==Face.STOCK) {
            boolean left=both?x<264:drive.has(IN);
            double k=compact?.86:1;
            double cx=both?264+(left?-131:131)*k:264;
            if(Math.abs(x-cx)<103*k && y>(compact?20:39) && y<(compact?244:297))
                return left?Part.INPUT:Part.OUTPUT;
        } else if(face==Face.DIAL) {
            if(Math.abs(x-264)<(compact?143:195) && y> -6 && y<(compact?277:379)) return Part.DIAL;
        } else if(x>58 && x<470 && y>24 && y<(compact?260:315)) {
            return face==Face.TAP?Part.TAP:Part.STATE;
        }
        return Part.NONE;
    }

    public static int pilotX(boolean compact) { return compact?59:34; }
    public static int pilotY(boolean compact) { return compact?PAGE_Y:368; }

    private static boolean pilot(double x,double y,boolean compact) {
        return Math.hypot(x-pilotX(compact),y-pilotY(compact))<44;
    }

    static boolean wire(DisplayView view,Point p,boolean shift) {
        if(shift || view.link().status()==Status.SELECT) return true;
        for(var key:wires(view)) if(key.hits(p.x,p.y)) return true;
        return false;
    }

    public static Tuning pick(DisplayView view,Point p,boolean shift) {
        var current=view.tuning();
        if(shift) return current.turn(true,view);
        for(var pad:wires(view)) if(pad.hits(p.x,p.y)) return new Tuning(pad.value,current.page());
        if(view.link().status()==Status.SELECT) return current.turn(true,view);
        var buttons=pages(view);
        for(var pad:buttons) if(pad.hits(p.x,p.y)) return new Tuning(current.channel(),pad.value);
        var reading=view.link().reading();
        if(reading!=null && reading.page(Page.AUTO,view.index())==Page.STATUS) {
            var focus=switch(part(view,p,!buttons.isEmpty())) {
                case INPUT,OUTPUT -> Page.STOCK;
                case CLOCK -> Page.CYCLE;
                default -> null;
            };
            if(focus!=null && (view.page()==Page.STATUS || current.page()==focus))
                return new Tuning(current.channel(),current.page()==focus?Page.AUTO:focus);
        }
        return current.turn(false,view);
    }
}
