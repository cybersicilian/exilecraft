package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_command.net.TownView.Good;
import com.cybersicilian.exile_command.net.WorkDirectory.Catalog;
import com.cybersicilian.exile_command.net.WorkDirectory.Trade;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile_command.client.GoodsSheet.Destination.*;
import static org.junit.jupiter.api.Assertions.*;

class GoodsRouteTest {
    private final HallLayout box=new HallLayout(new TownFrame(320,180));
    private final UUID home=new UUID(3,4);
    private final GoodsRoute cursor=new GoodsRoute(Good::id);
    private static Good row(String good,int needed,SupplyCause cause,String source) {
        return new Good(good,12,14,9,2,0,cause,source,needed,0,-1);
    }
    private final Good iron=row("ingots",0,SupplyCause.INPUT,"ore");
    private final Good tools=row("tools",1,SupplyCause.INPUT,"ingots");
    private final Good ore=row("ore",2,SupplyCause.STAFF,"miner");
    private final List<Good> goods=List.of(iron,tools,ore);

    @Test void canFollowAProductionChainThroughAnActiveFilterAndBack() {
        cursor.enter(home);
        cursor.find.replace("tools");
        cursor.toggle();
        assertEquals(List.of(tools),cursor.read(goods,box));
        cursor.follow("ingots");
        cursor.read(goods,box);
        assertEquals(iron,cursor.current());
        cursor.follow("ore");
        cursor.read(goods,box);
        assertEquals(ore,cursor.current());
        assertTrue(cursor.back());
        cursor.read(goods.reversed(),box);
        assertEquals(iron,cursor.current());
        assertTrue(cursor.back());
        assertTrue(cursor.gaps());
        assertEquals("tools",cursor.find.value());
        cursor.read(goods.reversed(),box);
        assertEquals(tools,cursor.current());
        assertFalse(cursor.back());
    }
    @Test void aRemovedInputNeverRedirectsToTheNextGood() {
        cursor.enter(home);
        cursor.inspect("ingots");
        cursor.read(goods,box);
        assertEquals(iron,cursor.current());
        cursor.read(List.of(ore,tools),box);
        assertNull(cursor.current());
        assertEquals("ingots",cursor.wanted());
        cursor.read(goods.reversed(),box);
        assertEquals(iron,cursor.current());
        cursor.enter(new UUID(2,10));
        cursor.read(List.of(ore,tools),box);
        assertEquals(ore,cursor.current());
        assertFalse(cursor.back());
    }
    @Test void anInspectionPreservesTheNormalReportAndASelectionNearTheEnd() {
        var lines=java.util.stream.IntStream.range(0,100).mapToObj(i->row("batch"+i,i,SupplyCause.NONE,"")).toList();
        cursor.enter(home);
        cursor.find.replace("batch");
        cursor.read(lines,box);
        assertTrue(cursor.move(89,box));
        int at=cursor.first();
        assertTrue(at>0 && at<=89 && at+box.count()>89);
        cursor.inspect("ore");
        cursor.read(goods,box);
        assertEquals(ore,cursor.current());
        cursor.leave();
        cursor.read(lines,box);
        assertEquals("batch",cursor.find.value());
        assertEquals(lines.get(89),cursor.current());
        assertEquals(at,cursor.first());
    }
    @Test void pagingChangesTheWholeViewportAndStopsAtTheLastGood() {
        for (int w : new int[]{320,480,800,980}) {
            var page=new HallLayout(new TownFrame(w, w*9/16));
            int count=page.count();
            var lines=java.util.stream.IntStream.range(0,3*count+1)
                    .mapToObj(i->row("batch"+i,i,SupplyCause.NONE,"")).toList();
            cursor.enter(new UUID(7,w));
            cursor.read(lines,page);
            assertFalse(cursor.page(-1,page));
            assertTrue(cursor.page(1,page));
            assertEquals(count,cursor.first());
            assertEquals(count,cursor.index());
            assertTrue(cursor.page(-1,page));
            assertEquals(0,cursor.first());
            for (int n=1;n<=3;n++) {
                assertTrue(cursor.page(1,page));
                assertEquals(count*n,cursor.index());
                assertTrue(cursor.first()<=cursor.index() && cursor.index()<cursor.first()+count);
            }
            assertEquals(lines.size()-count,cursor.first());
            assertFalse(cursor.page(1,page));
            assertEquals(lines.getLast(),cursor.current());
        }
    }
    @Test void aRemovedSearchResultCannotSendThePlayerToAnUnrelatedTrade() {
        cursor.enter(home);
        cursor.find.replace("o");
        cursor.read(goods,box);
        assertEquals(iron,cursor.current());
        cursor.read(List.of(ore,tools),box);
        assertNull(cursor.current());
        assertEquals("ingots",cursor.wanted());
        // Deliberate filter changes, unlike passive report refresh, allow a new choice.
        cursor.find.replace("tool");
        cursor.read(goods,box);
        assertEquals(tools,cursor.current());
    }
    @Test void observeTheActualBottleneckBeforeSuggestingAnotherPost() {
        var trade=new Trade("smith","smithing","workshop","ingots");
        var book=new Catalog(home,List.of(trade));
        assertEquals("ore",GoodsSheet.of(iron,book).target());
        assertEquals(INPUT,GoodsSheet.of(iron,book).next());
        assertEquals(JOB,GoodsSheet.of(ore,book).next());
        assertEquals(PLAN,GoodsSheet.of(row("ore",1,SupplyCause.ROOM,"workshop"),book).next());
        assertEquals(STATIONS,GoodsSheet.of(row("ore",1,SupplyCause.PHYSICAL,"miner"),book).next());
        assertEquals(DETAILS,GoodsSheet.of(row("iron",0,SupplyCause.NONE,""),book).next());
        assertEquals("smith",GoodsSheet.of(row("ingots",1,SupplyCause.NONE,""),book).target());
        assertEquals(DETAILS,GoodsSheet.of(row("ingots",1,SupplyCause.INPUT,"ingots"),book).next());
    }
}
