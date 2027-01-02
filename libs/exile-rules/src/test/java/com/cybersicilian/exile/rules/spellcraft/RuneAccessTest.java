package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.cybersicilian.exile.rules.spellcraft.RuneAccess.*;

final class RuneAccessTest {
    @Test void theOperatorNeedsKnowledgeAndAnOpenSchoolAtTheCorrectAct(){
        int harvest=Circles.ofSentence(2,2);
        assertEquals(4,harvest);
        assertTrue(allows(harvest,2,2,new Knowledge(5,true,false)));
        assertFalse(allows(harvest,2,2,new Knowledge(4,true,false)));
        assertFalse(allows(harvest,2,2,new Knowledge(5,false,false)));
        assertFalse(allows(harvest,2,6,new Knowledge(5,true,false)));
        assertFalse(allows(harvest,2,2,null));
        assertFalse(allows(10,3,8,new Knowledge(9,true,true)));
        for(int c=1;c<=9;c++) for(int tier=1;tier<=3;tier++){
            int act=switch(tier){case 1->3;case 2->5;default->8;};
            assertTrue(allows(c,tier,act,new Knowledge(act,true,false)));
            assertFalse(allows(c,tier,0,new Knowledge(act-1,true,false)));
        }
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
