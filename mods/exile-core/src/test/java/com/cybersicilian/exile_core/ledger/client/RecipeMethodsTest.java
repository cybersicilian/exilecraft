package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.FluidThing;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Known;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

class RecipeMethodsTest {
    @BeforeAll static void items() {
        if (net.neoforged.fml.loading.LoadingModList.get() == null)
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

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
        Example(PageKind kind, Thing input) {
            this(kind);
            inputs.add(Things.of(input));
        }
        @Override protected void draw(PageSheet sheet) {}
    }

    private static final class Library implements RecipeBook.Library {
        boolean kiln = true;
        Thing station;
        final List<Leaf> bench = IntStream.range(0, 150).<Leaf>mapToObj(i -> new Example(BENCH)).toList();

        public List<PageKind> kinds(Thing t, Look look) {
            return look == Look.MAKING ? List.of(BENCH, EMPTY, KILN, kind("bench")) : List.of(KILN);
        }

        public List<Leaf> leaves(PageKind kind, Thing t, Look look) {
            if (kind.equals(BENCH)) return bench;
            return kind.equals(KILN) && kiln ? List.of(new Example(KILN)) : List.of();
        }

        public List<Things> makers(PageKind kind) {
            return station == null || !kind.equals(KILN) ? List.of() : List.of(Things.of(station));
        }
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

    @Test void lateLibraryAddsUnknownStationsToAnExistingLookupWithoutEnablingActions() {
        var before = RecipeBook.library();
        var library = new Library();
        var item = ItemThing.of(new ItemStack(Items.IRON_INGOT));
        library.station = ItemThing.of(new ItemStack(Items.FURNACE));
        try {
            Known.await();
            RecipeBook.library(null);
            var view = RecipeView.of(item, Look.MAKING);
            read(view);
            assertTrue(view.empty());
            RecipeBook.library(library);
            read(view);
            assertEquals(List.of(BENCH, KILN), view.shown());
            view.open(KILN);
            assertEquals(library.station, RecipeBook.makers(KILN).getFirst().first());
            assertFalse(RecipeBook.shows(view.leaves().getFirst()));
            assertFalse(Known.knows(library.station));
            assertFalse(Known.knows(item));
        } finally {
            Known.forget();
            RecipeBook.library(before);
        }
    }

    @Test void undiscoveredInputsRemainBrowsableWithoutGrantingDiscovery() {
        var missing = ItemThing.of(new ItemStack(Items.IRON_NUGGET));
        var page = new Example(KILN, missing);
        try {
            Known.await();
            assertFalse(Known.knows(missing));
            assertFalse(RecipeBook.shows(page));
            assertEquals(missing, page.inputs().getFirst().displayed().first());
            assertTrue(page.inputs().getFirst().discovered().isEmpty());
            var view = RecipeView.of(KILN, List.of(page));
            read(view);
            assertEquals(List.of(KILN), view.shown());
            assertEquals(List.of(page), view.leaves());
            assertFalse(Known.knows(missing));
            assertFalse(RecipeBook.shows(page));
        } finally {
            Known.forget();
        }
    }

    @Test void undiscoveredOutputsCanBeBrowsedAndSearchedWithoutBeingLearned() {
        var result = ItemThing.of(new ItemStack(Items.IRON_INGOT));
        var page = new Example(BENCH);
        page.outputs().add(Things.of(result));
        try {
            Known.await();
            assertTrue(RecipeBook.available(page));
            assertFalse(RecipeBook.shows(page));
            var view = RecipeView.of(BENCH, List.of(page));
            read(view);
            assertEquals(List.of(page), view.leaves());
            assertFalse(Known.knows(result));
            var entry = Catalogue.words(result);
            var scan = new Catalogue.Sift(List.of(entry),
                    Query.of("&minecraft:iron_ingot"), e -> !Known.knows(e.thing));
            assertEquals(List.of(entry), scan.found(Long.MAX_VALUE));
        } finally {
            Known.forget();
        }
    }

    @Test void freshCharacterCanSearchItemsAndFluidsBeforeTheRecipeLibraryStarts() {
        var before = RecipeBook.library();
        try {
            RecipeBook.library(null);
            Known.await();
            var entries = Catalogue.all(Long.MAX_VALUE);
            assertEquals(CatalogueLayout.FILTERS, CataloguePage.FILTERS.size());
            var unseen = CataloguePage.FILTERS.stream().filter(f -> f.id().equals("unseen")).findFirst().orElseThrow();
            var known = CataloguePage.FILTERS.stream().filter(f -> f.id().equals("known")).findFirst().orElseThrow();
            var search = CataloguePage.search();
            search.find("");
            search.toggle(unseen);
            var scan = new Catalogue.Sift(entries, Query.of("&minecraft:iron_ingot"), CataloguePage.filters());
            assertEquals(1, scan.found(Long.MAX_VALUE).size());
            search.toggle(known);
            assertFalse(search.selected(unseen));
            assertTrue(search.selected(known));
            assertTrue(new Catalogue.Sift(entries, Query.of("&minecraft:iron_ingot"), CataloguePage.filters())
                    .found(Long.MAX_VALUE).isEmpty());
            assertTrue(entries.stream().anyMatch(e -> e.thing instanceof FluidThing
                    && e.identifier().equals("minecraft:water")));
        } finally {
            CataloguePage.search().find("");
            Known.forget();
            RecipeBook.library(before);
        }
    }

    @Test void typingPreservesFiltersAndClearResetsBothGroupsBeforeTheBookOpens() {
        var search = new ListSearch<String>(s -> s);
        var gear = new ListSearch.Filter<String>("kind", "gear", null, null, s -> s.contains("gear"));
        var food = new ListSearch.Filter<String>("kind", "food", null, null, s -> s.contains("food"));
        var unseen = new ListSearch.Filter<String>("discovery", "unseen", null, null, s -> s.contains("new"));
        var filters = List.of(gear, food, unseen);
        search.toggle(gear);
        search.toggle(food);
        search.toggle(unseen);
        search.edit("@create -copper");
        assertTrue(search.selected(gear));
        assertTrue(search.predicate(filters).test("new gear"));
        assertTrue(search.predicate(filters).test("new food"));
        assertFalse(search.predicate(filters).test("old gear"));
        assertFalse(search.predicate(filters).test("new block"));
        search.toggle(gear);
        assertFalse(search.predicate(filters).test("new gear"));
        assertEquals("@create -copper", search.typed());
        search.find("");
        assertFalse(search.active());
        assertTrue(search.predicate(filters).test("old block"));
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
