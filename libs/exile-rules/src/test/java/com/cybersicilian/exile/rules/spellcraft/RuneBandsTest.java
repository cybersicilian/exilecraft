package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneFootprint.Kind.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneBands.*;

final class RuneBandsTest {
    record Vertex(double x,double z) {}
    record Face(Vertex a,Vertex b,Vertex c,Vertex d) {
        boolean covers(double x,double z) {
            return side(a,b,x,z)<=1e-10 && side(b,c,x,z)<=1e-10 && side(c,d,x,z)<=1e-10 && side(d,a,x,z)<=1e-10;
        }
        private double side(Vertex p,Vertex q,double x,double z){
            return (q.x-p.x)*(z-p.z)-(q.z-p.z)*(x-p.x);
        }
    }
    private static void closed(Orbit ring){
        assertTrue(ring.drawable());
        for(int strip=0;strip<3;strip++){
            var faces=new ArrayList<Face>();
            Quads stroke=(a,b,c,d,e,f,g,h)->faces.add(
                    new Face(new Vertex(a,b),new Vertex(c,d),new Vertex(e,f),new Vertex(g,h)));
            if(strip==1)fill(ring,stroke);else emit(ring,strip==2,stroke);
            assertEquals(segments(ring),faces.size());
            for(int i=0;i<faces.size();i++){
                var left=faces.get(i);var right=faces.get((i+1)%faces.size());
                // Both vertices coincide exactly. An endpoint at sin(2π) instead of sin(0) fails.
                assertEquals(left.b,right.a);
                assertEquals(left.c,right.d);
                assertNotEquals(left.a,left.d);
            }
            double radius=ring.radius()+strip*STEP/2;
            for(int i=0;i<1440;i++){
                double a=2*PI*i/1440;
                var face=faces.get(i*faces.size()/1440);
                assertTrue(face.covers(ring.x()+radius*cos(a),ring.z()+radius*sin(a)),
                        "uncovered connection at quarter degree "+i);
            }
        }
    }
    @Test void doubleStrokeHasNoGapsAtAnyCrossingOrSeam(){
        for(int n=0;n<=26;n++)closed(new Orbit(n%2*.5-1,.5,1.5+n*.25));
    }
    @Test void aCrossingIsAThroughLineButANearbyGlyphMovesTheWholeHoop(){
        var links=new HashMap<Cell,Tile>();
        links.put(new Cell(0,0),new Tile(FORK,10));
        links.put(new Cell(-1,0),new Tile(NODE,0));
        links.put(new Cell(1,0),new Tile(NODE,0));
        var crossing=new Cell(0,2);
        links.put(crossing,new Tile(SPAN,1));
        var ring=orbit(c->links.getOrDefault(c,Tile.EMPTY));
        closed(ring);
        assertTrue(ring.covers(0,2));
        assertEquals(1+GLYPH,ring.radius());
        for(var kind:List.of(NODE,RETURN,STORE,DECOR)){
            links.put(crossing,new Tile(kind,0));
            var expanded=orbit(c->links.getOrDefault(c,Tile.EMPTY));
            assertTrue(expanded.radius()>=2+GLYPH);
            closed(expanded);
        }
    }
    @Test void parentAndChildRingsBothCloseAcrossAConnectedCall(){
        var cells=Map.of(new Cell(0,0),new Tile(FORK,10),new Cell(-1,0),new Tile(NODE,0),
                new Cell(1,0),new Tile(CALL,9),new Cell(2,0),new Tile(SPAN,8),
                new Cell(3,0),new Tile(RETURN,0),new Cell(1,1),new Tile(SPAN,1),
                new Cell(1,2),new Tile(RETURN,0));
        var parent=orbit(c->cells.getOrDefault(c,Tile.EMPTY));
        var child=orbit(c->cells.getOrDefault(new Cell(c.x()+1,c.z()),Tile.EMPTY));
        assertNotEquals(parent,child);
        closed(parent);closed(child);
    }
}
