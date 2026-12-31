package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import static java.lang.Math.*;

/** Shared by the authoritative construction check and the drawn orbit. Coordinates are in blocks,
 * centred on the rune. Link bits are south, west, north, east. A straight link only crosses its
 * two end tiles. Even the outside tip of a flourish needs floor and clear air. */
public final class RuneFootprint {
    private RuneFootprint() {}
    public static final int NETWORK_LIMIT=96, ORBIT_LIMIT=40;
    // Includes the largest of the 60 glyph masks plus the filtered edge and ring line width.
    public static final double GLYPH=.51, TIP=.28, THICKNESS=.035;
    public enum Kind { EMPTY, UNLOADED, DECOR, SPAN, NODE, FORK, CALL, JOIN, RETURN, READ, STORE }
    public enum Issue { CLEAR, UNLOADED, SUPPORT, FLOOR, BLOCKED, TOO_LARGE }
    public record Tile(Kind kind,int ports) {
        public static final Tile EMPTY=new Tile(Kind.EMPTY,0), UNLOADED=new Tile(Kind.UNLOADED,0), DECOR=new Tile(Kind.DECOR,0);
        boolean emits(int side){return (ports&(1<<side))!=0;}
        boolean rune(){return kind!=Kind.EMPTY && kind!=Kind.UNLOADED && kind!=Kind.DECOR;}
        boolean glyph(){return kind==Kind.DECOR || rune() && kind!=Kind.SPAN;}
    }
    public record Cell(int x,int z) {
        public Cell next(int side){
            return switch(side){
                case 0 -> new Cell(x,z+1);
                case 1 -> new Cell(x-1,z);
                case 2 -> new Cell(x,z-1);
                default -> new Cell(x+1,z);
            };
        }
    }
    public record Fault(Issue issue,Cell at) {
        public boolean clear(){return issue==Issue.CLEAR;}
    }
    public interface Board {
        Tile tile(Cell pos);
        Issue check(Cell pos);
    }
    public record Orbit(double x,double z,double radius) {
        public double extent(){return radius+TIP+THICKNESS/2;}
        public boolean drawable(){return radius>0 && radius<=8;}
        public boolean covers(int u,int v) {
            double dx=max(0,abs(x-u)-.5), dz=max(0,abs(z-v)-.5);
            return dx*dx+dz*dz<=extent()*extent();
        }
    }
    private static final Cell START=new Cell(0,0);
    private static final Orbit NONE=new Orbit(0,0,0), TOO_LARGE=new Orbit(0,0,9);
    private static final Fault OK=new Fault(Issue.CLEAR,START);

    /** The renderer starts at a Fork or Call. A nested call owns its own goldwork. */
    public static Orbit orbit(java.util.function.Function<Cell,Tile> read){return orbit(START,read);}
    private static Orbit orbit(Cell start,java.util.function.Function<Cell,Tile> read) {
        var root=read.apply(start);
        if(root.kind!=Kind.FORK && root.kind!=Kind.CALL)return NONE;
        var seen=new HashSet<Cell>();
        var q=new ArrayDeque<Cell>();
        q.add(start);seen.add(start);
        int left=start.x,right=left,top=start.z,bottom=top;
        while(!q.isEmpty()){
            Cell p=q.remove();
            left=min(left,p.x);right=max(right,p.x);top=min(top,p.z);bottom=max(bottom,p.z);
            var from=read.apply(p);
            if((from.kind==Kind.JOIN && root.kind!=Kind.CALL) || from.kind==Kind.RETURN
                    || (from.kind==Kind.CALL && !p.equals(start)))continue;
            for(int d=0;d<4;d++)if(from.emits(d)){
                var next=p.next(d);
                var dest=read.apply(next);
                if(!dest.rune() || (from.kind==Kind.READ && dest.kind==Kind.STORE))continue;
                if(seen.add(next))q.add(next);
                if(seen.size()>ORBIT_LIMIT)return TOO_LARGE;
            }
        }
        if(seen.size()<3)return NONE;
        double x=(left+right)*.5,z=(top+bottom)*.5,r=0;
        for(var p:seen)r=max(r,hypot(p.x-x,p.z-z));
        // Grow the complete hoop past any nearby inscription. A straight-through relay draws a
        // crossing, not a medallion. The rule is independent of power and animation state.
        double radius=r+GLYPH;
        while(radius<=8){
            double next=radius;
            double reach=radius+TIP+THICKNESS/2+GLYPH;
            for(int u=(int)ceil(x-reach);u<=x+reach;u++)
                for(int v=(int)ceil(z-reach);v<=z+reach;v++){
                    double d=hypot(u-x,v-z);
                    if(d+GLYPH<=radius || d>reach)continue;
                    if(read.apply(new Cell(u,v)).glyph())next=max(next,d+GLYPH);
                }
            if(next==radius)return new Orbit(x,z,radius);
            radius=next;
        }
        return TOO_LARGE;
    }

    /** Walk both ways along real links. An incoming signal must obey the same surface rules
     * at its destination as at the root. A missing chunk cannot turn a partial ring into a valid one. */
    public static Fault inspect(Board board){return inspect(board,ring->{});}
    public static Fault inspect(Board board,java.util.function.Consumer<Orbit> closed){
        var tiles=new HashMap<Cell,Tile>();
        java.util.function.Function<Cell,Tile> read=p->tiles.computeIfAbsent(p,board::tile);
        var seen=new LinkedHashSet<Cell>();
        var q=new ArrayDeque<Cell>();
        q.add(START);seen.add(START);
        while(!q.isEmpty()){
            Cell p=q.remove();
            var from=read.apply(p);
            if(!from.rune())return new Fault(Issue.UNLOADED,p);
            var issue=board.check(p);
            if(issue!=Issue.CLEAR)return new Fault(issue,p);
            for(int d=0;d<4;d++){
                var next=p.next(d);
                if(seen.contains(next))continue;
                var dest=read.apply(next);
                if(dest.kind==Kind.UNLOADED)return new Fault(Issue.UNLOADED,next);
                if(!dest.rune() || !(from.emits(d)||dest.emits(d^2)))continue;
                if(seen.size()>=NETWORK_LIMIT)return new Fault(Issue.TOO_LARGE,next);
                q.add(next);seen.add(next);
            }
        }
        Set<Cell> checked=new HashSet<>(seen);
        for(var p:seen){
            var ring=orbit(p,read);
            if(ring==NONE)continue;
            if(!ring.drawable())return new Fault(Issue.TOO_LARGE,p);
            double span=ring.extent()+.5;
            for(int u=(int)ceil(ring.x-span);u<=ring.x+span;u++)
                for(int v=(int)ceil(ring.z-span);v<=ring.z+span;v++){
                    if(!ring.covers(u,v))continue;
                    var at=new Cell(u,v);
                    if(!checked.add(at))continue;
                    var issue=board.check(at);
                    if(issue!=Issue.CLEAR)return new Fault(issue,at);
                }
            closed.accept(ring);
        }
        return OK;
    }
}
