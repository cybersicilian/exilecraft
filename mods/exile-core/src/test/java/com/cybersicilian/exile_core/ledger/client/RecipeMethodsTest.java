package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.recipes.page.Page;
import com.cybersicilian.exile_core.recipes.page.PageSheet;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

class RecipeMethodsTest {
    private static PageKind kind(String path) {
        return new PageKind(ResourceLocation.parse("test:" + path), Component.literal(path), null);
    }

    private static final PageKind BENCH = kind("bench"), KILN = kind("kiln"), EMPTY = kind("empty");

    private record Token(String key) implements Thing {
        public ResourceLocation id() { return ResourceLocation.parse(key); }
        public Component name() { return Component.literal(key); }
        public List<Component> tooltip() { return List.of(); }
        public Stream<ResourceLocation> tags() { return Stream.empty(); }
        public long amount() { return 1; }
        public Thing times(long amount) { return this; }
        public void draw(GuiGraphics g, int x, int y) {}
    }

    private static final class Example extends Page {
        Example(PageKind kind) { super(kind, kind.id(), 1, 1); }
        @Override protected void draw(PageSheet sheet) {}
    }

    private static final class Library implements RecipeBook.Library {
        boolean kiln = true;
        final List<Leaf> bench = IntStream.range(0, 150).<Leaf>mapToObj(i -> new Example(BENCH)).toList();

        public List<PageKind> kinds(Thing t, Look look) {
            return look == Look.MAKING ? List.of(BENCH, EMPTY, KILN, kind("bench")) : List.of(KILN);
        }

        public List<Leaf> leaves(PageKind kind, Thing t, Look look) {
            if (kind.equals(BENCH)) return bench;
            return kind.equals(KILN) && kiln ? List.of(new Example(KILN)) : List.of();
        }

        public List<Things> makers(PageKind kind) { return List.of(); }
        public List<Thing> everything() { return List.of(); }
        public Thing byKey(String key) { return null; }
    }

    private static void read(RecipeView view) {
        for (int i = 0; i < 100; i++) {
            view.read();
            if (!view.searching() && RecipeBook.isWarmed()) return;
        }
        fail("lookup did not settle");
    }

    @Test void findsAllMethodsAndRecoversWhenTheSelectedOneDisappears() {
        var before = RecipeBook.library();
        var library = new Library();
        try {
            RecipeBook.library(library);
            var item = new Token("test:iron");
            var view = RecipeView.of(item, Look.MAKING);
            read(view);
            assertEquals(List.of(BENCH, KILN), view.shown());
            view.open(BENCH);
            for (int i = 0; i < 100 && view.leaves().size() < library.bench.size(); i++) view.read();
            assertEquals(library.bench, view.leaves());
            var page = new RecipesPage(null);
            page.show(view);
            assertTrue(page.key(GLFW.GLFW_KEY_UP, 0, 0, 0));
            assertEquals(KILN, view.open);
            assertTrue(page.key(GLFW.GLFW_KEY_DOWN, 0, 0, 0));
            assertEquals(BENCH, view.open);
            var uses = RecipeView.of(item, Look.USING);
            read(uses);
            assertEquals(List.of(KILN), uses.shown());
            view.open(KILN);
            view.page = 3;
            library.kiln = false;
            RecipeBook.more();
            read(view);
            assertEquals(List.of(BENCH), view.shown());
            assertEquals(BENCH, view.open);
            assertEquals(0, view.page);
        } finally {
            RecipesPage.disconnected();
            RecipeBook.library(before);
        }
    }

    @Test void everyMethodAndStationIsReachableAtEveryCapacity() {
        var window = new RecipeWindow();
        for (int capacity = 1; capacity <= 16; capacity++) {
            window.reset();
            window.fit(43, capacity, -1);
            var positions = new ArrayList<Integer>();
            for (int i = 0; i < window.pages(); i++) {
                IntStream.range(window.first(), window.end()).forEach(positions::add);
                window.turn(1);
            }
            assertEquals(IntStream.range(0, 43).boxed().toList(), positions);
            assertEquals(0, window.first());
            window.turn(-1);
            assertEquals(43, window.end());
            window.fit(2, capacity, -1);
            assertTrue(window.first() < 2);
        }
    }

    @Test void selectionSurvivesResizeWithoutPreventingFreePaging() {
        var window = new RecipeWindow();
        window.fit(35, 6, 19);
        assertEquals(18, window.first());
        window.turn(-1);
        window.fit(35, 6, 19);
        assertEquals(12, window.first());
        window.fit(35, 8, 19);
        assertEquals(16, window.first());
        window.fit(35, 8, 1);
        assertEquals(0, window.first());
    }
}
