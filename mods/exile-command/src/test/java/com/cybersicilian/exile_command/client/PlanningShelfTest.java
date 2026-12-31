package com.cybersicilian.exile_command.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.command.StreetPlan;
import com.cybersicilian.exile_command.net.StampNetwork.Book;
import com.cybersicilian.exile_command.net.StampNetwork.Row;
import com.cybersicilian.exile_command.net.StampNetwork.Timber;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlanningShelfTest {
    private static final List<Integer> BILL = Collections.nCopies(StreetPlan.LIMIT, 12);

    @Test void everyToolHasOneTargetWithinTheWindow() {
        for (int width = 320; width <= 1200; width += 7) {
            int top = TableWindow.trayTop(180, PlanningShelf.CELL, PlanningShelf.PAD);
            var shelf = PlanningShelf.tools(width, top, 13);
            assertTrue(shelf.x() > 0 && shelf.right() < width);
            assertTrue(shelf.bottom() <= 180 - TableWindow.STRIP);
            assertTrue(shelf.contains(shelf.x(), shelf.y()));
            assertEquals(-1, shelf.hit(shelf.x(), shelf.y()));
            assertFalse(shelf.contains(shelf.right(), shelf.top()));
            for (int n = 2; n <= 19; n++) {
                var b = MaterialBar.Layout.fit(width / 2, top - 35, n);
                var t = b.tools();
                assertTrue(t.step() >= 16 && t.x() >= 5 && t.right() <= width - 5);
                assertTrue(b.billX() >= 5 && b.billX() + 264 <= width - 5);
                assertTrue(t.right() <= b.billX() || b.billY() > t.bottom());
                assertTrue(b.billY() + (b.folded() ? 14 : 18) < top);
                for (int i = 0; i < n; i++) {
                    assertEquals(i, t.hit(t.left(i), t.top()));
                    assertEquals(i, t.hit(t.left(i + 1) - 0.001, t.bottom() - 0.001));
                    assertFalse(b.bill(t.left(i), t.top()));
                }
                assertEquals(-1, t.hit(t.right(), t.top()));
                assertEquals(-1, t.hit(t.x(), t.bottom()));
            }
        }
    }

    private static Row row(String name, int w, String... variants) {
        return new Row(name, "house", w, 7, BILL, List.of("bunkroom"),
                java.util.Arrays.stream(variants).map(s -> new Timber(s, BILL)).toList());
    }

    @Test void anAutomaticChoiceStaysPinnedThroughDrag() {
        var a = row("lodge", 7, "oak_stone", "birch");
        var book = new Book(true, List.of(a));
        var pick = StampIntent.begin(book, a, "");
        assertEquals("oak_stone", pick.wood());
        assertTrue(pick.matches(book, a));
        var b = row("lodge", 7, "birch", "oak_stone");
        assertTrue(pick.matches(new Book(true, List.of(b)), b));
        assertFalse(pick.matches(book, row("lodge", 7, "birch")));
        assertFalse(pick.matches(book, row("lodge", 6, "oak_stone")));
        assertFalse(pick.matches(book, row("workshop", 7, "oak_stone")));
        assertFalse(pick.matches(book, null));
        assertFalse(pick.matches(new Book(true, List.of(a),new UUID(1,1),List.of(),"",0), a));
        assertTrue(StampIntent.begin(book, row("plain", 5), "").matches(book, row("plain",5)));
    }

    @Test void switchingWallsKeepsTheSpeciesAndTheMapNeverReceivesALegendPress() {
        var woods=List.of("oak","spruce","dark_oak","birch","jungle","mangrove","acacia","cherry");
        var all=woods.stream().flatMap(name->java.util.stream.Stream.of(name,name+"_stone")).toArray(String[]::new);
        var plan=row("house",7,all);
        for(int w=320;w<=1280;w+=3) {
            var desk=new TownFrame(w,Math.max(180,w*9/16));
            var bar=MaterialBar.planning(plan,"birch",desk.map(),desk.bottom());
            var box=bar.layout().tools();
            assertEquals(11,box.slots());
            assertTrue(box.step()>=16&&box.right()<desk.map()&&box.bottom()<desk.bottom());
            for(int i=0;i<box.slots();i++) {
                assertEquals(i,bar.hit(box.left(i),box.top()));
                assertEquals(i,bar.hit(box.left(i+1)-.001,box.bottom()-.001));
            }
            int x=box.right()+5;
            boolean legend=x+184<=bar.center()*2-6;
            assertEquals(legend,bar.contains(x,box.top(),false));
            assertEquals(-1,bar.hit(x,box.top()));
            assertFalse(bar.contains(x+184,box.top(),false));
            assertFalse(bar.contains(x,box.bottom(),false));
        }
        for(String key:all) {
            var bar=MaterialBar.planning(plan,key,208,156);
            assertEquals(plan.material(key).species(),bar.value(1));
            assertEquals(bar.value(1)+"_stone",bar.value(2));
            for(int i=3;i<11;i++)
                assertEquals(plan.material(key).masonry(),plan.material(bar.value(i)).masonry());
        }
    }

    @Test void oneSidedStyleNeverChoosesAnUnrelatedWood() {
        var b = row("croft", 5, "oak", "birch_stone", "oak_stone");
        var bar = new MaterialBar(b, "birch_stone", 160, 80);
        assertEquals("birch_stone", bar.value(1));
        assertEquals("birch_stone", bar.value(2));
        assertEquals("birch_stone", bar.value(3));
        assertEquals("oak_stone", bar.value(4));
        assertEquals("", bar.value(0));
        assertEquals("birch_stone", new MaterialBar(b,"oak",160,80).value(3));
        assertEquals("birch_stone", bar.value(-1));
    }
}
