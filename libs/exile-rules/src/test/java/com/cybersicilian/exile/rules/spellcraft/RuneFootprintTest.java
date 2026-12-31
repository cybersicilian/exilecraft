package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

final class RuneFootprintTest {
    private static final int S=1,W=2,N=4,E=8;
    private static final class Floor implements Board {
        final Map<Cell,Tile> nodes=new LinkedHashMap<>();
        final Map<Cell,Issue> faults=new HashMap<>();
        final Set<Cell> visited=new HashSet<>();
        Cell root=new Cell(0,0);
        void place(int x,int z,Kind kind,int ports){nodes.put(new Cell(x,z),new Tile(kind,ports));}
        Cell world(Cell p){return new Cell(p.x()+root.x(),p.z()+root.z());}
        public Tile tile(Cell p){return nodes.getOrDefault(world(p),Tile.EMPTY);}
        public Issue check(Cell p){
            visited.add(world(p));
            return faults.getOrDefault(world(p),Issue.CLEAR);
        }
        void expectFromEveryNode(Issue expected){
            for(Cell start:nodes.keySet()){
                root=start;
                visited.clear();
                assertEquals(expected,inspect(this).issue(),start.toString());
            }
        }
    }
    private static Floor farm(){
        var f=new Floor();
        f.place(0,2,FORK,W|E);
        f.place(-1,2,NODE,N); f.place(1,2,NODE,N);
        f.place(-1,1,NODE,N); f.place(1,1,NODE,N);
        f.place(-1,0,NODE,E); f.place(1,0,NODE,W);
        f.place(0,0,JOIN,N); f.place(0,-1,SPAN,N); f.place(0,-2,NODE,N); f.place(0,-3,NODE,N);
        return f;
    }
    @Test void wheatInTheReferenceShotCrossesTheOuterGoldwork(){
        var f=farm();
        f.root=new Cell(0,2);
        var orbit=orbit(f::tile);
        assertEquals(0,orbit.x()); assertEquals(-1,orbit.z());
        assertEquals(Math.sqrt(2)+GLYPH,orbit.radius(),1e-8);
        assertTrue(orbit.covers(2,-2));
        assertFalse(orbit.covers(3,-2));
        f.faults.put(new Cell(2,0),Issue.BLOCKED);
        f.expectFromEveryNode(Issue.BLOCKED);
        f.faults.clear();
        f.faults.put(new Cell(3,0),Issue.BLOCKED);
        f.expectFromEveryNode(Issue.CLEAR);
        assertEquals(27,f.visited.size(),"full five by five plus spell and terminal");
    }
    @Test void eachTileIncludingTheCentreAndLastLinkMustStayClear(){
        var f=farm();
        assertTrue(inspect(f).clear());
        var footprint=Set.copyOf(f.visited);
        assertTrue(footprint.containsAll(List.of(new Cell(0,1),new Cell(0,3),new Cell(0,-2))));
        for(var p:footprint)for(var issue:List.of(Issue.BLOCKED,Issue.FLOOR,Issue.UNLOADED)){
            f.faults.put(p,issue);
            f.expectFromEveryNode(issue);
            f.faults.clear();
        }
        f.expectFromEveryNode(Issue.CLEAR);
    }
    @Test void isolatedNodesRequireSupportWithoutInventingACircle(){
        var f=new Floor();
        f.place(0,0,NODE,S);
        assertTrue(inspect(f).clear()); assertEquals(1,f.visited.size());
        for(var issue:List.of(Issue.BLOCKED,Issue.SUPPORT,Issue.FLOOR)){
            f.faults.put(f.root,issue);
            assertEquals(issue,inspect(f).issue());
        }
        f.faults.clear();
        f.place(1,0,NODE,E);
        f.faults.put(new Cell(1,0),Issue.SUPPORT);
        assertTrue(inspect(f).clear(),"a separate neighbour is not an incoming link");
        f.place(1,0,NODE,W);
        assertEquals(Issue.SUPPORT,inspect(f).issue());
    }
    @Test void missingBoundaryAndOversizeNetworksFailClosed(){
        var f=farm();
        f.nodes.put(new Cell(-2,1),Tile.UNLOADED);
        assertEquals(Issue.UNLOADED,inspect(f).issue());
        f=new Floor();
        for(int i=0;i<=NETWORK_LIMIT;i++)f.place(i,0,NODE,E);
        assertEquals(Issue.TOO_LARGE,inspect(f).issue());
        f.nodes.clear();
        for(int i=0;i<18;i++)f.place(i,0,i==0?CALL:NODE,E);
        assertEquals(Issue.TOO_LARGE,inspect(f).issue());
    }
    @Test void childCallsStopAtReturnsAndTestTheirOwnDisks(){
        var f=new Floor();
        f.place(0,0,FORK,W|E);
        f.place(-1,0,NODE,W); f.place(1,0,CALL,E|S);
        f.place(2,0,NODE,E); f.place(3,0,RETURN,0);
        f.place(1,1,NODE,S); f.place(1,2,RETURN,0);
        assertTrue(orbit(f::tile).drawable());
        f.faults.put(new Cell(3,2),Issue.FLOOR);
        f.expectFromEveryNode(Issue.FLOOR);
        f.faults.clear();
        f.expectFromEveryNode(Issue.CLEAR);
    }
    @Test void everyDrawnTipFallsInsideTheGridEvenWithHalfBlockCentres(){
        for(double x:new double[]{0,.5})for(double z:new double[]{0,-.5})
            for(double r=.45;r<=8;r+=.125){
                var o=new Orbit(x,z,r);
                for(int i=0;i<720;i++){
                    double a=Math.PI*i/360;
                    int u=(int)Math.round(x+o.extent()*Math.cos(a));
                    int v=(int)Math.round(z+o.extent()*Math.sin(a));
                    assertTrue(o.covers(u,v));
                }
            }
    }
}
