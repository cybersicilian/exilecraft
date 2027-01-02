package com.cybersicilian.exile.rules.multiblock.upgrade;

import static com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

final class RackBoundaryTest {
    private static Point p(int x) { return new Point(x,0,0); }
    private static void finish(RackTree<String> tree) {
        int limit=10000;
        while (tree.pending() && limit-- > 0) tree.advance(1);
        assertTrue(limit>0);
    }

    @Test void unloadRetiresPublishedAndInterruptedRoutesAndReloadRestores() {
        var tree=new RackTree<String>((owner,face,tool)->Fault.NONE);
        tree.put(p(0),Cell.root(p(-1),List.of(new Connector(5,1))));
        tree.put(p(1),Cell.line(1,true));
        tree.put(p(2),Cell.rack(null,1,ALL,List.of(),List.of(new Tool<>(2,1,0,true,"head"))));
        finish(tree);
        var old=tree.get(p(0));
        assertEquals(1,old.used());
        tree.forget(p(1));
        assertFalse(old.live());
        assertEquals(0,old.used());
        tree.advance(2);
        tree.put(p(1),Cell.line(1,true));
        finish(tree);
        assertEquals(1,tree.get(p(0)).used());
        assertEquals(1,tree.get(p(0)).totals().get("head"));
    }

    @Test void policyRefreshWithdrawsCachedAdmissionBeforeRechecking() {
        boolean[] allowed={true};
        var tree=new RackTree<String>((owner,face,tool)->allowed[0]?Fault.NONE:Fault.UNLOADED);
        tree.put(p(0),Cell.root(p(-1),List.of(new Connector(5,1))));
        tree.put(p(1),Cell.line(1,true));
        tree.put(p(2),Cell.rack(null,1,ALL,List.of(),List.of(new Tool<>(2,1,0,true,"head"))));
        finish(tree);
        var old=tree.get(p(0));
        allowed[0]=false;
        tree.refresh(p(2));
        assertFalse(old.live());
        finish(tree);
        assertEquals(Fault.UNLOADED,tree.get(p(0)).row(new Address(p(2),2)).fault());
        assertTrue(tree.get(p(0)).totals().isEmpty());
    }

    @Test void aNewPledgeSurvivesCutAndRerouteBeforeAnySaveOrChunkReload() {
        var tree=new RackTree<String>((owner,face,tool)->Fault.NONE);
        var stock=Cell.rack(null,3,ALL,List.of(),List.of(new Tool<>(2,1,0,true,"head")));
        tree.put(p(0),Cell.root(p(-1),List.of(new Connector(5,3))));
        tree.put(p(1),Cell.line(3,true));
        tree.put(p(2),stock);
        finish(tree);
        assertEquals(1,tree.get(p(0)).used());
        tree.forget(p(1));
        tree.put(p(3),Cell.distributor(3));
        tree.put(p(4),Cell.root(p(5),List.of(new Connector(4,3))));
        finish(tree);
        assertTrue(tree.get(p(3)).contested());
        assertEquals(0,tree.get(p(4)).slots());
        assertEquals(0,tree.get(p(4)).used());
        // A different paid bracket can be installed once the first was recovered.
        tree.forget(p(2));
        tree.put(p(2),stock);
        finish(tree);
        assertFalse(tree.get(p(4)).contested());
        assertEquals(p(5),tree.get(p(2)).owner());
        assertEquals(1,tree.get(p(4)).used());
    }

    @Test void aStoredOwnerIsNoPathAndAnUnusedHostFaceAddsNoSlots() {
        var results=new java.util.ArrayList<Circuit<String>>();
        var tree=new RackTree<>(new Gate<String>() {
            @Override public Fault check(Point owner,Address face,Tool<String> item) { return Fault.NONE; }
            @Override public void settled(Circuit<String> c,java.util.Iterator<Point> contacts) {
                assertTrue(c.live());
                assertTrue(contacts.hasNext());
                results.add(c);
            }
        });
        tree.put(p(0),Cell.root(p(-1),List.of(new Connector(5,1),new Connector(2,5))));
        tree.put(p(1),Cell.line(1,true));
        tree.put(p(2),Cell.rack(p(-1),1,ALL,List.of(),List.of(new Tool<>(2,1,0,true,"head"))));
        finish(tree);
        var old=tree.get(p(0));
        assertEquals(2,old.slots());
        assertTrue(old.connected(p(0),5));
        assertFalse(old.connected(p(0),2));
        tree.forget(p(1));
        assertFalse(old.connected(p(0),5));
        assertFalse(results.getFirst().live());
        finish(tree);
        assertEquals(0,tree.get(p(0)).slots());
        assertNull(tree.get(p(2)).owner());
        assertEquals(0,tree.get(p(2)).used());
    }
}
