package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.CampNetwork.Next;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile_command.client.TownPlan.*;
import static com.cybersicilian.exile_command.client.TownPlan.Choice.*;
import static org.junit.jupiter.api.Assertions.*;

final class TownPlanTest {
    @Test void sevenDirectToolsAndExactlyOneHitForEachColumn() {
        assertEquals(List.of(YARD, WOOD, MINE, FIELD, LODGE, FARM, SHED), BRUSHES);
        assertEquals(7, BRUSHES.stream().distinct().count());
        for (var c : BRUSHES) assertEquals(c.area != null, c.plan.isEmpty());
        for (int w = 320; w < 1300; w++) {
            var b = new TownPlanLayout(w, 180);
            for (int i = 0; i < BOTTOM.size(); i++) {
                var c = BOTTOM.get(i);
                assertTrue(b.col(i + 1) - b.col(i) >= (BRUSHES.contains(c) ? 31 : 17));
                assertEquals(c, b.at(b.col(i), b.bottom()));
                assertEquals(c, b.at(b.col(i + 1) - .01, b.bottom() + 31));
            }
            assertEquals(b.x() + b.span() - 2, b.col(BOTTOM.size()));
            for (int i = 0; i < TOP.size(); i++) {
                assertEquals(TOP.get(i), b.at(b.top(i), TownPlanLayout.NORTH));
                assertEquals(TOP.get(i), b.at(b.top(i + 1) - .001, TownPlanLayout.NORTH + 17.5));
            }
            assertNull(b.at(b.x(),b.bottom()));
            assertTrue(b.within(b.x(), b.hint() + 1));
            assertFalse(b.within(b.x() + 10, 85));
            assertFalse(b.within(b.x() + 10,b.bottom() + TownPlanLayout.BH));
            assertTrue(b.hint() - 19 > TownPlanLayout.NORTH + TownPlanLayout.TH);
        }
    }

    @Test void onlyTheReviewedOfferCanSurviveASecondPress() {
        var id = new UUID(0,1);
        var prior = new Signature(id,12,true,true,false,false);
        var yes = new Signature(id,12,true,true,true,false);
        assertTrue(prior.accepts(prior));
        assertFalse(prior.accepts(yes));
        assertTrue(yes.accepts(yes));
        assertFalse(yes.accepts(new Signature(id,13,true,true,true,false)));
        assertFalse(yes.accepts(new Signature(new UUID(1,1),12,true,true,true,false)));
        assertFalse(yes.accepts(new Signature(id,12,true,false,true,false)));
        assertFalse(yes.accepts(new Signature(id,12,false,true,true,false)));
        assertFalse(yes.accepts(new Signature(id,12,true,true,true,true)));
        var sent = new Signature(id,12,true,true,true,true);
        assertFalse(sent.accepts(sent));
    }

    @Test void aPlanIsNotAYardAndANeedIsNotAPost() {
        assertEquals(YARD,new Status(true,false,false,0,false,false,0,0,false,false,true,Next.READY).suggestion());
        assertEquals(WOOD,new Status(true,false,true,0,false,false,0,0,false,false,true,Next.READY).suggestion());
        assertEquals(MINE,new Status(true,false,true,0,false,false,1,0,false,false,true,Next.READY).suggestion());
        assertNull(new Status(true,false,true,0,false,false,1,1,false,false,true,Next.READY).suggestion());
        assertEquals(ZONES,new Status(false,true,true,0,false,false,1,1,false,false,true,Next.READY).suggestion());
        assertEquals(YARD,new Status(false,true,true,0,true,false,1,1,false,false,true,Next.READY).suggestion());
        assertEquals(CAMP,new Status(false,false,true,1,false,false,1,1,false,false,true,Next.TWIGS).suggestion());
        assertEquals(ZONES,new Status(false,true,true,1,false,false,1,1,false,false,true,Next.EDGE).suggestion());
        assertEquals(CREW,new Status(false,true,true,1,false,false,1,1,false,false,true,Next.AXE).suggestion());
        assertEquals(WORKS,new Status(false,true,true,1,false,false,1,1,false,false,true,Next.READY).suggestion());
    }
}
