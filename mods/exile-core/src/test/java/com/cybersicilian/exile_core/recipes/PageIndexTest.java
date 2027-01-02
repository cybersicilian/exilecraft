package com.cybersicilian.exile_core.recipes;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.recipes.page.Page;
import com.cybersicilian.exile_core.recipes.page.PageSheet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PageIndexTest {
    private static final PageKind KIND = new PageKind(ResourceLocation.parse("test:craft"), null, null);

    private record Token(String key) implements Thing {
        public ResourceLocation id() { return ResourceLocation.parse(key); }
        public Component name() { return Component.literal(key); }
        public List<Component> tooltip() { return List.of(); }
        public Stream<ResourceLocation> tags() { return Stream.empty(); }
        public long amount() { return 1; }
        public Thing times(long amount) { return this; }
        public void draw(GuiGraphics g, int x, int y) {}
    }

    private static final class Entry extends Page {
        Entry(String id, Things input) {
            super(KIND, ResourceLocation.parse(id), 1, 1);
            inputs.add(input);
            catalysts.add(input);
            outputs.add(new Things(List.of(new Token("test:result")), 1));
        }
        @Override protected void draw(PageSheet sheet) {}
    }

    @Test void manySlicesRetainStationOrderAndDeduplicateVariants() {
        var station = new Things(List.of(new Token("test:bench")), 1);
        var large = new Things(Collections.nCopies(2048, new Token("test:log")), 1);
        var first = new Entry("test:a", large);
        var second = new Entry("test:b", station);
        var skipped = new Entry("test:c", large);
        var index = new PageIndex(Map.of(KIND, List.of(first, skipped, second)),
                Map.of(KIND.id(), List.of(station)), Set.of(skipped.id()));
        assertFalse(index.finish(() -> true));
        assertTrue(index.pages.isEmpty());
        // A held JEI library is irrelevant: native outputs are ready on the first slice,
        // even though the first page has thousands of ingredient variants.
        assertTrue(index.methods("test:result").isEmpty());
        var firstSlice = new AtomicInteger();
        assertFalse(index.finish(() -> firstSlice.getAndIncrement() > 0));
        assertEquals(List.of(first), index.methods("test:result"));
        assertEquals(List.of(first, second), List.copyOf(index.making.get("test:result").get(KIND)));
        assertFalse(index.using.containsKey("test:bench"));
        int frames = 1;
        do {
            var checks = new AtomicInteger();
            frames++;
            assertTrue(frames < 300);
            if (index.finish(() -> checks.getAndIncrement() > 0)) break;
        } while (true);
        assertTrue(frames > 100);
        assertEquals(List.of(first, second), index.pages.get(KIND));
        assertEquals(List.of(first), index.using.get("test:log").get(KIND));
        assertEquals(List.of(second, first), index.using.get("test:bench").get(KIND));
        assertEquals(List.of(first, second), index.making.get("test:result").get(KIND));
        assertTrue(index.finish(() -> true));
    }

    @Test void deferredPagesRunExactlyOnceAcrossPauses() {
        var writer = new RecipeBook.Writer();
        var calls = new AtomicInteger();
        for (int i = 0; i < 5; i++)
            writer.later(() -> new Entry("test:p" + calls.incrementAndGet(), Things.EMPTY));
        assertFalse(writer.finish(() -> calls.get() == 2));
        assertEquals(2, calls.get());
        assertTrue(writer.finish(() -> false));
        assertEquals(5, calls.get());
    }
}
