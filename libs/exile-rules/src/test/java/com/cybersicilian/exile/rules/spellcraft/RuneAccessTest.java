package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneAccess.*;

final class RuneAccessTest {
    @Test void tierTwoDoubleAreaNeedsActKnowledgeWritingAndCasting(){
        int c=Circles.ofSentence(2,2);
        assertEquals(4,c);
        assertTrue(allows(c,2,2,new Training(5,30,25,true,false)));
        assertFalse(allows(c,2,2,new Training(4,99,99,true,false)));
        assertFalse(allows(c,2,2,new Training(5,29,99,true,false)));
        assertFalse(allows(c,2,2,new Training(5,30,24,true,false)));
        assertFalse(allows(c,2,2,new Training(5,30,25,false,false)));
        assertFalse(allows(c,2,6,new Training(5,99,99,true,false)));
        assertFalse(allows(c,2,2,null));
        assertTrue(allows(9,3,8,new Training(8,97,97,true,false)));
        assertFalse(allows(10,3,8,new Training(9,99,99,true,true)));
        assertFalse(allows(9,3,8,new Training(8,84,99,true,false)));
        assertEquals(4,PLOT.size());
    }
    @Test void noPrematureOrCrossPlotHarvest(){
        for(int i=0;i<9;i++){
            final int absent=i;
            assertFalse(plotReady("carrot",(x,z)->3*x+z+4==absent?null:"carrot"));
            assertFalse(plotReady("carrot",(x,z)->3*x+z+4==absent?"potato":"carrot"));
        }
        Set<String> cells=new HashSet<>();
        assertTrue(plotReady("carrot",(x,z)->{cells.add(x+","+z);return "carrot";}));
        assertEquals(9,cells.size());assertTrue(cells.contains("0,0"));
    }
    @Test void fairBatchSelectionAndStaleOrUnloadedBeds(){
        var beds=List.of(0,1,2,3,4,5);
        assertEquals(-1,ready(beds,0,b->false));assertEquals(-1,ready(List.of(),0,b->true));
        assertEquals(4,ready(beds,2,b->b==1 || b==4));
        assertEquals(1,ready(beds,5,b->b==1 || b==4));
        for(int n=0;n<12;n++)assertEquals(n%6,ready(beds,n,b->true));
    }
}
