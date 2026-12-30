package com.cybersicilian.exile_commons;

import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_commons.town.Settlement;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExportPlanTest {
    @Test
    void aPartialReleaseCountsWhatIsAlreadyOpen() {
        var r = ExportPlan.release("grain", 16, 17.8, 3.5, 6, 4.2).orElseThrow();
        assertEquals(4, r.extra());
        assertEquals(12, r.change().after());
        assertEquals(5, ExportPlan.spare(17.8, 3.5, r.change().after()));
        assertTrue(ExportPlan.release("grain", 12, 17.8, 3.5, 6, 4.2).isEmpty());
    }

    @Test
    void releasesCannotStarveTheTownOrOpenMoreThanItsNeighbourNeeds() {
        for (int keep : new int[] {0, 2, 6, 9, 17, Settlement.KEEP_ALL}) {
            for (int i = 0; i < 80; i++) {
                double stock = i * .37;
                for (double gap : new double[] {-2, 0, .2, 2.2, 10, 400}) {
                    var offer = ExportPlan.release("grain", keep, stock, 3.2, 6, gap);
                    int before = ExportPlan.spare(stock, 3.2, keep);
                    int could = Math.min((int) Math.ceil(gap), ExportPlan.spare(stock, 3.2, 6));
                    assertEquals(could > before, offer.isPresent());
                    if (offer.isEmpty()) continue;
                    int next = offer.get().change().after();
                    assertTrue(next >= 6 && next < keep);
                    assertEquals(could, ExportPlan.spare(stock, 3.2, next));
                    assertEquals(could - before, offer.get().extra());
                }
            }
        }
    }
}
