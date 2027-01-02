package com.cybersicilian.exile.rules.multiblock.upgrade;

import static com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

final class RackTreeTest {
    private static final Point OWNER=new Point(-1,0,0), ROOT=new Point(0,0,0);
    private static Point x(int n) { return new Point(n,0,0); }
    private static RackTree<String> tree(int grade) {
        var tree=new RackTree<String>((owner,face,tool)->tool.value().equals("wrong")?Fault.WRONG_HOST:Fault.NONE);
        tree.put(ROOT,Cell.root(OWNER,List.of(new Connector(5,grade))));
        return tree;
    }
    private static Tool<String> head(int grade) { return new Tool<>(2,grade,1,true,"head"); }
    private static Cell<String> rack(int grade) {
        return Cell.rack(null,grade,ALL,List.of(),List.of(head(grade)));
    }
    private static Circuit<String> finish(RackTree<String> tree) {
        long remaining=(long)tree.size()*1000+50;
        while (tree.pending()) {
            int steps=tree.advance(7);
            assertTrue(steps>0 && steps<=7);
            remaining-=steps;
            assertTrue(remaining>=0);
        }
        assertEquals(0,tree.advance(1));
        return tree.get(ROOT);
    }

    @Test void exactReachEveryGradeAndRenewalAtLimit() {
        for (int grade=0;grade<6;grade++) {
            assertEquals(new int[]{1,2,4,8,16,32}[grade],outlets(grade));
            int limit=new int[]{4,8,16,32,64,128}[grade];
            assertEquals(limit,reach(grade));
            var tree=tree(grade);
            for (int j=1;j<limit;j++) tree.put(x(j),Cell.line(grade,true));
            tree.put(x(limit),rack(grade));
            var c=finish(tree);
            assertEquals(1,c.used());
            assertEquals(limit,c.rows().getFirst().distance());
            tree.put(x(limit),Cell.line(grade,true));
            tree.put(x(limit+1),rack(grade));
            assertFalse(c.live());
            assertEquals(0,finish(tree).used());
            assertTrue(tree.get(ROOT).problems().contains(new Problem(x(limit+1),Fault.OVER_RANGE)));
            tree.put(x(limit),Cell.distributor(grade));
            assertEquals(1,finish(tree).used());
            assertEquals(limit+1,tree.get(ROOT).rows().getFirst().distance());
        }
    }

    @Test void fourSteelCapacitiesAndAnAnnexWithOneHundredRealAddresses() {
        for (int count:new int[]{1,4,16,64}) {
            var tree=tree(3);
            tree.put(x(1),Cell.distributor(3));
            int size=Math.max(100,count*8);
            for (int i=0;i<size;i++) {
                if (i%8==0 && i/8+1<count)
                    tree.put(x(i+2),Cell.rack(OWNER,3,ALL,List.of(new Connector(3,3)),List.of(head(3))));
                else tree.put(x(i+2),rack(3));
            }
            var c=finish(tree);
            assertEquals(count,c.connectors());
            assertEquals(count*8,c.slots());
            assertEquals(count*8,c.used());
            assertEquals(size,c.rows().stream().map(Row::face).distinct().count());
            if (count==16) {
                assertTrue(c.rows().subList(0,100).stream().allMatch(Row::online));
                tree.forget(x(32));
                assertEquals(0,c.used());
                assertNull(tree.get(ROOT));
                assertEquals(30,finish(tree).used());
                assertNull(tree.get(x(33)).owner());
                tree.put(x(32),rack(3));
                assertEquals(128,finish(tree).used());
            }
        }
    }

    @Test void branchesLoopsContentionAndRebuildInterruptedByUnload() {
        var tree=tree(1);
        var a=new Point(1,0,1);
        var b=new Point(2,0,1);
        tree.put(x(1),Cell.distributor(1));
        tree.put(x(2),rack(1));
        tree.put(a,Cell.distributor(1));
        tree.put(b,rack(1));
        assertEquals(2,finish(tree).used());
        tree.put(x(3),Cell.distributor(1));
        assertEquals(3,tree.advance(3));
        tree.forget(a);
        assertEquals(2,finish(tree).used());
        tree.put(x(4),Cell.root(x(5),List.of(new Connector(4,2))));
        assertTrue(finish(tree).contested());
        assertEquals(0,tree.get(ROOT).used());
        tree.forget(x(4));
        assertEquals(2,finish(tree).used());
        tree.put(b,Cell.rack(x(5),1,ALL,List.of(),List.of(head(1))));
        assertTrue(finish(tree).contested());
        tree.forget(x(2));
        assertEquals(0,finish(tree).used());
    }

    @Test void mixedTiersReserveHighRatedSlotsAndRespectPriorityAndControl() {
        var tree=tree(0);
        tree.put(x(1),Cell.distributor(3));
        tree.put(x(2),Cell.rack(null,3,ALL,List.of(new Connector(2,1)),
                List.of(new Tool<>(3,0,2,true,"old"))));
        tree.put(x(3),Cell.rack(null,3,ALL,List.of(),List.of(
                new Tool<>(0,1,1,true,"wait"),new Tool<>(1,1,3,true,"first"),
                new Tool<>(2,1,3,false,"paused"),new Tool<>(3,1,3,true,"wrong"))));
        tree.put(x(4),rack(1));
        tree.put(x(5),rack(2));
        var c=finish(tree);
        assertEquals(3,c.used());
        assertTrue(c.row(new Address(x(3),1)).online());
        assertEquals(Fault.OFF,c.row(new Address(x(3),2)).fault());
        assertEquals(Fault.WRONG_HOST,c.row(new Address(x(3),3)).fault());
        assertEquals(Fault.FULL,c.row(new Address(x(4),2)).fault());
        assertEquals(Fault.FULL,c.row(new Address(x(5),2)).fault());
        tree.put(x(4),Cell.rack(null,1,ALL,List.of(),List.of(new Tool<>(2,1,3,true,"promoted"))));
        assertTrue(finish(tree).row(new Address(x(4),2)).online());
        assertEquals(Fault.FULL,tree.get(ROOT).row(new Address(x(3),0)).fault());
    }

    @Test void weakerSpansFloorSupportAndRightAngleDrive() {
        var tree=tree(5);
        for (int i=1;i<=4;i++) tree.put(x(i),Cell.line(i==2?0:5,true));
        tree.put(x(5),rack(0));
        assertEquals(0,finish(tree).used());
        tree.put(x(2),Cell.line(0,false));
        assertTrue(finish(tree).problems().contains(new Problem(x(2),Fault.NEEDS_SUPPORT)));
        tree.put(x(2),Cell.line(1,true));
        assertEquals(1,finish(tree).used());
        tree.forget(x(5));
        tree.put(x(4),Cell.line(1,true));
        tree.put(new Point(4,1,0),rack(0));
        assertTrue(finish(tree).problems().contains(new Problem(x(4),Fault.NEEDS_DISTRIBUTOR)));
        tree.put(x(4),Cell.distributor(1));
        assertEquals(1,finish(tree).used());
    }

    @Test void rejectsOverlappingFittings() {
        assertThrows(IllegalArgumentException.class,()->Cell.rack(null,1,ALL,
                List.of(new Connector(2,1)),List.of(head(0))));
        assertThrows(IllegalArgumentException.class,()->reach(6));
    }
}
