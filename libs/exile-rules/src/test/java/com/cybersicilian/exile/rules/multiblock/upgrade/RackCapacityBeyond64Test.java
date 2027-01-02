package com.cybersicilian.exile.rules.multiblock.upgrade;

import static com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Exercises real router cells, rather than a capacity formula alone. */
final class RackCapacityBeyond64Test {
    private static Point p(int x) { return new Point(x,0,0); }
    private static void finish(RackTree<String> tree) {
        long remaining=(long)tree.size()*1000+50;
        while (tree.pending()) {
            int steps=tree.advance(128);
            assertTrue(steps>0);
            remaining-=steps;
            assertTrue(remaining>=0, "Router did not settle");
        }
    }

    @Test void sixtyFiveSteelConnectorsAddCapacityAcrossActualRacks() {
        int steel=3;
        var tree=new RackTree<String>((owner,face,tool)->Fault.NONE);
        tree.put(p(0),Cell.root(p(-1),List.of(new Connector(5,steel))));
        tree.put(p(1),Cell.line(steel,true));
        // 64 downstream connectors renew the route, in addition to the host connector.
        for (int i=0;i<521;i++) {
            var plugs=i<512 && i%8==0 ? List.of(new Connector(3,steel)) : List.<Connector>of();
            tree.put(p(i+2),Cell.rack(null,steel,ALL,plugs,
                    List.of(new Tool<>(2,steel,0,true,"head"))));
        }
        finish(tree);
        var c=tree.get(p(0));
        assertEquals(65,c.connectors());
        assertEquals(520,c.slots());
        assertEquals(520,c.used());
        assertEquals(521,c.rows().size());
        assertEquals(Fault.FULL,c.row(new Address(p(522),2)).fault());
        tree.forget(p(250));
        assertFalse(c.live());
        assertEquals(0,c.used());
    }

    @Test void mixedTierCutWithdrawsAndRestoresOnlyEligibleCapacity() {
        var tree=new RackTree<String>((owner,face,tool)->Fault.NONE);
        tree.put(p(0),Cell.root(p(-1),List.of(new Connector(5,0))));
        tree.put(p(1),Cell.distributor(3));
        tree.put(p(2),Cell.rack(null,3,ALL,List.of(new Connector(3,3)),
                List.of(new Tool<>(2,0,0,true,"primitive"))));
        tree.put(p(3),Cell.rack(null,3,ALL,List.of(),
                List.of(new Tool<>(2,3,0,true,"steel"))));
        finish(tree);
        var before=tree.get(p(0));
        assertEquals(9,before.slots());
        assertEquals(2,before.used());
        tree.forget(p(1));
        assertFalse(before.live());
        finish(tree);
        assertEquals(0,tree.get(p(0)).slots());
        assertNull(tree.get(p(2)).owner());
        tree.put(p(1),Cell.distributor(3));
        finish(tree);
        assertEquals(9,tree.get(p(0)).slots());
        assertEquals(2,tree.get(p(0)).used());
        assertTrue(tree.get(p(0)).row(new Address(p(3),2)).online());
    }
}
