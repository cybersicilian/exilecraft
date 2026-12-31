package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FlightRangeTest {
    @Test void sampleContactTimesAndShapeMatchAStandingTarget(){
        assertEquals(1.52,FlightRange.ORIGIN.y(),.0001);
        int[] first={15,37,14,14,13,18}, finish={15,76,24,29,22,18};
        for(var example:FlightExample.values()){
            int i=example.ordinal();
            var target=FlightRange.course(example.flight);
            assertEquals(example==FlightExample.THUNDERLOOM?FlightRange.Target.GROUP:FlightRange.Target.DUMMY,target);
            var range=new FlightRange(example.flight,FlightPath.Glyphs.PLAIN,10,target);
            var body=range.bodies().getFirst();
            assertEquals(.3,body.halfWidth(),.0001);
            assertEquals(.975,body.halfHeight(),.0001);
            assertEquals(body.halfHeight(),body.center().y(),.0001);
            while(!range.done()){
                range.step();
                if(range.age()<first[i])assertEquals(-1,range.lastHit());
                else assertEquals(first[i],range.lastHit(0),example.title);
            }
            assertEquals(finish[i],range.age(),example.title);
        }
    }
    @Test void aChainKeepsEachTargetsImpactInsteadOfErasingPriorHits(){
        var range=new FlightRange(FlightExample.THUNDERLOOM.flight,FlightPath.Glyphs.PLAIN,10,FlightRange.Target.GROUP);
        while(!range.done())range.step();
        assertEquals(13,range.lastHit(0));
        assertEquals(16,range.lastHit(2));
        assertEquals(22,range.lastHit(1));
        assertEquals(-1,range.lastHit(3));
        assertEquals(-1,range.lastHit(-1));
        assertEquals(22,range.lastHit());
    }
}
